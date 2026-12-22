# Changelog

All notable changes to this project are documented here.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.0.0] — 2026-12-22

### Added
- Server GUI (`ServerForm`) and client GUI (`ClientForm`) in Dari (RTL)
- Multi-threaded TCP server on port 12345 (`ServerCore`, `ClientHandler`)
- Three message routes: `ALL`, private, `SERVER`
- Three file routes: `ALL`, private, `SERVER` (max 100 MB)
- Filename sanitisation (`Protocol.safeName`) — protects against path traversal
- Protocol-safe skipping of oversized uploads (`FileRouter.skipFully`)
- Real-time online user list broadcast (`USERS` command)
- Gharjistan University logo in the header and window icon
- Bigger multi-line message input (Enter = send, Shift+Enter = newline)
- Standalone Windows installers built with `jpackage` + `jlink`
- Bilingual thesis (Dari + Pashto + English abstracts)
- 15 test cases — all passing

### Known limitations
- No message history (in-memory only)
- No password authentication (username only)
- No TLS encryption (LAN-trusted assumption)

## [Unreleased]
- File transfer progress bar
- Persistent server log file
- Optional SQLite message history
- Password-based authentication
- TLS encryption
