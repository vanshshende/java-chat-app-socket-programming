# GitHub Strategy

## Repository

- **Name:** `java-chat-app-socket-programming`
- **Description:** *Real-time multi-client chat app in Java using TCP sockets and multithreading — console + optional Swing GUI, private messaging, live rename, and persistent chat logs.*
- **Suggested topics/tags:** `java` `socket-programming` `multithreading` `tcp` `chat-application` `client-server` `networking` `swing` `concurrent-programming` `portfolio-project`

## What to commit

- Everything under `src/`, `README.md`, `.gitignore`, `docs/`
- A handful of representative files in `logs/` and `screenshots/` as proof of work (not every run's log — just enough to demonstrate the feature works)

## What NOT to upload

- `bin/` or any compiled `.class` files — regenerate with `javac`, don't commit build output
- IDE-generated project files (`.idea/`, `*.iml`, `.classpath`, `.settings/`) — covered by `.gitignore`
- OS junk files (`.DS_Store`, `Thumbs.db`)
- If a database or login system is added later: **never** commit real credentials, API keys, or a populated user database — use environment variables or a `.env` file excluded via `.gitignore`

## Day-wise Proof-of-Work Plan

A commit history that tells the story of how the project was built is worth more to an evaluator than one giant "final commit". Suggested cadence:

| Day | Focus | Files to commit | Suggested commit message |
|---|---|---|---|
| 1 | Project setup and basic server | `src/server/ChatServer.java`, `.gitignore`, initial `README.md` | `Initial commit: project scaffold and basic ServerSocket setup` |
| 2 | Client connection | `src/client/ChatClient.java` (connect-only, no chat loop yet) | `Add console client with basic socket connection` |
| 3 | Message exchange | Working send/receive loop on both sides | `Implement line-based read/write between client and server` |
| 4 | Multithreading and multiple clients | `src/server/ClientHandler.java`, thread pool in `ChatServer` | `Add ClientHandler thread-per-connection model for concurrent clients` |
| 5 | Usernames and broadcasting | Username handshake, `ConcurrentHashMap` registry, broadcast | `Add username registration and public message broadcasting` |
| 6 | Private messaging and logs | `@username` routing, `src/common/ChatLogger.java` | `Add private messaging, rename, and persistent chat logging` |
| 7 | Testing and documentation | `docs/TESTING.md`, `docs/INTERVIEW_PREP.md`, final `README.md`, `screenshots/` | `Add tests, documentation, and screenshots; polish README` |

Each day's commit should be something that actually compiles and runs on its own — evaluators (and your future self) can `git checkout` any commit and see working, incremental progress rather than one commit that dumps the whole project at once.

## Commit Message Style

Keep them short, imperative-mood, and specific:
- Good: `Add private messaging with @username routing`
- Good: `Fix client socket race condition on /quit`
- Avoid: `update`
- Avoid: `final version final final`
