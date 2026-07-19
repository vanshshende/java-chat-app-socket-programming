package common;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Represents a single chat message and knows how to render itself
 * as the plain-text line that travels over the socket.
 *
 * Keeping this formatting logic in one shared class means the server,
 * the console client and the GUI client all produce/consume the exact
 * same wire format instead of re-implementing string formatting three times.
 */
public class Message {

    public enum Type {
        PUBLIC,   // normal broadcast chat message
        PRIVATE,  // direct message between two users
        SYSTEM    // join / leave / error / info notices from the server
    }

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final Type type;
    private final String sender;
    private final String content;
    private final String timestamp;

    public Message(Type type, String sender, String content) {
        this.type = type;
        this.sender = sender;
        this.content = content;
        this.timestamp = LocalTime.now().format(TIME_FORMAT);
    }

    public Type getType() {
        return type;
    }

    public String getSender() {
        return sender;
    }

    public String getContent() {
        return content;
    }

    public String getTimestamp() {
        return timestamp;
    }

    /** Formats a normal public broadcast message: [12:30:01] alice: hello everyone */
    public static String formatPublic(String sender, String text) {
        return "[" + now() + "] " + sender + ": " + text;
    }

    /** Formats the copy of a private message shown to the RECEIVER. */
    public static String formatPrivateIncoming(String fromUser, String text) {
        return "[" + now() + "] (private) " + fromUser + " -> you: " + text;
    }

    /** Formats the echo of a private message shown back to the SENDER. */
    public static String formatPrivateOutgoing(String toUser, String text) {
        return "[" + now() + "] (private) you -> " + toUser + ": " + text;
    }

    /** Formats a system notice, e.g. join / leave / errors. */
    public static String formatSystem(String text) {
        return "[" + now() + "] *** " + text + " ***";
    }

    private static String now() {
        return LocalTime.now().format(TIME_FORMAT);
    }

    @Override
    public String toString() {
        switch (type) {
            case PRIVATE:
                return formatPrivateIncoming(sender, content);
            case SYSTEM:
                return formatSystem(content);
            case PUBLIC:
            default:
                return formatPublic(sender, content);
        }
    }
}
