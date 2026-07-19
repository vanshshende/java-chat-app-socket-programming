# Interview Preparation

## "Explain your project"

I built a real-time, multi-client chat application in Java using raw TCP socket programming and multithreading — no external frameworks. A central server listens on a `ServerSocket` and accepts connections from any number of clients; each client is handled on its own thread so nobody blocks anyone else. Users register a unique username, then can send public broadcast messages, send private direct messages with an `@username` syntax, rename themselves live, and see real-time join/leave notifications. The server keeps a thread-safe registry of connected users in a `ConcurrentHashMap`, routes messages accordingly, and writes every event to a timestamped log file on disk. I built both a console client and an optional Swing GUI client, and they interoperate over the same protocol — a console user and a GUI user can chat in the same room. The project demonstrates socket programming, concurrency, clean protocol design, and defensive exception handling.

## Q&A

**1. What is socket programming?**
Socket programming is how two applications on a network — potentially on different machines — talk to each other over TCP or UDP. A socket is an endpoint: one side opens a `ServerSocket` to listen for incoming connections, the other side opens a `Socket` to connect to it, and once connected both sides can read and write a continuous stream of bytes.

**2. What is the difference between `Socket` and `ServerSocket`?**
`ServerSocket` only exists on the server; its job is to listen on a port and hand off newly accepted connections. `Socket` represents an actual established connection — the server gets one back from `serverSocket.accept()` for each client, and the client creates one directly with `new Socket(host, port)`. All the real reading/writing happens through `Socket`, not `ServerSocket`.

**3. Why did you use multithreading?**
Without it, the server could only talk to one client at a time — `accept()` and every subsequent `readLine()` call block. By handing each accepted socket to its own thread (via a cached `ExecutorService` in my project), the server can accept new connections and service existing clients concurrently. One slow or silent client never blocks anyone else.

**4. How does message broadcasting work?**
The server keeps a shared `ConcurrentHashMap<String, ClientHandler>` of every connected user. When one client sends a public message, that client's handler thread formats it and loops over every entry in the map, writing the formatted line out to each one's socket — including the sender, so every client (console or GUI) sees a consistent transcript.

**5. How did you handle a client disconnecting?**
Both gracefully (`/quit`) and abruptly (closed window, network drop) are covered by the same code path: the read loop exits — either because it hit the `/quit` command or because `readLine()` threw an `IOException` / returned `null` on a closed stream — and a `finally` block removes the user from the registry, broadcasts a "left the chat" notice, logs the disconnect, and closes the socket. Wrapping the cleanup in `finally` means it always runs, no matter which path caused the loop to end.

**6. What Java concepts did you use?**
`Socket`/`ServerSocket`, `BufferedReader`/`PrintWriter` for line-based I/O, `Thread`/`Runnable` via an `ExecutorService`, `ConcurrentHashMap` for safe shared state, exception handling with `try/catch/finally`, object-oriented design (separate `Message`, `ChatLogger`, `ClientHandler`, `ChatServer` classes each with one responsibility), file I/O for chat logging, and Swing for the optional GUI.

**7. What is synchronization, and why might you need it here?**
Synchronization controls access to shared mutable state so multiple threads don't corrupt it with interleaved reads/writes. Rather than manually synchronizing a `HashMap`, I used `ConcurrentHashMap`, whose operations like `putIfAbsent` are atomic — that's exactly what "reserve this username or fail if it's taken" needs, without me having to hand-roll a lock around a plain map. My file logger does use an explicit lock (`synchronized`), since multiple client threads can try to write a log line at the same moment and I need those writes to interleave safely, not corrupt each other.

**8. Walk me through what happens when a client sends a private message.**
The client sends a line starting with `@`, e.g. `@bob hello`. The handler thread parses out the target username and the message text, looks up `bob` in the shared registry, and if found, sends bob the formatted incoming line and sends the original sender a formatted outgoing confirmation. If `bob` isn't currently connected, the sender gets a "user not found" system message instead — no exception, no crash.

**9. What challenges did you face?**
Getting the client's shutdown sequence right was the trickiest part: if the client sends `/quit` and immediately closes its socket, it can race ahead of the server's final responses still in flight (like the reply to a `/list` sent moments earlier) and drop them before the reader thread prints them. I fixed it by having the client's main thread join the background reader thread with a timeout before closing the socket, giving any in-flight lines time to arrive and print. Beyond that: preventing duplicate usernames from silently colliding, making sure one client's disconnect can't leave stale entries in the shared map, and keeping the GUI's networking off the Swing Event Dispatch Thread so the UI never freezes.

**10. How can this project be improved further?**
Add TLS encryption instead of plain TCP, support multiple chat rooms, add real authentication with a persistent user store, add file sharing, track online/offline/away presence, move chat history from flat log files into a database, and package it as a runnable JAR for easier distribution.
