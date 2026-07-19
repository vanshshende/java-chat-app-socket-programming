# Testing Strategy

## Manual Test Matrix

| # | Test Case | Steps | Expected Result |
|---|---|---|---|
| 1 | Single client connects | Start server, start one client, register a username | `USERNAME_ACCEPTED`, welcome + join notice shown |
| 2 | Multiple clients connect | Start server, connect 3+ clients with different names | All clients see each join notice in real time |
| 3 | Duplicate username | Connect client A as `alice`, connect client B and also type `alice` | Client B gets `USERNAME_TAKEN` and is re-prompted; connecting with a different name succeeds |
| 4 | Empty message | Press Enter with no text typed | Server ignores the blank line; nothing is broadcast |
| 5 | Public broadcast | Client A sends a plain-text message | All connected clients (including A) receive the formatted, timestamped line |
| 6 | Private message | Client A sends `@bob hello` while bob is online | Only bob receives the incoming private line; A receives an outgoing confirmation echo |
| 7 | Private message, unknown user | Client A sends `@ghost hi` | A receives `User 'ghost' not found`; no exception, server stays up |
| 8 | Rename | Client sends `/nick newname` | Broadcast "X is now known as newname"; old name is released and can be reused |
| 9 | Rename to taken name | Client B tries `/nick alice` while alice is online | B is told the name is taken; B's name is unchanged |
| 10 | `/list` | Any client sends `/list` | Sender receives the current online user list |
| 11 | `/help` | Any client sends `/help` | Sender receives the command summary |
| 12 | Graceful disconnect | Client sends `/quit` | Client receives a goodbye line, then the connection closes; other clients see a "left the chat" notice |
| 13 | Sudden client disconnect | Force-close a client's terminal/process without `/quit` | Server detects the broken stream, cleans up the entry, and broadcasts a "left the chat" notice; no crash |
| 14 | Server shutdown | Press Ctrl+C on the server | Shutdown hook logs `SERVER SHUTTING DOWN`; server exits without hanging |
| 15 | Long messages | Send a very long line (500+ characters) | Message is delivered and displayed in full, no truncation or exception |
| 16 | Rapid messaging | Send many messages back-to-back quickly from one client | All messages arrive in order at every recipient; no dropped or interleaved lines |
| 17 | Invalid username characters | Try a username with spaces or symbols, e.g. `bad name!` | Server responds `USERNAME_INVALID:...` and re-prompts |
| 18 | Port already in use | Start a second server instance on the same port | Server logs an error (`Address already in use`) and exits cleanly instead of hanging |

## How to Exercise These Manually

1. Start the server: `java -cp bin server.ChatServer`
2. Open 2-3 more terminals and start console clients: `java -cp bin client.ChatClient`
3. Walk through the table above, one row at a time, confirming the expected result in each terminal.
4. Check `logs/chat_log_<date>.txt` afterward to confirm every join, message, rename, and disconnect was recorded.

## Ideas for Automated JUnit Coverage

The networking code itself needs live sockets to test meaningfully, but the pieces around it are easy to unit test in isolation:

- **`Message` formatting** — given a fixed sender/content, assert `formatPublic`, `formatPrivateIncoming`, `formatPrivateOutgoing`, and `formatSystem` produce the expected shape (ignoring the timestamp portion, or injecting a fixed clock).
- **Username validation regex** — table-driven test asserting which strings match `^[A-Za-z0-9_-]{1,20}$` and which don't (empty string, too long, spaces, symbols).
- **`ChatServer` registry helpers** — `register`/`unregister`/`isTaken`/`listUsernames` can be tested against a `ClientHandler` test double without opening a real socket, to confirm `putIfAbsent` semantics reject a second registration under the same name.

A full integration test (real `ServerSocket`, real client `Socket`s on `localhost`, asserting on the lines received) is also a nice addition if you want end-to-end coverage — bind to port `0` to let the OS pick a free port and avoid clashes in CI.
