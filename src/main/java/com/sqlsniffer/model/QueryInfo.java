package com.sqlsniffer.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class QueryInfo {
    
    public enum QueryType {
        SELECT, INSERT, UPDATE, DELETE, CREATE, DROP, ALTER, TRUNCATE, UNKNOWN
    }
    
    @JsonProperty("id")
    private String id;
    
    @JsonProperty("timestamp")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime timestamp;
    
    @JsonProperty("query")
    private String query;
    
    @JsonProperty("queryType")
    private QueryType queryType;
    
    @JsonProperty("database")
    private String database;
    
    @JsonProperty("username")
    private String username;
    
    @JsonProperty("clientAddress")
    private String clientAddress;
    
    @JsonProperty("executionTime")
    private Long executionTime; // in milliseconds
    
    @JsonProperty("rowsAffected")
    private Integer rowsAffected;
    
    @JsonProperty("parameters")
    private List<String> parameters;
    
    @JsonProperty("tables")
    private List<String> tables;
    
    @JsonProperty("error")
    private String error;
    
    @JsonProperty("queryHash")
    private String queryHash;
    
    @JsonProperty("normalizedQuery")
    private String normalizedQuery;
    
    @JsonProperty("metadata")
    private Map<String, Object> metadata;

    public QueryInfo() {
        this.timestamp = LocalDateTime.now();
    }

    public QueryInfo(String query) {
        this();
        this.query = query;
    }

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    
    public String getQuery() { return query; }
    public void setQuery(String query) { this.query = query; }
    
    public QueryType getQueryType() { return queryType; }
    public void setQueryType(QueryType queryType) { this.queryType = queryType; }
    
    public String getDatabase() { return database; }
    public void setDatabase(String database) { this.database = database; }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getClientAddress() { return clientAddress; }
    public void setClientAddress(String clientAddress) { this.clientAddress = clientAddress; }
    
    public Long getExecutionTime() { return executionTime; }
    public void setExecutionTime(Long executionTime) { this.executionTime = executionTime; }
    
    public Integer getRowsAffected() { return rowsAffected; }
    public void setRowsAffected(Integer rowsAffected) { this.rowsAffected = rowsAffected; }
    
    public List<String> getParameters() { return parameters; }
    public void setParameters(List<String> parameters) { this.parameters = parameters; }
    
    public List<String> getTables() { return tables; }
    public void setTables(List<String> tables) { this.tables = tables; }
    
    public String getError() { return error; }
    public void setError(String error) { this.error = error; }
    
    public String getQueryHash() { return queryHash; }
    public void setQueryHash(String queryHash) { this.queryHash = queryHash; }
    
    public String getNormalizedQuery() { return normalizedQuery; }
    public void setNormalizedQuery(String normalizedQuery) { this.normalizedQuery = normalizedQuery; }
    
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    @Override
    public String toString() {
        return "QueryInfo{" +
                "id='" + id + '\'' +
                ", timestamp=" + timestamp +
                ", queryType=" + queryType +
                ", database='" + database + '\'' +
                ", username='" + username + '\'' +
                ", clientAddress='" + clientAddress + '\'' +
                ", executionTime=" + executionTime +
                ", rowsAffected=" + rowsAffected +
                ", query='" + (query != null && query.length() > 100 ? query.substring(0, 100) + "..." : query) + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        QueryInfo queryInfo = (QueryInfo) o;
        return Objects.equals(id, queryInfo.id) &&
                Objects.equals(timestamp, queryInfo.timestamp) &&
                Objects.equals(query, queryInfo.query) &&
                queryType == queryInfo.queryType &&
                Objects.equals(database, queryInfo.database) &&
                Objects.equals(username, queryInfo.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, timestamp, query, queryType, database, username);
    }
}