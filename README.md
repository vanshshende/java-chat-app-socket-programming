# Java Chat App with Socket Programming

A real-time, multi-client console (and optional GUI) chat application built with raw Java **TCP sockets** and **multithreading** — no external libraries, no frameworks. One server, many concurrent clients, public broadcast, private messaging, live rename, and persistent chat logs.

> Built as an industry-oriented Java portfolio project to demonstrate networking, concurrency, and clean protocol design for placement interviews.
---

## Overview

This project implements a client-server chat system where a central Java server accepts multiple simultaneous client connections over TCP sockets. Every client runs on its own server-side thread, so one slow or silent user can never block anyone else. Users pick a unique username, exchange public broadcast messages, send private direct messages, rename themselves on the fly, and see live join/leave notifications — all over a small, human-readable line protocol that's easy to debug in a plain terminal.

Both a **console client** and an **optional Swing GUI client** are included, and they interoperate seamlessly — a console user and a GUI user can be in the same chat room at the same time, because both speak the exact same protocol.

## Problem Statement

Most beginner "chat app" tutorials either hardcode two clients or fall apart the moment three or more users connect. This project solves that properly:

- Handles an arbitrary number of concurrent clients without blocking.
- Cleanly separates public broadcast, private messaging, and system notifications.
- Rejects duplicate usernames instead of silently colliding.
- Cleans up state correctly on both graceful (`/quit`) and abrupt (closed window, lost network) disconnects — no ghost users left in the client list.
- Persists a full chat history to disk for later review.

## Industry Relevance

The same core ideas — a socket-accepting server, one worker per connection, a shared thread-safe registry, and a simple message-routing layer — show up everywhere in real systems:

| Domain | Where this pattern appears |
|---|---|
| Messaging platforms | Slack/Discord-style message fan-out to connected clients |
| Live customer support | Routing a message to one specific agent (private messaging) |
| Multiplayer games | Broadcasting state changes to every connected player |
| Collaboration tools | Presence (`/list`), join/leave notifications |
| Real-time notifications | Push-style delivery over a long-lived connection |
| Distributed systems | Concurrent connection handling, shared-state synchronization |

Java remains a strong choice for this kind of backend work even in an AI-driven era: it's the backbone of a huge share of enterprise backend systems, it integrates cleanly with AI/ML APIs and cloud services, and reliable networking + concurrency fundamentals (exactly what this project demonstrates) are still what sits underneath every AI-powered product's API layer.

## Features

**Mandatory**
- Start a chat server that accepts unlimited concurrent clients
- Unique username registration with re-prompt on collision
- Public broadcast messaging
- Real-time message delivery
- Join / leave notifications
- Graceful disconnect (`/quit`) and abrupt-disconnect cleanup
- Centralized exception handling (a broken client never crashes the server)

**Recommended**
- Private (direct) messaging with `@username message`
- Live rename with `/nick newname`
- Online user list with `/list`
- Persistent, timestamped chat history log file per day
- Command help via `/help`

**Optional**
- Java Swing GUI client (interoperates with the console client on the same server)

## Architecture

```
   Client 1        Client 2        Client 3
  (console)         (GUI)        (console)
      |               |               |
      |   TCP Socket  |   TCP Socket  |   TCP Socket
      +-------+-------+-------+-------+
                      |
              ServerSocket.accept()
                      |
                Java Chat Server
                      |
        +-------------+-------------+
        |             |             |
  ClientHandler  ClientHandler  ClientHandler   <- one thread per client
        |             |             |
        +------ shared ConcurrentHashMap -------+
             (username -> ClientHandler)
                      |
              Message Broadcasting /
              Private Routing / Logging
                      |
              Real-Time Chat Output
```

**Thread model:** the main thread only ever does one thing — block on `ServerSocket.accept()` and hand each new socket to a cached thread pool. Every connected client then owns exactly one worker thread (`ClientHandler`) for its entire session, reading lines from that client and writing to whichever clients a message needs to reach. The only shared mutable state is a `ConcurrentHashMap<String, ClientHandler>`, so there's no need to hand-roll locks around it — `putIfAbsent` gives atomic "reserve this username or fail" semantics for registration and rename.

**Wire protocol:** every line is UTF-8 text terminated with `\n`. Registration is a tiny handshake (`ENTER_USERNAME` → client sends a name → `USERNAME_ACCEPTED:<name>` or a retry signal); after that, every server-to-client line is already a fully formatted, timestamped line ready to print as-is, and every client-to-server line is either a `/command`, an `@username message`, or a plain public message.

## Java Concepts Used

| Concept | Role in this project |
|---|---|
| `Socket` / `ServerSocket` | Core TCP endpoints for client and server |
| `BufferedReader` / `PrintWriter` | Line-based text I/O over the socket streams |
| `Thread` / `Runnable` | One worker thread per connected client (`ClientHandler`) |
| `ExecutorService` (cached thread pool) | Manages client worker threads without hand-rolled thread creation |
| `ConcurrentHashMap` | Thread-safe shared registry of connected users |
| Exception handling (`try/catch/finally`) | Guarantees cleanup runs even on abrupt disconnects |
| OOP design | `Message`, `ChatLogger`, `ClientHandler` each own a single responsibility |
| Java Swing | Optional GUI client (`JFrame`, `JTextArea`, event listeners, EDT-safe updates) |
| `java.nio.file` / file I/O | Persistent chat history logging |

## Folder Structure

