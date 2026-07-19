package client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * ChatClient
 * ----------
 * Console client. Two things have to happen at once: printing whatever the
 * server sends, and sending whatever the user types. A single thread can't
 * block on both, so we use two:
 *   - the main thread reads System.in and writes to the socket
 *   - a background "reader" thread reads the socket and prints to System.out
 *
 * Run with:  java client.ChatClient [username] [host] [port]
 * All arguments are optional; you'll be prompted for anything not supplied.
 */
public class ChatClient {

    private static final String DEFAULT_HOST = "127.0.0.1";
    private static final int DEFAULT_PORT = 5000;

    public static void main(String[] args) {
        BufferedReader console = new BufferedReader(new InputStreamReader(System.in));

        String host = args.length >= 2 ? args[1] : DEFAULT_HOST;
        int port = DEFAULT_PORT;
        if (args.length >= 3) {
            try {
                port = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port, using default " + DEFAULT_PORT);
            }
        }

        try (Socket socket = new Socket(host, port)) {
            System.out.println("Connected to chat server at " + host + ":" + port);

            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // --- Username handshake ---
            String username = args.length >= 1 ? args[0] : null;
            if (!completeHandshake(in, out, console, username)) {
                System.out.println("Could not register a username. Exiting.");
                return;
            }

            // --- Background thread: print everything the server sends ---
            Thread reader = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        System.out.println(line);
                    }
                    System.out.println("\n[Connection closed by server]");
                } catch (IOException e) {
                    System.out.println("\n[Connection lost: " + e.getMessage() + "]");
                }
            });
            reader.setDaemon(true);
            reader.start();

            System.out.println("Type your message and press Enter. Type /help for commands.");

            // --- Main thread: read stdin, send to server ---
            String userLine;
            while ((userLine = console.readLine()) != null) {
                out.println(userLine);
                if (userLine.trim().equals("/quit")) {
                    break;
                }
            }
            if (userLine == null) {
                // stdin closed (e.g. Ctrl+D) without an explicit /quit; tell the server anyway
                out.println("/quit");
            }

            // Give the reader thread a moment to print any responses still in
            // flight (e.g. the server's goodbye line, or replies to commands
            // sent just before /quit) before this try-with-resources block
            // closes the socket underneath it.
            try {
                reader.join(2000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        } catch (IOException e) {
            System.err.println("Cannot connect to server at " + host + ":" + port + " - " + e.getMessage());
        }
    }

    /**
     * Drives the ENTER_USERNAME / USERNAME_TAKEN / USERNAME_ACCEPTED handshake
     * defined in ClientHandler. Returns true once a username was accepted.
     */
    private static boolean completeHandshake(BufferedReader in, PrintWriter out, BufferedReader console, String presetUsername) throws IOException {
        String serverLine;
        while ((serverLine = in.readLine()) != null) {
            if (serverLine.equals("ENTER_USERNAME")) {
                String candidate = presetUsername;
                if (candidate == null || candidate.isBlank()) {
                    System.out.print("Enter your username: ");
                    candidate = console.readLine();
                    if (candidate == null) {
                        return false;
                    }
                }
                presetUsername = null; // only auto-use the preset once; re-prompt after that
                out.println(candidate.trim());
            } else if (serverLine.equals("USERNAME_TAKEN")) {
                System.out.println("That username is already taken, try another.");
            } else if (serverLine.startsWith("USERNAME_INVALID:")) {
                System.out.println(serverLine.substring("USERNAME_INVALID:".length()));
            } else if (serverLine.startsWith("USERNAME_ACCEPTED:")) {
                String accepted = serverLine.substring("USERNAME_ACCEPTED:".length());
                System.out.println("Username accepted: " + accepted);
                return true;
            }
        }
        return false;
    }
}
