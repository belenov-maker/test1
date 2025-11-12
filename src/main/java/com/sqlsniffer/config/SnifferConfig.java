package com.sqlsniffer.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.File;
import java.io.IOException;
import java.util.Objects;

public class SnifferConfig {
    
    public enum CaptureMode {
        NETWORK,    // Capture packets from network interface
        PROXY,      // Act as a JDBC proxy
        LOG         // Parse PostgreSQL log files
    }
    
    @JsonProperty("host")
    private String host = "localhost";
    
    @JsonProperty("port")
    private int port = 5432;
    
    @JsonProperty("duration")
    private int duration = 0;
    
    @JsonProperty("outputDir")
    private String outputDir = "./reports";
    
    @JsonProperty("mode")
    private CaptureMode mode = CaptureMode.NETWORK;
    
    @JsonProperty("networkInterface")
    private String networkInterface = "any";
    
    @JsonProperty("queryFilter")
    private String queryFilter;
    
    @JsonProperty("verbose")
    private boolean verbose = false;
    
    @JsonProperty("bufferSize")
    private int bufferSize = 10000;
    
    @JsonProperty("reportInterval")
    private int reportInterval = 60; // seconds
    
    @JsonProperty("maxQueryLength")
    private int maxQueryLength = 10000;
    
    @JsonProperty("enableMetrics")
    private boolean enableMetrics = true;
    
    @JsonProperty("database")
    private DatabaseConfig database = new DatabaseConfig();
    
    @JsonProperty("proxy")
    private ProxyConfig proxy = new ProxyConfig();
    
    @JsonProperty("logging")
    private LoggingConfig logging = new LoggingConfig();

    public static class DatabaseConfig {
        @JsonProperty("username")
        private String username;
        
        @JsonProperty("password")
        private String password;
        
        @JsonProperty("database")
        private String database;
        
        @JsonProperty("ssl")
        private boolean ssl = false;

        // Getters and setters
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public String getDatabase() { return database; }
        public void setDatabase(String database) { this.database = database; }
        public boolean isSsl() { return ssl; }
        public void setSsl(boolean ssl) { this.ssl = ssl; }
    }
    
    public static class ProxyConfig {
        @JsonProperty("listenPort")
        private int listenPort = 5433;
        
        @JsonProperty("targetHost")
        private String targetHost = "localhost";
        
        @JsonProperty("targetPort")
        private int targetPort = 5432;

        // Getters and setters
        public int getListenPort() { return listenPort; }
        public void setListenPort(int listenPort) { this.listenPort = listenPort; }
        public String getTargetHost() { return targetHost; }
        public void setTargetHost(String targetHost) { this.targetHost = targetHost; }
        public int getTargetPort() { return targetPort; }
        public void setTargetPort(int targetPort) { this.targetPort = targetPort; }
    }
    
    public static class LoggingConfig {
        @JsonProperty("logFile")
        private String logFile;
        
        @JsonProperty("logLevel")
        private String logLevel = "INFO";
        
        @JsonProperty("enableFileOutput")
        private boolean enableFileOutput = true;

        // Getters and setters
        public String getLogFile() { return logFile; }
        public void setLogFile(String logFile) { this.logFile = logFile; }
        public String getLogLevel() { return logLevel; }
        public void setLogLevel(String logLevel) { this.logLevel = logLevel; }
        public boolean isEnableFileOutput() { return enableFileOutput; }
        public void setEnableFileOutput(boolean enableFileOutput) { this.enableFileOutput = enableFileOutput; }
    }

    // Static factory methods
    public static SnifferConfig fromFile(String configPath) throws IOException {
        ObjectMapper mapper = new ObjectMapper(new YAMLFactory());
        return mapper.readValue(new File(configPath), SnifferConfig.class);
    }
    
    public static Builder builder() {
        return new Builder();
    }
    
    public static class Builder {
        private SnifferConfig config = new SnifferConfig();
        
        public Builder host(String host) {
            config.host = host;
            return this;
        }
        
        public Builder port(int port) {
            config.port = port;
            return this;
        }
        
        public Builder duration(int duration) {
            config.duration = duration;
            return this;
        }
        
        public Builder outputDir(String outputDir) {
            config.outputDir = outputDir;
            return this;
        }
        
        public Builder mode(CaptureMode mode) {
            config.mode = mode;
            return this;
        }
        
        public Builder networkInterface(String networkInterface) {
            config.networkInterface = networkInterface;
            return this;
        }
        
        public Builder queryFilter(String queryFilter) {
            config.queryFilter = queryFilter;
            return this;
        }
        
        public Builder verbose(boolean verbose) {
            config.verbose = verbose;
            return this;
        }
        
        public SnifferConfig build() {
            return config;
        }
    }

    // Getters and setters
    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }
    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }
    public int getDuration() { return duration; }
    public void setDuration(int duration) { this.duration = duration; }
    public String getOutputDir() { return outputDir; }
    public void setOutputDir(String outputDir) { this.outputDir = outputDir; }
    public CaptureMode getMode() { return mode; }
    public void setMode(CaptureMode mode) { this.mode = mode; }
    public String getNetworkInterface() { return networkInterface; }
    public void setNetworkInterface(String networkInterface) { this.networkInterface = networkInterface; }
    public String getQueryFilter() { return queryFilter; }
    public void setQueryFilter(String queryFilter) { this.queryFilter = queryFilter; }
    public boolean isVerbose() { return verbose; }
    public void setVerbose(boolean verbose) { this.verbose = verbose; }
    public int getBufferSize() { return bufferSize; }
    public void setBufferSize(int bufferSize) { this.bufferSize = bufferSize; }
    public int getReportInterval() { return reportInterval; }
    public void setReportInterval(int reportInterval) { this.reportInterval = reportInterval; }
    public int getMaxQueryLength() { return maxQueryLength; }
    public void setMaxQueryLength(int maxQueryLength) { this.maxQueryLength = maxQueryLength; }
    public boolean isEnableMetrics() { return enableMetrics; }
    public void setEnableMetrics(boolean enableMetrics) { this.enableMetrics = enableMetrics; }
    public DatabaseConfig getDatabase() { return database; }
    public void setDatabase(DatabaseConfig database) { this.database = database; }
    public ProxyConfig getProxy() { return proxy; }
    public void setProxy(ProxyConfig proxy) { this.proxy = proxy; }
    public LoggingConfig getLogging() { return logging; }
    public void setLogging(LoggingConfig logging) { this.logging = logging; }

    @Override
    public String toString() {
        return "SnifferConfig{" +
                "host='" + host + '\'' +
                ", port=" + port +
                ", duration=" + duration +
                ", outputDir='" + outputDir + '\'' +
                ", mode=" + mode +
                ", networkInterface='" + networkInterface + '\'' +
                ", queryFilter='" + queryFilter + '\'' +
                ", verbose=" + verbose +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        SnifferConfig that = (SnifferConfig) o;
        return port == that.port &&
                duration == that.duration &&
                verbose == that.verbose &&
                Objects.equals(host, that.host) &&
                Objects.equals(outputDir, that.outputDir) &&
                mode == that.mode &&
                Objects.equals(networkInterface, that.networkInterface) &&
                Objects.equals(queryFilter, that.queryFilter);
    }

    @Override
    public int hashCode() {
        return Objects.hash(host, port, duration, outputDir, mode, networkInterface, queryFilter, verbose);
    }
}