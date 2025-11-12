package com.sqlsniffer.core;

import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.model.QueryInfo;
import org.pcap4j.core.*;
import org.pcap4j.packet.IpV4Packet;
import org.pcap4j.packet.Packet;
import org.pcap4j.packet.TcpPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public class QueryCapture {
    
    private static final Logger logger = LoggerFactory.getLogger(QueryCapture.class);
    
    private final SnifferConfig config;
    private final BlockingQueue<QueryInfo> queryQueue;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final PostgreSQLProtocolParser protocolParser;
    private PcapHandle handle;
    private Pattern queryFilterPattern;
    
    public QueryCapture(SnifferConfig config) {
        this.config = config;
        this.queryQueue = new LinkedBlockingQueue<>(config.getBufferSize());
        this.protocolParser = new PostgreSQLProtocolParser();
        
        if (config.getQueryFilter() != null && !config.getQueryFilter().trim().isEmpty()) {
            this.queryFilterPattern = Pattern.compile(config.getQueryFilter(), Pattern.CASE_INSENSITIVE);
        }
    }
    
    public void start() throws Exception {
        if (running.getAndSet(true)) {
            logger.warn("Query capture is already running");
            return;
        }
        
        logger.info("Starting query capture in {} mode", config.getMode());
        
        switch (config.getMode()) {
            case NETWORK:
                startNetworkCapture();
                break;
            case PROXY:
                startProxyCapture();
                break;
            case LOG:
                startLogCapture();
                break;
            default:
                throw new IllegalArgumentException("Unsupported capture mode: " + config.getMode());
        }
    }
    
    public void stop() {
        if (!running.getAndSet(false)) {
            logger.warn("Query capture is not running");
            return;
        }
        
        logger.info("Stopping query capture");
        
        if (handle != null && handle.isOpen()) {
            try {
                handle.breakLoop();
                handle.close();
            } catch (Exception e) {
                logger.error("Error closing pcap handle", e);
            }
        }
    }
    
    public BlockingQueue<QueryInfo> getQueryQueue() {
        return queryQueue;
    }
    
    private void startNetworkCapture() throws Exception {
        logger.info("Starting network packet capture on interface: {}", config.getNetworkInterface());
        
        PcapNetworkInterface nif = getNetworkInterface();
        if (nif == null) {
            throw new RuntimeException("Network interface not found: " + config.getNetworkInterface());
        }
        
        handle = nif.openLive(65536, PcapNetworkInterface.PromiscuousMode.PROMISCUOUS, 10);
        
        // Set filter for PostgreSQL traffic (port 5432 by default)
        String filter = String.format("tcp port %d", config.getPort());
        handle.setFilter(filter, BpfProgram.BpfCompileMode.OPTIMIZE);
        
        logger.info("Capturing packets with filter: {}", filter);
        
        PacketListener listener = packet -> {
            try {
                processPacket(packet);
            } catch (Exception e) {
                logger.error("Error processing packet", e);
            }
        };
        
        // Start packet capture loop
        try {
            handle.loop(-1, listener);
        } catch (InterruptedException e) {
            logger.info("Packet capture interrupted");
        } catch (Exception e) {
            if (running.get()) {
                logger.error("Error in packet capture loop", e);
            }
        }
    }
    
    private void startProxyCapture() throws Exception {
        logger.info("Starting JDBC proxy capture on port: {}", config.getProxy().getListenPort());
        
        PostgreSQLProxy proxy = new PostgreSQLProxy(config, queryQueue);
        proxy.start();
    }
    
    private void startLogCapture() throws Exception {
        logger.info("Starting log file capture from: {}", config.getLogging().getLogFile());
        
        PostgreSQLLogParser logParser = new PostgreSQLLogParser(config, queryQueue);
        logParser.start();
    }
    
    private PcapNetworkInterface getNetworkInterface() throws PcapNativeException {
        if ("any".equals(config.getNetworkInterface())) {
            return Pcaps.findAllDevs().stream()
                    .filter(nif -> nif.getAddresses().stream()
                            .anyMatch(addr -> addr.getAddress() != null))
                    .findFirst()
                    .orElse(null);
        } else {
            return Pcaps.getDevByName(config.getNetworkInterface());
        }
    }
    
    private void processPacket(Packet packet) {
        try {
            if (packet.contains(TcpPacket.class)) {
                TcpPacket tcpPacket = packet.get(TcpPacket.class);
                IpV4Packet ipPacket = packet.get(IpV4Packet.class);
                
                if (ipPacket != null && tcpPacket != null) {
                    byte[] payload = tcpPacket.getPayload() != null ? 
                            tcpPacket.getPayload().getRawData() : new byte[0];
                    
                    if (payload.length > 0) {
                        String srcAddress = ipPacket.getHeader().getSrcAddr().getHostAddress();
                        String dstAddress = ipPacket.getHeader().getDstAddr().getHostAddress();
                        int srcPort = tcpPacket.getHeader().getSrcPort().valueAsInt();
                        int dstPort = tcpPacket.getHeader().getDstPort().valueAsInt();
                        
                        // Process PostgreSQL protocol messages
                        QueryInfo queryInfo = protocolParser.parseMessage(payload, srcAddress, dstAddress, srcPort, dstPort);
                        
                        if (queryInfo != null && shouldIncludeQuery(queryInfo)) {
                            if (!queryQueue.offer(queryInfo)) {
                                logger.warn("Query queue is full, dropping query");
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.error("Error processing packet", e);
        }
    }
    
    private boolean shouldIncludeQuery(QueryInfo queryInfo) {
        if (queryInfo.getQuery() == null || queryInfo.getQuery().trim().isEmpty()) {
            return false;
        }
        
        if (queryFilterPattern != null) {
            return queryFilterPattern.matcher(queryInfo.getQuery()).find();
        }
        
        return true;
    }
}