package com.sqlsniffer.core;

import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.model.QueryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PostgreSQLLogParser {
    
    private static final Logger logger = LoggerFactory.getLogger(PostgreSQLLogParser.class);
    
    private final SnifferConfig config;
    private final BlockingQueue<QueryInfo> queryQueue;
    private final AtomicBoolean running = new AtomicBoolean(false);
    
    // PostgreSQL log patterns
    private static final Pattern LOG_PATTERN = Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3}) \\w+ \\[(\\d+)\\] (\\w+)@(\\w+) LOG:\\s+(.+)$"
    );
    
    private static final Pattern STATEMENT_PATTERN = Pattern.compile(
            "^statement: (.+)$", Pattern.CASE_INSENSITIVE
    );
    
    private static final Pattern EXECUTE_PATTERN = Pattern.compile(
            "^execute .+: (.+)$", Pattern.CASE_INSENSITIVE
    );
    
    private static final Pattern DURATION_PATTERN = Pattern.compile(
            "^duration: ([\\d.]+) ms\\s+(.+)$", Pattern.CASE_INSENSITIVE
    );
    
    private static final DateTimeFormatter LOG_DATE_FORMAT = 
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    
    public PostgreSQLLogParser(SnifferConfig config, BlockingQueue<QueryInfo> queryQueue) {
        this.config = config;
        this.queryQueue = queryQueue;
    }
    
    public void start() throws IOException {
        if (running.getAndSet(true)) {
            logger.warn("PostgreSQL log parser is already running");
            return;
        }
        
        String logFile = config.getLogging().getLogFile();
        if (logFile == null || logFile.trim().isEmpty()) {
            throw new IllegalArgumentException("Log file path is required for LOG mode");
        }
        
        Path logPath = Paths.get(logFile);
        if (!Files.exists(logPath)) {
            throw new FileNotFoundException("Log file not found: " + logFile);
        }
        
        logger.info("Starting to parse PostgreSQL log file: {}", logFile);
        
        // Start watching the log file for new entries
        Thread parserThread = new Thread(() -> {
            try {
                watchLogFile(logPath);
            } catch (Exception e) {
                logger.error("Error watching log file", e);
            }
        });
        
        parserThread.setDaemon(true);
        parserThread.start();
    }
    
    public void stop() {
        if (!running.getAndSet(false)) {
            logger.warn("PostgreSQL log parser is not running");
            return;
        }
        
        logger.info("Stopping PostgreSQL log parser");
    }
    
    private void watchLogFile(Path logPath) throws IOException, InterruptedException {
        WatchService watchService = FileSystems.getDefault().newWatchService();
        Path parentDir = logPath.getParent();
        
        parentDir.register(watchService, StandardWatchEventKinds.ENTRY_MODIFY);
        
        // Read existing content first
        try (BufferedReader reader = Files.newBufferedReader(logPath)) {
            String line;
            while ((line = reader.readLine()) != null) {
                processLogLine(line);
            }
        }
        
        // Watch for new content
        long lastPosition = Files.size(logPath);
        
        while (running.get()) {
            WatchKey key = watchService.poll(java.util.concurrent.TimeUnit.SECONDS.toMillis(1), 
                    java.util.concurrent.TimeUnit.MILLISECONDS);
            
            if (key != null) {
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.ENTRY_MODIFY) {
                        Path modifiedFile = (Path) event.context();
                        if (modifiedFile.equals(logPath.getFileName())) {
                            lastPosition = readNewContent(logPath, lastPosition);
                        }
                    }
                }
                key.reset();
            }
        }
        
        watchService.close();
    }
    
    private long readNewContent(Path logPath, long lastPosition) throws IOException {
        long currentSize = Files.size(logPath);
        
        if (currentSize > lastPosition) {
            try (RandomAccessFile file = new RandomAccessFile(logPath.toFile(), "r")) {
                file.seek(lastPosition);
                
                String line;
                while ((line = file.readLine()) != null) {
                    processLogLine(line);
                }
                
                return file.getFilePointer();
            }
        }
        
        return lastPosition;
    }
    
    private void processLogLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return;
        }
        
        try {
            Matcher logMatcher = LOG_PATTERN.matcher(line);
            if (!logMatcher.matches()) {
                return;
            }
            
            String timestamp = logMatcher.group(1);
            String pid = logMatcher.group(2);
            String username = logMatcher.group(3);
            String database = logMatcher.group(4);
            String message = logMatcher.group(5);
            
            QueryInfo queryInfo = parseLogMessage(message);
            if (queryInfo != null) {
                queryInfo.setId(UUID.randomUUID().toString());
                queryInfo.setTimestamp(LocalDateTime.parse(timestamp, LOG_DATE_FORMAT));
                queryInfo.setUsername(username);
                queryInfo.setDatabase(database);
                
                if (!queryQueue.offer(queryInfo)) {
                    logger.warn("Query queue is full, dropping query");
                }
            }
            
        } catch (Exception e) {
            logger.debug("Error processing log line: {}", line, e);
        }
    }
    
    private QueryInfo parseLogMessage(String message) {
        QueryInfo queryInfo = null;
        
        // Check for statement log
        Matcher statementMatcher = STATEMENT_PATTERN.matcher(message);
        if (statementMatcher.matches()) {
            String query = statementMatcher.group(1);
            queryInfo = new QueryInfo(query);
            queryInfo.setQueryType(determineQueryType(query));
            return queryInfo;
        }
        
        // Check for execute log
        Matcher executeMatcher = EXECUTE_PATTERN.matcher(message);
        if (executeMatcher.matches()) {
            String query = executeMatcher.group(1);
            queryInfo = new QueryInfo(query);
            queryInfo.setQueryType(determineQueryType(query));
            return queryInfo;
        }
        
        // Check for duration log
        Matcher durationMatcher = DURATION_PATTERN.matcher(message);
        if (durationMatcher.matches()) {
            String durationStr = durationMatcher.group(1);
            String statement = durationMatcher.group(2);
            
            try {
                double duration = Double.parseDouble(durationStr);
                queryInfo = new QueryInfo(statement);
                queryInfo.setExecutionTime((long) duration);
                queryInfo.setQueryType(determineQueryType(statement));
                return queryInfo;
            } catch (NumberFormatException e) {
                logger.debug("Error parsing duration: {}", durationStr);
            }
        }
        
        return null;
    }
    
    private QueryInfo.QueryType determineQueryType(String query) {
        if (query == null || query.trim().isEmpty()) {
            return QueryInfo.QueryType.UNKNOWN;
        }
        
        String upperQuery = query.trim().toUpperCase();
        
        if (upperQuery.startsWith("SELECT")) {
            return QueryInfo.QueryType.SELECT;
        } else if (upperQuery.startsWith("INSERT")) {
            return QueryInfo.QueryType.INSERT;
        } else if (upperQuery.startsWith("UPDATE")) {
            return QueryInfo.QueryType.UPDATE;
        } else if (upperQuery.startsWith("DELETE")) {
            return QueryInfo.QueryType.DELETE;
        } else if (upperQuery.startsWith("CREATE")) {
            return QueryInfo.QueryType.CREATE;
        } else if (upperQuery.startsWith("DROP")) {
            return QueryInfo.QueryType.DROP;
        } else if (upperQuery.startsWith("ALTER")) {
            return QueryInfo.QueryType.ALTER;
        } else if (upperQuery.startsWith("TRUNCATE")) {
            return QueryInfo.QueryType.TRUNCATE;
        } else {
            return QueryInfo.QueryType.UNKNOWN;
        }
    }
}