```
Java-Chat-App-Socket-Programming/
│
├── src/
│   ├── server/
│   │   ├── ChatServer.java      # accepts connections, owns the client registry
│   │   └── ClientHandler.java   # one thread per connected client
│   ├── client/
│   │   └── ChatClient.java      # console client (reader thread + stdin loop)
│   ├── gui/
│   │   └── ChatClientGUI.java   # optional Swing GUI client
│   └── common/
│       ├── Message.java         # shared message formatting
│       └── ChatLogger.java      # thread-safe file logger
│
├── logs/                        # chat_log_YYYY-MM-DD.txt written here at runtime
├── screenshots/                 # proof-of-work screenshots go here
├── docs/                        # interview prep, testing notes, GitHub strategy
├── bin/                         # compiled .class files (git-ignored)
├── README.md
└── .gitignore
```

## Setup & Requirements

- **JDK 17 or newer** (developed and tested on JDK 21) — no external dependencies.
- Any terminal, or IntelliJ IDEA / Eclipse if you prefer an IDE.
- Swing (bundled with the JDK) if you want to run the optional GUI client.

Check your version:
```bash
java -version
javac -version
```

## How to Run

### A. Command line

```bash
# 1. Compile everything into bin/
javac -d bin $(find src -name "*.java")

# 2. Start the server (default port 5000)
java -cp bin server.ChatServer
# or on a custom port:
java -cp bin server.ChatServer 6000

# 3. In separate terminals, start as many clients as you like
java -cp bin client.ChatClient
java -cp bin client.ChatClient alice           # skip the username prompt
java -cp bin client.ChatClient bob 127.0.0.1 6000   # username, host, port

# 4. Or launch the GUI client instead of/alongside console clients
java -cp bin gui.ChatClientGUI
```

**Default host:** `0.0.0.0` (server) / `127.0.0.1` (client default target)
**Default port:** `5000`

**Port already in use?** Either stop whatever is bound to that port, or start the server on a different one: `java -cp bin server.ChatServer 6000` (and point clients at that same port).

### B. IntelliJ IDEA

1. `File → Open` the project folder.
2. Mark `src` as **Sources Root** (right-click → *Mark Directory as*).
3. Right-click `server/ChatServer.java` → **Run**.
4. Right-click `client/ChatClient.java` → **Run** — repeat this a few times (or use *Run → Edit Configurations → Allow multiple instances*) to simulate multiple clients.

### C. Eclipse

1. `File → New → Java Project`, then import the `src` folder as the source directory.
2. Right-click `ChatServer.java` → **Run As → Java Application**.
3. Right-click `ChatClient.java` → **Run As → Java Application**, repeated for each simulated client (enable *Launch in same JRE* / multiple launches under Run Configurations).

### In-chat commands

| Command | Effect |
|---|---|
| `<any text>` | Send a public broadcast message |
| `@username message` | Send a private message to `username` |
| `/list` | Show everyone currently online |
| `/nick newname` | Change your username |
| `/help` | Show the command list |
| `/quit` | Disconnect gracefully |

## Sample Output

```
Connected to chat server at 127.0.0.1:5000
Enter your username: alice
Username accepted: alice
Type your message and press Enter. Type /help for commands.
[14:32:01] *** Welcome alice! Type /help to see available commands. ***
[14:32:01] *** alice joined the chat ***
[14:32:15] *** bob joined the chat ***
[14:32:20] alice: hey bob, welcome!
[14:32:24] bob: thanks! good to be here
[14:32:40] (private) you -> bob: can you review my PR?
[14:33:10] *** Online (2): alice, bob ***
[14:35:02] *** bob left the chat ***
```

## Testing

See [`docs/TESTING.md`](docs/TESTING.md) for the full manual test matrix (multi-client connections, duplicate usernames, empty messages, abrupt disconnects, server shutdown, invalid private-message targets, rapid messaging) with expected results, plus ideas for automated JUnit coverage of `Message` formatting and username validation.

## Screenshots Checklist

Capture and drop these into `screenshots/` before publishing:

- [ ] Project folder structure (IDE or `tree` output)
- [ ] Server running, listening on its port
- [ ] Client 1 connected
- [ ] Client 2 connected
- [ ] Three-client chat in progress
- [ ] A broadcast message being received by all clients
- [ ] A private message exchange
- [ ] Join and leave notifications
- [ ] `logs/chat_log_*.txt` contents
- [ ] GUI client window (if demoed)
- [ ] GitHub repository homepage
- [ ] This README rendered on GitHub

## Limitations

This is a learning/portfolio-grade prototype, not a production chat platform:

- No transport encryption (plain TCP, not TLS) — fine on localhost, not for the open internet.
- No authentication/authorization beyond a unique display name.
- No persistence of user accounts — usernames are only reserved for the current session.
- Single server process, no horizontal scaling or clustering.
- No chat rooms — everyone connected shares one global room.

## Future Improvements

- Multiple chat rooms / channels
- TLS (`SSLSocket`) for encrypted transport
- Login/registration with a real user store
- File sharing between clients
- Online/offline/away presence status
- Database-backed persistent chat history (instead of flat log files)
- Package as a runnable JAR with a `Main-Class` manifest

## Learning Outcomes

Building this project reinforced:
- How TCP client-server communication actually works at the socket level
- Why multithreading is necessary the moment you have more than one client
- Safe patterns for sharing mutable state across threads (`ConcurrentHashMap`, atomic `putIfAbsent`)
- Designing a small, debuggable text protocol from scratch
- Structuring a multi-class Java project with clear separation of concerns
- Writing code that fails gracefully — disconnects, invalid input, and duplicate names never crash the server

## Author

**Vansh** — Final-year Industrial IoT Engineering student, Priyadarshini College of Engineering, Nagpur.
Built as part of an ongoing series of industry-oriented portfolio projects for placement preparation.
