package com.sqlsniffer.core;

import com.sqlsniffer.config.SnifferConfig;
import com.sqlsniffer.model.QueryInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.*;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class PostgreSQLProxy {
    
    private static final Logger logger = LoggerFactory.getLogger(PostgreSQLProxy.class);
    
    private final SnifferConfig config;
    private final BlockingQueue<QueryInfo> queryQueue;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final PostgreSQLProtocolParser protocolParser;
    private ServerSocket serverSocket;
    private ExecutorService executor;
    
    public PostgreSQLProxy(SnifferConfig config, BlockingQueue<QueryInfo> queryQueue) {
        this.config = config;
        this.queryQueue = queryQueue;
        this.protocolParser = new PostgreSQLProtocolParser();
    }
    
    public void start() throws IOException {
        if (running.getAndSet(true)) {
            logger.warn("PostgreSQL proxy is already running");
            return;
        }
        
        int listenPort = config.getProxy().getListenPort();
        serverSocket = new ServerSocket(listenPort);
        executor = Executors.newCachedThreadPool();
        
        logger.info("PostgreSQL proxy listening on port {}", listenPort);
        logger.info("Forwarding to {}:{}", config.getProxy().getTargetHost(), config.getProxy().getTargetPort());
        
        executor.submit(() -> {
            while (running.get() && !serverSocket.isClosed()) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    logger.debug("New client connection from {}", clientSocket.getRemoteSocketAddress());
                    
                    executor.submit(() -> handleClientConnection(clientSocket));
                    
                } catch (IOException e) {
                    if (running.get()) {
                        logger.error("Error accepting client connection", e);
                    }
                }
            }
        });
    }
    
    public void stop() {
        if (!running.getAndSet(false)) {
            logger.warn("PostgreSQL proxy is not running");
            return;
        }
        
        logger.info("Stopping PostgreSQL proxy");
        
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            logger.error("Error closing server socket", e);
        }
        
        if (executor != null) {
            executor.shutdown();
        }
    }
    
    private void handleClientConnection(Socket clientSocket) {
        Socket serverSocket = null;
        
        try {
            // Connect to the actual PostgreSQL server
            serverSocket = new Socket(config.getProxy().getTargetHost(), config.getProxy().getTargetPort());
            
            logger.debug("Connected to PostgreSQL server at {}:{}", 
                    config.getProxy().getTargetHost(), config.getProxy().getTargetPort());
            
            // Set up streams
            InputStream clientIn = clientSocket.getInputStream();
            OutputStream clientOut = clientSocket.getOutputStream();
            InputStream serverIn = serverSocket.getInputStream();
            OutputStream serverOut = serverSocket.getOutputStream();
            
            // Start forwarding threads
            Thread clientToServer = new Thread(() -> 
                    forwardData(clientIn, serverOut, "client->server", clientSocket.getRemoteSocketAddress().toString()));
            Thread serverToClient = new Thread(() -> 
                    forwardData(serverIn, clientOut, "server->client", clientSocket.getRemoteSocketAddress().toString()));
            
            clientToServer.start();
            serverToClient.start();
            
            // Wait for both threads to complete
            clientToServer.join();
            serverToClient.join();
            
        } catch (Exception e) {
            logger.error("Error handling client connection", e);
        } finally {
            try {
                if (clientSocket != null && !clientSocket.isClosed()) {
                    clientSocket.close();
                }
                if (serverSocket != null && !serverSocket.isClosed()) {
                    serverSocket.close();
                }
            } catch (IOException e) {
                logger.error("Error closing sockets", e);
            }
        }
    }
    
    private void forwardData(InputStream input, OutputStream output, String direction, String clientAddress) {
        byte[] buffer = new byte[8192];
        
        try {
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
                output.flush();
                
                // Parse PostgreSQL protocol messages for queries
                if ("client->server".equals(direction)) {
                    byte[] messageData = new byte[bytesRead];
                    System.arraycopy(buffer, 0, messageData, 0, bytesRead);
                    
                    QueryInfo queryInfo = protocolParser.parseMessage(messageData, clientAddress, 
                            config.getHost(), 0, config.getPort());
                    
                    if (queryInfo != null) {
                        if (!queryQueue.offer(queryInfo)) {
                            logger.warn("Query queue is full, dropping query");
                        }
                    }
                }
            }
        } catch (IOException e) {
            if (running.get()) {
                logger.debug("Connection closed: {}", direction);
            }
        }
    }
}