package server;

import common.ChatLogger;
import common.Message;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ChatServer
 * ----------
 * Entry point for the server side of the application.
 *
 * Responsibilities:
 *  - Open a ServerSocket and accept incoming client connections forever.
 *  - Hand each accepted Socket to a new ClientHandler, run on its own
 *    thread from a cached thread pool (one thread per connected client).
 *  - Own the single source of truth for "who is connected right now"
 *    (a ConcurrentHashMap of username -> ClientHandler) so ClientHandler
 *    instances never need to know about each other directly.
 *  - Provide broadcast / private-send / rename / list helpers that every
 *    ClientHandler calls into.
 *
 * Run with:  java server.ChatServer [port]
 * Default port is 5000 if none is supplied.
 */
public class ChatServer {

    public static final int DEFAULT_PORT = 5000;

    // username -> handler, shared across all client threads.
    private static final ConcurrentHashMap<String, ClientHandler> clients = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length >= 1) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port '" + args[0] + "', falling back to " + DEFAULT_PORT);
            }
        }

        ExecutorService pool = Executors.newCachedThreadPool();

        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("=======================================");
            System.out.println(" Chat Server started on port " + port);
            System.out.println(" Waiting for clients to connect...");
            System.out.println("=======================================");
            ChatLogger.log("SERVER STARTED on port " + port);

            // Graceful shutdown on Ctrl+C: close the listening socket so the
            // accept() loop below exits cleanly instead of leaving it hanging.
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\nShutting down server...");
                ChatLogger.log("SERVER SHUTTING DOWN");
                pool.shutdownNow();
            }));

            while (!serverSocket.isClosed()) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New connection from " + clientSocket.getRemoteSocketAddress());
                pool.execute(new ClientHandler(clientSocket));
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        } finally {
            pool.shutdown();
        }
    }

    // ---------------------------------------------------------------
    // Shared registry operations, called by ClientHandler instances.
    // ConcurrentHashMap methods below are individually atomic, which is
    // enough here because each operation is a single check-and-act step.
    // ---------------------------------------------------------------

    /** Attempts to reserve a username. Returns true if it was free and is now taken. */
    static boolean register(String username, ClientHandler handler) {
        return clients.putIfAbsent(username, handler) == null;
    }

    /** Removes a username from the registry (used on disconnect or rename). */
    static void unregister(String username) {
        clients.remove(username);
    }

    static boolean isTaken(String username) {
        return clients.containsKey(username);
    }

    static ClientHandler get(String username) {
        return clients.get(username);
    }

    static Set<String> listUsernames() {
        return Collections.unmodifiableSet(new TreeSet<>(clients.keySet()));
    }

    /** Sends a line to every connected client except the excluded handler (may be null). */
    static void broadcast(String line, ClientHandler exclude) {
        for (ClientHandler handler : clients.values()) {
            if (handler != exclude) {
                handler.sendLine(line);
            }
        }
    }

    /** Convenience wrapper: broadcasts a formatted SYSTEM notice and logs it. */
    static void broadcastSystem(String text) {
        String line = Message.formatSystem(text);
        broadcast(line, null);
        ChatLogger.log(line);
        System.out.println(line);
    }
}
