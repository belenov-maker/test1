package com.sqlsniffer.reporting;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.core.QueryProcessor;
import com.sqlsniffer.model.QueryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class ReportGenerator {
    
    private static final Logger logger = LoggerFactory.getLogger(ReportGenerator.class);
    
    private final SnifferConfig config;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ObjectMapper objectMapper;
    private final List<QueryInfo> capturedQueries = Collections.synchronizedList(new ArrayList<>());
    private QueryProcessor queryProcessor;
    
    public ReportGenerator(SnifferConfig config) {
        this.config = config;
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.enable(SerializationFeature.INDENT_OUTPUT);
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }
    
    public void setQueryProcessor(QueryProcessor queryProcessor) {
        this.queryProcessor = queryProcessor;
    }
    
    public void start() throws Exception {
        if (running.getAndSet(true)) {
            logger.warn("Report generator is already running");
            return;
        }
        
        logger.info("Starting report generator");
        
        // Create output directory
        Path outputPath = Paths.get(config.getOutputDir());
        if (!Files.exists(outputPath)) {
            Files.createDirectories(outputPath);
            logger.info("Created output directory: {}", outputPath);
        }
        
        // Start report generation thread
        Thread reportThread = new Thread(() -> {
            while (running.get()) {
                try {
                    Thread.sleep(config.getReportInterval() * 1000L);
                    generateReports();
                } catch (InterruptedException e) {
                    if (running.get()) {
                        logger.error("Report generator interrupted", e);
                    }
                    break;
                } catch (Exception e) {
                    logger.error("Error generating reports", e);
                }
            }
        });
        
        reportThread.setDaemon(true);
        reportThread.start();
        
        // Start query collection thread
        if (queryProcessor != null) {
            Thread collectionThread = new Thread(() -> {
                BlockingQueue<QueryInfo> outputQueue = queryProcessor.getOutputQueue();
                while (running.get()) {
                    try {
                        QueryInfo queryInfo = outputQueue.take();
                        capturedQueries.add(queryInfo);
                    } catch (InterruptedException e) {
                        if (running.get()) {
                            logger.error("Query collection interrupted", e);
                        }
                        break;
                    }
                }
            });
            
            collectionThread.setDaemon(true);
            collectionThread.start();
        }
    }
    
    public void stop() {
        if (!running.getAndSet(false)) {
            logger.warn("Report generator is not running");
            return;
        }
        
        logger.info("Stopping report generator");
        
        try {
            generateFinalReports();
        } catch (Exception e) {
            logger.error("Error generating final reports", e);
        }
    }
    
    private void generateReports() throws IOException {
        logger.info("Generating reports...");
        
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        
        // Generate JSON report
        generateJsonReport(timestamp);
        
        // Generate HTML report
        generateHtmlReport(timestamp);
        
        // Generate CSV report
        generateCsvReport(timestamp);
        
        // Generate summary report
        generateSummaryReport(timestamp);
        
        logger.info("Reports generated successfully");
    }
    
    private void generateFinalReports() throws IOException {
        logger.info("Generating final reports...");
        
        String timestamp = "final_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        
        generateJsonReport(timestamp);
        generateHtmlReport(timestamp);
        generateCsvReport(timestamp);
        generateSummaryReport(timestamp);
        
        logger.info("Final reports generated successfully");
    }
    
    private void generateJsonReport(String timestamp) throws IOException {
        String filename = String.format("queries_%s.json", timestamp);
        Path reportPath = Paths.get(config.getOutputDir(), filename);
        
        synchronized (capturedQueries) {
            objectMapper.writeValue(reportPath.toFile(), capturedQueries);
        }
        
        logger.debug("Generated JSON report: {}", reportPath);
    }
    
    private void generateHtmlReport(String timestamp) throws IOException {
        String filename = String.format("report_%s.html", timestamp);
        Path reportPath = Paths.get(config.getOutputDir(), filename);
        
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n");
        html.append("<html>\n<head>\n");
        html.append("<title>PostgreSQL Query Sniffer Report</title>\n");
        html.append("<style>\n");
        html.append("body { font-family: Arial, sans-serif; margin: 20px; }\n");
        html.append("table { border-collapse: collapse; width: 100%; }\n");
        html.append("th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }\n");
        html.append("th { background-color: #f2f2f2; }\n");
        html.append("tr:nth-child(even) { background-color: #f9f9f9; }\n");
        html.append(".query { max-width: 300px; word-wrap: break-word; }\n");
        html.append(".summary { background-color: #e7f3ff; padding: 15px; margin-bottom: 20px; border-radius: 5px; }\n");
        html.append("</style>\n");
        html.append("</head>\n<body>\n");
        
        html.append("<h1>PostgreSQL Query Sniffer Report</h1>\n");
        html.append("<p>Generated: ").append(LocalDateTime.now()).append("</p>\n");
        
        // Summary section
        generateHtmlSummary(html);
        
        // Query details table
        html.append("<h2>Query Details</h2>\n");
        html.append("<table>\n");
        html.append("<tr><th>Timestamp</th><th>Type</th><th>Database</th><th>User</th><th>Client</th><th>Execution Time</th><th>Query</th></tr>\n");
        
        synchronized (capturedQueries) {
            for (QueryInfo query : capturedQueries) {
                html.append("<tr>");
                html.append("<td>").append(query.getTimestamp()).append("</td>");
                html.append("<td>").append(query.getQueryType()).append("</td>");
                html.append("<td>").append(query.getDatabase() != null ? query.getDatabase() : "").append("</td>");
                html.append("<td>").append(query.getUsername() != null ? query.getUsername() : "").append("</td>");
                html.append("<td>").append(query.getClientAddress() != null ? query.getClientAddress() : "").append("</td>");
                html.append("<td>").append(query.getExecutionTime() != null ? query.getExecutionTime() + "ms" : "").append("</td>");
                html.append("<td class=\"query\">").append(escapeHtml(truncateQuery(query.getQuery()))).append("</td>");
                html.append("</tr>\n");
            }
        }
        
        html.append("</table>\n");
        html.append("</body>\n</html>");
        
        try (FileWriter writer = new FileWriter(reportPath.toFile())) {
            writer.write(html.toString());
        }
        
        logger.debug("Generated HTML report: {}", reportPath);
    }
    
    private void generateHtmlSummary(StringBuilder html) {
        html.append("<div class=\"summary\">\n");
        html.append("<h2>Summary</h2>\n");
        
        synchronized (capturedQueries) {
            html.append("<p><strong>Total Queries:</strong> ").append(capturedQueries.size()).append("</p>\n");
            
            // Query type distribution
            Map<QueryInfo.QueryType, Long> typeDistribution = capturedQueries.stream()
                    .collect(Collectors.groupingBy(
                            q -> q.getQueryType() != null ? q.getQueryType() : QueryInfo.QueryType.UNKNOWN,
                            Collectors.counting()));
            
            html.append("<p><strong>Query Types:</strong></p>\n<ul>\n");
            for (Map.Entry<QueryInfo.QueryType, Long> entry : typeDistribution.entrySet()) {
                html.append("<li>").append(entry.getKey()).append(": ").append(entry.getValue()).append("</li>\n");
            }
            html.append("</ul>\n");
            
            // Top tables
            Map<String, Long> tableAccess = capturedQueries.stream()
                    .filter(q -> q.getTables() != null)
                    .flatMap(q -> q.getTables().stream())
                    .collect(Collectors.groupingBy(table -> table, Collectors.counting()));
            
            if (!tableAccess.isEmpty()) {
                html.append("<p><strong>Most Accessed Tables:</strong></p>\n<ul>\n");
                tableAccess.entrySet().stream()
                        .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                        .limit(10)
                        .forEach(entry -> html.append("<li>").append(entry.getKey()).append(": ").append(entry.getValue()).append("</li>\n"));
                html.append("</ul>\n");
            }
        }
        
        html.append("</div>\n");
    }
    
    private void generateCsvReport(String timestamp) throws IOException {
        String filename = String.format("queries_%s.csv", timestamp);
        Path reportPath = Paths.get(config.getOutputDir(), filename);
        
        try (FileWriter writer = new FileWriter(reportPath.toFile())) {
            // CSV header
            writer.write("Timestamp,Type,Database,Username,ClientAddress,ExecutionTime,TablesCount,Query\n");
            
            synchronized (capturedQueries) {
                for (QueryInfo query : capturedQueries) {
                    writer.write(String.format("%s,%s,%s,%s,%s,%s,%d,\"%s\"\n",
                            query.getTimestamp(),
                            query.getQueryType(),
                            query.getDatabase() != null ? query.getDatabase() : "",
                            query.getUsername() != null ? query.getUsername() : "",
                            query.getClientAddress() != null ? query.getClientAddress() : "",
                            query.getExecutionTime() != null ? query.getExecutionTime() : "",
                            query.getTables() != null ? query.getTables().size() : 0,
                            escapeCSV(query.getQuery())
                    ));
                }
            }
        }
        
        logger.debug("Generated CSV report: {}", reportPath);
    }
    
    private void generateSummaryReport(String timestamp) throws IOException {
        String filename = String.format("summary_%s.json", timestamp);
        Path reportPath = Paths.get(config.getOutputDir(), filename);
        
        Map<String, Object> summary = new HashMap<>();
        summary.put("generatedAt", LocalDateTime.now());
        summary.put("totalQueries", capturedQueries.size());
        
        synchronized (capturedQueries) {
            // Query type distribution
            Map<QueryInfo.QueryType, Long> typeDistribution = capturedQueries.stream()
                    .collect(Collectors.groupingBy(
                            q -> q.getQueryType() != null ? q.getQueryType() : QueryInfo.QueryType.UNKNOWN,
                            Collectors.counting()));
            summary.put("queryTypeDistribution", typeDistribution);
            
            // Database distribution
            Map<String, Long> databaseDistribution = capturedQueries.stream()
                    .filter(q -> q.getDatabase() != null)
                    .collect(Collectors.groupingBy(QueryInfo::getDatabase, Collectors.counting()));
            summary.put("databaseDistribution", databaseDistribution);
            
            // User distribution
            Map<String, Long> userDistribution = capturedQueries.stream()
                    .filter(q -> q.getUsername() != null)
                    .collect(Collectors.groupingBy(QueryInfo::getUsername, Collectors.counting()));
            summary.put("userDistribution", userDistribution);
            
            // Table access statistics
            Map<String, Long> tableAccess = capturedQueries.stream()
                    .filter(q -> q.getTables() != null)
                    .flatMap(q -> q.getTables().stream())
                    .collect(Collectors.groupingBy(table -> table, Collectors.counting()));
            summary.put("tableAccessCount", tableAccess);
            
            // Execution time statistics
            OptionalDouble avgExecutionTime = capturedQueries.stream()
                    .filter(q -> q.getExecutionTime() != null)
                    .mapToLong(QueryInfo::getExecutionTime)
                    .average();
            if (avgExecutionTime.isPresent()) {
                summary.put("averageExecutionTime", avgExecutionTime.getAsDouble());
            }
        }
        
        objectMapper.writeValue(reportPath.toFile(), summary);
        
        logger.debug("Generated summary report: {}", reportPath);
    }
    
    private String truncateQuery(String query) {
        if (query == null) return "";
        return query.length() > 200 ? query.substring(0, 200) + "..." : query;
    }
    
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&#39;");
    }
    
    private String escapeCSV(String text) {
        if (text == null) return "";
        return text.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ");
    }
}