package server;

import common.ChatLogger;
import common.Message;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * ClientHandler
 * -------------
 * Runs on its own thread (one per connected socket) so a slow or silent
 * client can never block anyone else. It owns exactly one Socket and talks
 * to the shared ChatServer registry to broadcast, send private messages,
 * and look up other users.
 *
 * Wire protocol (all lines are UTF-8 text terminated with '\n'):
 *
 *  Registration handshake:
 *    Server -> Client : "ENTER_USERNAME"
 *    Client -> Server : <desired username>
 *    Server -> Client : "USERNAME_TAKEN"   (loop back to ENTER_USERNAME)
 *                     | "USERNAME_INVALID:<reason>" (loop back)
 *                     | "USERNAME_ACCEPTED:<username>"
 *
 *  After registration, every line the server sends is a ready-to-display
 *  chat line (already timestamped/formatted by common.Message). Every line
 *  the client sends is one of:
 *    "/help"              -> show available commands
 *    "/list"               -> show connected users
 *    "/nick <newname>"     -> rename
 *    "/quit"                -> graceful disconnect
 *    "@username <text>"    -> private message to username
 *    "<anything else>"     -> public broadcast message
 */
public class ClientHandler implements Runnable {

    // Username may only contain letters, digits, underscore, hyphen (1-20 chars).
    private static final Pattern VALID_USERNAME = Pattern.compile("^[A-Za-z0-9_-]{1,20}$");

    private final Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private volatile String username;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            if (!registerUsername()) {
                return; // client disconnected during handshake
            }

            sendLine(Message.formatSystem("Welcome " + username + "! Type /help to see available commands."));
            ChatServer.broadcastSystem(username + " joined the chat");

            String line;
            while ((line = in.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("/")) {
                    handleCommand(line);
                    if (line.equals("/quit")) {
                        break;
                    }
                } else if (line.startsWith("@")) {
                    handlePrivateMessage(line);
                } else {
                    handlePublicMessage(line);
                }
            }
        } catch (IOException e) {
            // Normal outcome of an abrupt disconnect (closed window, lost network, etc.)
            System.out.println((username != null ? username : "unknown client") + " disconnected: " + e.getMessage());
        } finally {
            cleanup();
        }
    }

    /** Runs the registration handshake. Returns false if the client disconnects before finishing it. */
    private boolean registerUsername() throws IOException {
        while (true) {
            sendLine("ENTER_USERNAME");
            String desired = in.readLine();
            if (desired == null) {
                return false; // disconnected before choosing a name
            }
            desired = desired.trim();

            if (!VALID_USERNAME.matcher(desired).matches()) {
                sendLine("USERNAME_INVALID:Use 1-20 letters, digits, underscore or hyphen only.");
                continue;
            }
            if (ChatServer.register(desired, this)) {
                this.username = desired;
                sendLine("USERNAME_ACCEPTED:" + desired);
                ChatLogger.log(desired + " connected from " + socket.getRemoteSocketAddress());
                return true;
            } else {
                sendLine("USERNAME_TAKEN");
            }
        }
    }

    private void handlePublicMessage(String text) {
        String line = Message.formatPublic(username, text);
        ChatServer.broadcast(line, null); // sender also receives it, so GUI clients see their own message
        ChatLogger.log(line);
    }

    private void handlePrivateMessage(String raw) {
        // Format: "@targetName the rest of the message"
        String withoutAt = raw.substring(1);
        int spaceIndex = withoutAt.indexOf(' ');
        if (spaceIndex <= 0) {
            sendLine(Message.formatSystem("Usage: @username your message"));
            return;
        }
        String target = withoutAt.substring(0, spaceIndex);
        String text = withoutAt.substring(spaceIndex + 1).trim();
        if (text.isEmpty()) {
            sendLine(Message.formatSystem("Cannot send an empty private message"));
            return;
        }

        ClientHandler targetHandler = ChatServer.get(target);
        if (targetHandler == null) {
            sendLine(Message.formatSystem("User '" + target + "' not found"));
            return;
        }

        String incoming = Message.formatPrivateIncoming(username, text);
        String outgoing = Message.formatPrivateOutgoing(target, text);
        targetHandler.sendLine(incoming);
        sendLine(outgoing);
        ChatLogger.log("PRIVATE " + username + " -> " + target + ": " + text);
    }

    private void handleCommand(String line) {
        if (line.equals("/help")) {
            sendLine(Message.formatSystem("Commands: /list  /nick <newname>  /quit   |   @username <text> for a private message"));
        } else if (line.equals("/list")) {
            sendLine(Message.formatSystem("Online (" + ChatServer.listUsernames().size() + "): " + String.join(", ", ChatServer.listUsernames())));
        } else if (line.startsWith("/nick ")) {
            handleRename(line.substring(6).trim());
        } else if (line.equals("/quit")) {
            sendLine(Message.formatSystem("Goodbye, " + username + "!"));
        } else {
            sendLine(Message.formatSystem("Unknown command. Type /help for a list of commands."));
        }
    }

    private void handleRename(String newName) {
        if (!VALID_USERNAME.matcher(newName).matches()) {
            sendLine(Message.formatSystem("Invalid name. Use 1-20 letters, digits, underscore or hyphen only."));
            return;
        }
        if (!ChatServer.register(newName, this)) {
            sendLine(Message.formatSystem("Name '" + newName + "' is already taken"));
            return;
        }
        String oldName = this.username;
        ChatServer.unregister(oldName);
        this.username = newName;
        ChatServer.broadcastSystem(oldName + " is now known as " + newName);
    }

    /** Sends one line to this client. Safe to call from other threads (e.g. broadcast). */
    void sendLine(String line) {
        if (out != null) {
            out.println(line);
        }
    }

    private void cleanup() {
        if (username != null) {
            ChatServer.unregister(username);
            ChatServer.broadcastSystem(username + " left the chat");
            ChatLogger.log(username + " disconnected");
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // socket already closed / nothing more we can do
        }
    }
}
