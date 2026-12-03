## Kontho PDF Reader 0.9.10

- **Security:** the file-sharing helper no longer covers the whole device, only shared storage. Kontho now refuses to open "files" other apps point at inside its own private data. Everything stays on your phone; nothing new is sent anywhere.
- **Lighter and faster:** unused code and imports were removed, and the library scan does less work per file.
- **Cleaner code:** all code comments were removed (the licence header stays).
