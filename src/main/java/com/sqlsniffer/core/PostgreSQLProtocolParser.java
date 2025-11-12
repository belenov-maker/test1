package com.sqlsniffer.core;

import com.sqlsniffer.model.QueryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PostgreSQLProtocolParser {
    
    private static final Logger logger = LoggerFactory.getLogger(PostgreSQLProtocolParser.class);
    
    // PostgreSQL message types
    private static final byte QUERY_MESSAGE = 'Q';
    private static final byte PARSE_MESSAGE = 'P';
    private static final byte BIND_MESSAGE = 'B';
    private static final byte EXECUTE_MESSAGE = 'E';
    private static final byte COMMAND_COMPLETE = 'C';
    private static final byte ERROR_RESPONSE = 'E';
    
    public QueryInfo parseMessage(byte[] payload, String srcAddress, String dstAddress, int srcPort, int dstPort) {
        if (payload.length < 5) {
            return null; // Too short to be a valid PostgreSQL message
        }
        
        try {
            ByteBuffer buffer = ByteBuffer.wrap(payload);
            
            // Check if this looks like a PostgreSQL message
            byte messageType = buffer.get();
            int messageLength = buffer.getInt();
            
            if (messageLength < 4 || messageLength > payload.length - 1) {
                return null; // Invalid message length
            }
            
            QueryInfo queryInfo = null;
            
            switch (messageType) {
                case QUERY_MESSAGE:
                    queryInfo = parseQueryMessage(buffer, messageLength - 4);
                    break;
                case PARSE_MESSAGE:
                    queryInfo = parseParseMessage(buffer, messageLength - 4);
                    break;
                case BIND_MESSAGE:
                    queryInfo = parseBindMessage(buffer, messageLength - 4);
                    break;
                case EXECUTE_MESSAGE:
                    queryInfo = parseExecuteMessage(buffer, messageLength - 4);
                    break;
                default:
                    // Not a query-related message
                    return null;
            }
            
            if (queryInfo != null) {
                queryInfo.setId(UUID.randomUUID().toString());
                queryInfo.setTimestamp(LocalDateTime.now());
                queryInfo.setClientAddress(srcAddress);
                
                // Determine query type
                if (queryInfo.getQuery() != null) {
                    queryInfo.setQueryType(determineQueryType(queryInfo.getQuery()));
                    queryInfo.setQueryHash(generateQueryHash(queryInfo.getQuery()));
                    queryInfo.setNormalizedQuery(normalizeQuery(queryInfo.getQuery()));
                }
            }
            
            return queryInfo;
            
        } catch (Exception e) {
            logger.debug("Error parsing PostgreSQL message", e);
            return null;
        }
    }
    
    private QueryInfo parseQueryMessage(ByteBuffer buffer, int messageLength) {
        try {
            byte[] queryBytes = new byte[messageLength - 1]; // -1 for null terminator
            buffer.get(queryBytes);
            
            String query = new String(queryBytes, StandardCharsets.UTF_8).trim();
            if (query.isEmpty()) {
                return null;
            }
            
            QueryInfo queryInfo = new QueryInfo(query);
            return queryInfo;
            
        } catch (Exception e) {
            logger.debug("Error parsing query message", e);
            return null;
        }
    }
    
    private QueryInfo parseParseMessage(ByteBuffer buffer, int messageLength) {
        try {
            // Parse message format: statement_name\0query\0param_count[param_types...]
            List<String> parts = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            
            for (int i = 0; i < messageLength; i++) {
                byte b = buffer.get();
                if (b == 0) {
                    parts.add(current.toString());
                    current = new StringBuilder();
                } else {
                    current.append((char) b);
                }
            }
            
            if (parts.size() >= 2) {
                String statementName = parts.get(0);
                String query = parts.get(1);
                
                if (!query.trim().isEmpty()) {
                    QueryInfo queryInfo = new QueryInfo(query);
                    return queryInfo;
                }
            }
            
            return null;
            
        } catch (Exception e) {
            logger.debug("Error parsing parse message", e);
            return null;
        }
    }
    
    private QueryInfo parseBindMessage(ByteBuffer buffer, int messageLength) {
        // Bind messages don't contain the actual query, just parameter values
        // We could potentially track these for prepared statement analysis
        return null;
    }
    
    private QueryInfo parseExecuteMessage(ByteBuffer buffer, int messageLength) {
        // Execute messages reference prepared statements by name
        // We could potentially track these for prepared statement analysis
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
    
    private String generateQueryHash(String query) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(normalizeQuery(query).getBytes(StandardCharsets.UTF_8));
            
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            
            return hexString.toString().substring(0, 16); // First 16 characters
            
        } catch (Exception e) {
            logger.error("Error generating query hash", e);
            return "unknown";
        }
    }
    
    private String normalizeQuery(String query) {
        if (query == null) {
            return "";
        }
        
        // Basic normalization: remove extra whitespace, convert to lowercase
        return query.replaceAll("\\s+", " ")
                   .replaceAll("'[^']*'", "'?'")  // Replace string literals
                   .replaceAll("\\b\\d+\\b", "?") // Replace numeric literals
                   .trim()
                   .toLowerCase();
    }
}