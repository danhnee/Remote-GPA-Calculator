package com.remotegpa.server;

import com.remotegpa.common.ProtocolConstants;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Multi-threaded TCP Server listening on port 8888 (configurable) using FixedThreadPool.
 * Supports graceful shutdown via stop() and JVM shutdown hook.
 */
public class GpaServer {

    private final int configuredPort;
    private final int threadPoolSize;
    private final DatabaseManager dbManager;
    private final GpaService gpaService;
    private final Map<String, String> activeSessions = new ConcurrentHashMap<>();
    private final AtomicBoolean running = new AtomicBoolean(false);

    private ServerSocket serverSocket;
    private ExecutorService executorService;

    public GpaServer(int port, String dbFilePath, int threadPoolSize) {
        this.configuredPort = port;
        this.threadPoolSize = threadPoolSize;
        this.gpaService = new GpaService();
        this.dbManager = new DatabaseManager(dbFilePath, this.gpaService);
    }

    public GpaServer() {
        this(ProtocolConstants.DEFAULT_PORT, "gpa_system.db", ProtocolConstants.DEFAULT_THREAD_POOL_SIZE);
    }

    /**
     * Binds ServerSocket and enters blocking accept loop.
     */
    public void start() throws IOException {
        bind();
        acceptLoop();
    }

    /**
     * Binds ServerSocket and starts the accept loop on a dedicated daemon thread (useful for tests).
     */
    public void startAsync() throws IOException {
        bind();
        Thread acceptThread = new Thread(this::acceptLoop, "gpa-server-acceptor");
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    private void bind() throws IOException {
        serverSocket = new ServerSocket(configuredPort);
        executorService = Executors.newFixedThreadPool(threadPoolSize);
        running.set(true);
        ServerLogger.info("Remote GPA TCP Server started on port " + getActualPort()
            + " (threadPool=" + threadPoolSize + ")");
    }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket clientSocket = serverSocket.accept();
                executorService.submit(new ClientHandler(clientSocket, dbManager, gpaService, activeSessions));
            } catch (SocketException e) {
                if (!running.get()) {
                    ServerLogger.info("ServerSocket closed cleanly during shutdown.");
                    break;
                }
                ServerLogger.warn("SocketException on accept: " + e.getMessage());
            } catch (IOException e) {
                if (running.get()) {
                    ServerLogger.error("I/O error accepting client connection", e);
                }
            }
        }
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) {
            return;
        }
        ServerLogger.info("Shutting down Remote GPA TCP Server...");
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException e) {
                ServerLogger.error("Error closing ServerSocket", e);
            }
        }
        if (executorService != null) {
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        activeSessions.clear();
        ServerLogger.info("Remote GPA TCP Server stopped.");
    }

    public int getActualPort() {
        return serverSocket != null ? serverSocket.getLocalPort() : configuredPort;
    }

    public boolean isRunning() {
        return running.get();
    }

    public GpaService getGpaService() {
        return gpaService;
    }

    public DatabaseManager getDbManager() {
        return dbManager;
    }

    public static void main(String[] args) {
        int port = ProtocolConstants.DEFAULT_PORT;
        String dbPath = "gpa_system.db";
        if (args.length >= 1) {
            port = Integer.parseInt(args[0]);
        }
        if (args.length >= 2) {
            dbPath = args[1];
        }

        GpaServer server = new GpaServer(port, dbPath, ProtocolConstants.DEFAULT_THREAD_POOL_SIZE);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "gpa-server-shutdown"));

        try {
            server.start();
        } catch (IOException e) {
            ServerLogger.error("Cannot start GpaServer on port " + port, e);
        }
    }
}
