package gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * ChatClientGUI
 * -------------
 * Optional Swing front end for the same server used by the console client
 * (they speak the identical line protocol, so a console user and a GUI
 * user can chat with each other in the same room).
 *
 * Layout:
 *   - JTextArea (scrollable, read-only)  : chat transcript
 *   - JLabel                              : connection status
 *   - JTextField + Send JButton           : message input (Enter key also sends)
 *
 * Networking runs on a background thread so the UI never freezes while
 * waiting on the socket; all UI updates from that thread are marshalled
 * back onto the Swing Event Dispatch Thread with SwingUtilities.invokeLater.
 */
public class ChatClientGUI extends JFrame {

    private final JTextArea chatArea = new JTextArea();
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final JLabel statusLabel = new JLabel("Not connected");

    private Socket socket;
    private BufferedReader in;
    private PrintWriter out;
    private String username;

    public ChatClientGUI() {
        super("Java Chat Client");
        buildUi();
    }

    private void buildUi() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(640, 480);
        setLocationRelativeTo(null);

        chatArea.setEditable(false);
        chatArea.setLineWrap(true);
        chatArea.setWrapStyleWord(true);
        chatArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        JScrollPane scrollPane = new JScrollPane(chatArea);

        JPanel inputPanel = new JPanel(new BorderLayout(6, 0));
        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);
        inputPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        statusLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));

        setLayout(new BorderLayout());
        add(statusLabel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(inputPanel, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> sendCurrentInput());
        inputField.addActionListener(e -> sendCurrentInput());
        inputField.setEnabled(false);
        sendButton.setEnabled(false);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnect();
                dispose();
                System.exit(0);
            }
        });
    }

    private void sendCurrentInput() {
        String text = inputField.getText().trim();
        if (!text.isEmpty() && out != null) {
            out.println(text);
            inputField.setText("");
        }
    }

    private void appendLine(String line) {
        SwingUtilities.invokeLater(() -> {
            chatArea.append(line + "\n");
            chatArea.setCaretPosition(chatArea.getDocument().getLength());
        });
    }

    /** Prompts for host/port/username, connects, and runs the registration handshake. */
    private void connect() {
        JTextField hostField = new JTextField("127.0.0.1");
        JTextField portField = new JTextField("5000");
        JTextField userField = new JTextField();
        JPanel panel = new JPanel(new GridLayout(3, 2, 6, 6));
        panel.add(new JLabel("Server host:"));
        panel.add(hostField);
        panel.add(new JLabel("Server port:"));
        panel.add(portField);
        panel.add(new JLabel("Username:"));
        panel.add(userField);

        int result = JOptionPane.showConfirmDialog(this, panel, "Connect to Chat Server",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            System.exit(0);
        }

        String host = hostField.getText().trim();
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
        } catch (NumberFormatException e) {
            port = 5000;
        }
        String desiredName = userField.getText().trim();

        try {
            socket = new Socket(host, port);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Cannot connect to " + host + ":" + port + "\n" + e.getMessage(),
                    "Connection failed", JOptionPane.ERROR_MESSAGE);
            System.exit(0);
        }

        if (!runHandshake(desiredName)) {
            JOptionPane.showMessageDialog(this, "Registration failed. Closing.", "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(0);
        }

        statusLabel.setText("Connected as " + username + "  (" + host + ":" + port + ")");
        inputField.setEnabled(true);
        sendButton.setEnabled(true);
        inputField.requestFocusInWindow();

        startReaderThread();
    }

    /** Same ENTER_USERNAME / USERNAME_TAKEN / USERNAME_ACCEPTED handshake as the console client. */
    private boolean runHandshake(String presetName) {
        try {
            String serverLine;
            String candidate = presetName;
            while ((serverLine = in.readLine()) != null) {
                if (serverLine.equals("ENTER_USERNAME")) {
                    if (candidate == null || candidate.isBlank()) {
                        candidate = JOptionPane.showInputDialog(this, "Choose a username:");
                        if (candidate == null) {
                            return false;
                        }
                    }
                    out.println(candidate.trim());
                    candidate = null; // don't reuse a rejected name automatically
                } else if (serverLine.equals("USERNAME_TAKEN")) {
                    JOptionPane.showMessageDialog(this, "That username is taken, choose another.");
                } else if (serverLine.startsWith("USERNAME_INVALID:")) {
                    JOptionPane.showMessageDialog(this, serverLine.substring("USERNAME_INVALID:".length()));
                } else if (serverLine.startsWith("USERNAME_ACCEPTED:")) {
                    username = serverLine.substring("USERNAME_ACCEPTED:".length());
                    return true;
                }
            }
        } catch (IOException e) {
            return false;
        }
        return false;
    }

    private void startReaderThread() {
        Thread reader = new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) {
                    appendLine(line);
                }
                appendLine("[Connection closed by server]");
            } catch (IOException e) {
                appendLine("[Connection lost: " + e.getMessage() + "]");
            }
        });
        reader.setDaemon(true);
        reader.start();
    }

    private void disconnect() {
        try {
            if (out != null) {
                out.println("/quit");
            }
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
            // window is closing anyway
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ChatClientGUI gui = new ChatClientGUI();
            gui.setVisible(true);
            gui.connect();
        });
    }
}
