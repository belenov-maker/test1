package com.sqlsniffer.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SnifferConfigTest {

    @Test
    void testDefaultConfiguration() {
        SnifferConfig config = SnifferConfig.builder().build();
        
        assertEquals("localhost", config.getHost());
        assertEquals(5432, config.getPort());
        assertEquals(0, config.getDuration());
        assertEquals("./reports", config.getOutputDir());
        assertEquals(SnifferConfig.CaptureMode.NETWORK, config.getMode());
        assertFalse(config.isVerbose());
        assertEquals(10000, config.getBufferSize());
        assertEquals(60, config.getReportInterval());
    }

    @Test
    void testBuilderPattern() {
        SnifferConfig config = SnifferConfig.builder()
                .host("testhost")
                .port(5433)
                .duration(300)
                .outputDir("/tmp/reports")
                .mode(SnifferConfig.CaptureMode.PROXY)
                .verbose(true)
                .build();
        
        assertEquals("testhost", config.getHost());
        assertEquals(5433, config.getPort());
        assertEquals(300, config.getDuration());
        assertEquals("/tmp/reports", config.getOutputDir());
        assertEquals(SnifferConfig.CaptureMode.PROXY, config.getMode());
        assertTrue(config.isVerbose());
        assertEquals(10000, config.getBufferSize()); // default value
        assertEquals(60, config.getReportInterval()); // default value
    }

    @Test
    void testCaptureModeEnum() {
        assertEquals(3, SnifferConfig.CaptureMode.values().length);
        assertTrue(SnifferConfig.CaptureMode.valueOf("NETWORK") == SnifferConfig.CaptureMode.NETWORK);
        assertTrue(SnifferConfig.CaptureMode.valueOf("PROXY") == SnifferConfig.CaptureMode.PROXY);
        assertTrue(SnifferConfig.CaptureMode.valueOf("LOG") == SnifferConfig.CaptureMode.LOG);
    }
}