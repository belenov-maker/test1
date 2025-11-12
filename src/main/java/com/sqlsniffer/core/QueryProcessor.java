package com.sqlsniffer.core;

import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.model.QueryInfo;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class QueryProcessor {
    
    private static final Logger logger = LoggerFactory.getLogger(QueryProcessor.class);
    
    private final SnifferConfig config;
    private final BlockingQueue<QueryInfo> inputQueue;
    private final BlockingQueue<QueryInfo> outputQueue;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final QueryAnalyzer queryAnalyzer;
    private final QueryMetrics queryMetrics;
    
    public QueryProcessor(SnifferConfig config) {
        this.config = config;
        this.inputQueue = new LinkedBlockingQueue<>(config.getBufferSize());
        this.outputQueue = new LinkedBlockingQueue<>(config.getBufferSize());
        this.queryAnalyzer = new QueryAnalyzer();
        this.queryMetrics = new QueryMetrics();
    }
    
    public void start() throws Exception {
        if (running.getAndSet(true)) {
            logger.warn("Query processor is already running");
            return;
        }
        
        logger.info("Starting query processor");
        
        Thread processorThread = new Thread(() -> {
            while (running.get()) {
                try {
                    QueryInfo queryInfo = inputQueue.take();
                    processQuery(queryInfo);
                    
                    if (!outputQueue.offer(queryInfo)) {
                        logger.warn("Output queue is full, dropping processed query");
                    }
                    
                } catch (InterruptedException e) {
                    if (running.get()) {
                        logger.error("Query processor interrupted", e);
                    }
                    break;
                } catch (Exception e) {
                    logger.error("Error processing query", e);
                }
            }
        });
        
        processorThread.setDaemon(true);
        processorThread.start();
    }
    
    public void stop() {
        if (!running.getAndSet(false)) {
            logger.warn("Query processor is not running");
            return;
        }
        
        logger.info("Stopping query processor");
    }
    
    public BlockingQueue<QueryInfo> getInputQueue() {
        return inputQueue;
    }
    
    public BlockingQueue<QueryInfo> getOutputQueue() {
        return outputQueue;
    }
    
    public QueryMetrics getQueryMetrics() {
        return queryMetrics;
    }
    
    private void processQuery(QueryInfo queryInfo) {
        try {
            // Analyze the query using JSQLParser
            queryAnalyzer.analyzeQuery(queryInfo);
            
            // Update metrics
            queryMetrics.recordQuery(queryInfo);
            
            // Add metadata
            enrichQueryMetadata(queryInfo);
            
            if (config.isVerbose()) {
                logger.debug("Processed query: {}", queryInfo);
            }
            
        } catch (Exception e) {
            logger.error("Error processing query: {}", queryInfo.getQuery(), e);
            queryInfo.setError(e.getMessage());
        }
    }
    
    private void enrichQueryMetadata(QueryInfo queryInfo) {
        Map<String, Object> metadata = queryInfo.getMetadata();
        if (metadata == null) {
            metadata = new HashMap<>();
            queryInfo.setMetadata(metadata);
        }
        
        // Add processing timestamp
        metadata.put("processedAt", System.currentTimeMillis());
        
        // Add query complexity metrics
        if (queryInfo.getQuery() != null) {
            metadata.put("queryLength", queryInfo.getQuery().length());
            metadata.put("wordCount", queryInfo.getQuery().split("\\s+").length);
        }
        
        // Add table count
        if (queryInfo.getTables() != null) {
            metadata.put("tableCount", queryInfo.getTables().size());
        }
    }
    
    public static class QueryAnalyzer {
        
        private static final Logger logger = LoggerFactory.getLogger(QueryAnalyzer.class);
        
        public void analyzeQuery(QueryInfo queryInfo) {
            if (queryInfo.getQuery() == null || queryInfo.getQuery().trim().isEmpty()) {
                return;
            }
            
            try {
                Statement statement = CCJSqlParserUtil.parse(queryInfo.getQuery());
                
                // Extract table names
                TablesNamesFinder tablesNamesFinder = new TablesNamesFinder();
                List<String> tableNames = tablesNamesFinder.getTableList(statement);
                queryInfo.setTables(new ArrayList<>(tableNames));
                
                // Analyze specific statement types
                if (statement instanceof Select) {
                    analyzeSelectStatement((Select) statement, queryInfo);
                }
                
                // Set normalized query
                queryInfo.setNormalizedQuery(normalizeQuery(queryInfo.getQuery()));
                
            } catch (JSQLParserException e) {
                logger.debug("Could not parse query: {}", queryInfo.getQuery(), e);
                // Still try to extract basic information
                extractBasicInformation(queryInfo);
            }
        }
        
        private void analyzeSelectStatement(Select select, QueryInfo queryInfo) {
            // Additional analysis for SELECT statements could be added here
            // For example: JOIN analysis, WHERE clause complexity, etc.
        }
        
        private void extractBasicInformation(QueryInfo queryInfo) {
            // Extract table names using simple regex when JSQLParser fails
            String query = queryInfo.getQuery().toLowerCase();
            List<String> tables = new ArrayList<>();
            
            // Simple table extraction patterns
            String[] patterns = {
                "from\\s+(\\w+)",
                "join\\s+(\\w+)",
                "update\\s+(\\w+)",
                "insert\\s+into\\s+(\\w+)",
                "delete\\s+from\\s+(\\w+)"
            };
            
            for (String pattern : patterns) {
                java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
                java.util.regex.Matcher m = p.matcher(query);
                while (m.find()) {
                    String tableName = m.group(1);
                    if (!tables.contains(tableName)) {
                        tables.add(tableName);
                    }
                }
            }
            
            queryInfo.setTables(tables);
        }
        
        private String normalizeQuery(String query) {
            if (query == null) {
                return "";
            }
            
            return query.replaceAll("\\s+", " ")
                       .replaceAll("'[^']*'", "'?'")
                       .replaceAll("\\b\\d+\\b", "?")
                       .trim()
                       .toLowerCase();
        }
    }
    
    public static class QueryMetrics {
        
        private final AtomicLong totalQueries = new AtomicLong(0);
        private final Map<QueryInfo.QueryType, AtomicLong> queryTypeCount = new HashMap<>();
        private final Map<String, AtomicLong> tableAccessCount = new HashMap<>();
        private final Map<String, AtomicLong> queryHashCount = new HashMap<>();
        
        public QueryMetrics() {
            for (QueryInfo.QueryType type : QueryInfo.QueryType.values()) {
                queryTypeCount.put(type, new AtomicLong(0));
            }
        }
        
        public void recordQuery(QueryInfo queryInfo) {
            totalQueries.incrementAndGet();
            
            if (queryInfo.getQueryType() != null) {
                queryTypeCount.get(queryInfo.getQueryType()).incrementAndGet();
            }
            
            if (queryInfo.getTables() != null) {
                for (String table : queryInfo.getTables()) {
                    tableAccessCount.computeIfAbsent(table, k -> new AtomicLong(0)).incrementAndGet();
                }
            }
            
            if (queryInfo.getQueryHash() != null) {
                queryHashCount.computeIfAbsent(queryInfo.getQueryHash(), k -> new AtomicLong(0)).incrementAndGet();
            }
        }
        
        public long getTotalQueries() {
            return totalQueries.get();
        }
        
        public Map<QueryInfo.QueryType, Long> getQueryTypeDistribution() {
            Map<QueryInfo.QueryType, Long> distribution = new HashMap<>();
            for (Map.Entry<QueryInfo.QueryType, AtomicLong> entry : queryTypeCount.entrySet()) {
                distribution.put(entry.getKey(), entry.getValue().get());
            }
            return distribution;
        }
        
        public Map<String, Long> getTableAccessCount() {
            Map<String, Long> accessCount = new HashMap<>();
            for (Map.Entry<String, AtomicLong> entry : tableAccessCount.entrySet()) {
                accessCount.put(entry.getKey(), entry.getValue().get());
            }
            return accessCount;
        }
        
        public Map<String, Long> getQueryHashCount() {
            Map<String, Long> hashCount = new HashMap<>();
            for (Map.Entry<String, AtomicLong> entry : queryHashCount.entrySet()) {
                hashCount.put(entry.getKey(), entry.getValue().get());
            }
            return hashCount;
        }
        
        public void reset() {
            totalQueries.set(0);
            queryTypeCount.values().forEach(counter -> counter.set(0));
            tableAccessCount.clear();
            queryHashCount.clear();
        }
    }
}