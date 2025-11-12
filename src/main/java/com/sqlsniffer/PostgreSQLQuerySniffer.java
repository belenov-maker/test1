package com.sqlsniffer;

import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.core.QueryCapture;
import com.sqlsniffer.core.QueryProcessor;
import com.sqlsniffer.model.QueryInfo;
import com.sqlsniffer.reporting.ReportGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Command(name = "postgresql-query-sniffer", 
         mixinStandardHelpOptions = true, 
         version = "1.0.0",
         description = "Sniffs and analyzes PostgreSQL queries")
public class PostgreSQLQuerySniffer implements Callable<Integer> {
    
    private static final Logger logger = LoggerFactory.getLogger(PostgreSQLQuerySniffer.class);
    
    @Option(names = {"-c", "--config"}, 
            description = "Configuration file path", 
            defaultValue = "sniffer-config.yml")
    private String configFile;
    
    @Option(names = {"-h", "--host"}, 
            description = "PostgreSQL host to monitor", 
            defaultValue = "localhost")
    private String host;
    
    @Option(names = {"-p", "--port"}, 
            description = "PostgreSQL port to monitor", 
            defaultValue = "5432")
    private int port;
    
    @Option(names = {"-d", "--duration"}, 
            description = "Monitoring duration in seconds (0 for infinite)", 
            defaultValue = "0")
    private int duration;
    
    @Option(names = {"-o", "--output"}, 
            description = "Output directory for reports", 
            defaultValue = "./reports")
    private String outputDir;
    
    @Option(names = {"--mode"}, 
            description = "Capture mode: NETWORK, PROXY, or LOG", 
            defaultValue = "NETWORK")
    private String mode;
    
    @Option(names = {"--interface"}, 
            description = "Network interface to capture on", 
            defaultValue = "any")
    private String networkInterface;
    
    @Option(names = {"--filter"}, 
            description = "Query filter pattern (regex)")
    private String queryFilter;
    
    @Option(names = {"--verbose", "-v"}, 
            description = "Enable verbose logging")
    private boolean verbose;

    public static void main(String[] args) {
        int exitCode = new CommandLine(new PostgreSQLQuerySniffer()).execute(args);
        System.exit(exitCode);
    }

    @Override
    public Integer call() throws Exception {
        logger.info("Starting PostgreSQL Query Sniffer v1.0.0");
        
        try {
            // Load configuration
            SnifferConfig config = SnifferConfig.builder()
                    .host(host)
                    .port(port)
                    .duration(duration)
                    .outputDir(outputDir)
                    .mode(SnifferConfig.CaptureMode.valueOf(mode.toUpperCase()))
                    .networkInterface(networkInterface)
                    .queryFilter(queryFilter)
                    .verbose(verbose)
                    .build();
            
            logger.info("Configuration loaded: {}", config);
            
            // Initialize components
            QueryCapture queryCapture = new QueryCapture(config);
            QueryProcessor queryProcessor = new QueryProcessor(config);
            ReportGenerator reportGenerator = new ReportGenerator(config);
            
            // Wire components together
            reportGenerator.setQueryProcessor(queryProcessor);
            
            // Set up executor service
            ExecutorService executor = Executors.newFixedThreadPool(4);
            
            // Start query capture
            executor.submit(() -> {
                try {
                    queryCapture.start();
                } catch (Exception e) {
                    logger.error("Error in query capture", e);
                }
            });
            
            // Start query processing
            executor.submit(() -> {
                try {
                    queryProcessor.start();
                } catch (Exception e) {
                    logger.error("Error in query processing", e);
                }
            });
            
            // Start report generation
            executor.submit(() -> {
                try {
                    reportGenerator.start();
                } catch (Exception e) {
                    logger.error("Error in report generation", e);
                }
            });
            
            // Connect query capture to processor
            executor.submit(() -> {
                try {
                    while (true) {
                        QueryInfo queryInfo = queryCapture.getQueryQueue().take();
                        if (!queryProcessor.getInputQueue().offer(queryInfo)) {
                            logger.warn("Query processor input queue is full, dropping query");
                        }
                    }
                } catch (InterruptedException e) {
                    logger.info("Query forwarding interrupted");
                } catch (Exception e) {
                    logger.error("Error forwarding queries", e);
                }
            });
            
            // Handle shutdown
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("Shutting down PostgreSQL Query Sniffer...");
                queryCapture.stop();
                queryProcessor.stop();
                reportGenerator.stop();
                executor.shutdown();
                try {
                    if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                        executor.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    executor.shutdownNow();
                }
                logger.info("Shutdown complete");
            }));
            
            // Wait for specified duration or run indefinitely
            if (duration > 0) {
                Thread.sleep(duration * 1000L);
                logger.info("Monitoring duration completed");
            } else {
                logger.info("Monitoring indefinitely. Press Ctrl+C to stop.");
                Thread.currentThread().join();
            }
            
            return 0;
            
        } catch (Exception e) {
            logger.error("Fatal error in PostgreSQL Query Sniffer", e);
            return 1;
        }
    }
}