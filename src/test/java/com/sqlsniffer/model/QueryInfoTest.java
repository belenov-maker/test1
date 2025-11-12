package com.sqlsniffer.model;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QueryInfoTest {

    @Test
    void testQueryInfoCreation() {
        LocalDateTime now = LocalDateTime.now();
        QueryInfo queryInfo = new QueryInfo();
        
        queryInfo.setId("test-id");
        queryInfo.setTimestamp(now);
        queryInfo.setQuery("SELECT * FROM users");
        queryInfo.setQueryType(QueryInfo.QueryType.SELECT);
        queryInfo.setDatabase("testdb");
        queryInfo.setUsername("testuser");
        queryInfo.setClientAddress("127.0.0.1");
        queryInfo.setExecutionTime(100L);
        queryInfo.setTables(Arrays.asList("users"));
        queryInfo.setQueryHash("hash123");
        queryInfo.setNormalizedQuery("select * from users");
        
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("queryLength", 20);
        queryInfo.setMetadata(metadata);
        
        assertEquals("test-id", queryInfo.getId());
        assertEquals(now, queryInfo.getTimestamp());
        assertEquals("SELECT * FROM users", queryInfo.getQuery());
        assertEquals(QueryInfo.QueryType.SELECT, queryInfo.getQueryType());
        assertEquals("testdb", queryInfo.getDatabase());
        assertEquals("testuser", queryInfo.getUsername());
        assertEquals("127.0.0.1", queryInfo.getClientAddress());
        assertEquals(100L, queryInfo.getExecutionTime());
        assertEquals(Arrays.asList("users"), queryInfo.getTables());
        assertEquals("hash123", queryInfo.getQueryHash());
        assertEquals("select * from users", queryInfo.getNormalizedQuery());
        assertEquals(20, queryInfo.getMetadata().get("queryLength"));
    }

    @Test
    void testQueryTypeEnum() {
        assertEquals(9, QueryInfo.QueryType.values().length);
        assertTrue(QueryInfo.QueryType.valueOf("SELECT") == QueryInfo.QueryType.SELECT);
        assertTrue(QueryInfo.QueryType.valueOf("INSERT") == QueryInfo.QueryType.INSERT);
        assertTrue(QueryInfo.QueryType.valueOf("UPDATE") == QueryInfo.QueryType.UPDATE);
        assertTrue(QueryInfo.QueryType.valueOf("DELETE") == QueryInfo.QueryType.DELETE);
        assertTrue(QueryInfo.QueryType.valueOf("CREATE") == QueryInfo.QueryType.CREATE);
        assertTrue(QueryInfo.QueryType.valueOf("DROP") == QueryInfo.QueryType.DROP);
        assertTrue(QueryInfo.QueryType.valueOf("ALTER") == QueryInfo.QueryType.ALTER);
        assertTrue(QueryInfo.QueryType.valueOf("TRUNCATE") == QueryInfo.QueryType.TRUNCATE);
        assertTrue(QueryInfo.QueryType.valueOf("UNKNOWN") == QueryInfo.QueryType.UNKNOWN);
    }

    @Test
    void testToString() {
        QueryInfo queryInfo = new QueryInfo();
        queryInfo.setId("test-id");
        queryInfo.setQuery("SELECT 1");
        queryInfo.setQueryType(QueryInfo.QueryType.SELECT);
        
        String toString = queryInfo.toString();
        assertTrue(toString.contains("test-id"));
        assertTrue(toString.contains("SELECT 1"));
        assertTrue(toString.contains("SELECT"));
    }
}