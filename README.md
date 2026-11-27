# XO Arcade - LAN Multiplayer Tic-Tac-Toe

A two-player Tic-Tac-Toe desktop game that works over a local network (LAN).
One player hosts a game and gets a room code. The other player joins using the host's IP address and that code.

Built with **Java Swing** and **TCP sockets** as an individual Java project (Roll No. 249).

## Features

- Create and join a game with a 4-letter room code
- Real-time moves between two computers
- Turn management and winner detection (done on the server)
- Score tracking (X wins, O wins, draws)
- Rematch (the starting player alternates)
- Disconnect handling, with a heartbeat to detect lost connections
- In-game chat
- Match history saved to a file and shown in the app
- Input validation for username, port, IP and room code
- Custom logo, window icon and Windows installer

## How it works

- The **host's app runs the server** (`GameServer`) on a port (default 5000).
- Every player, including the host, connects as a **client** over TCP.
- The server creates one `Handler` thread per client.
- Clients and server talk using serialized `Message` objects.
- The client only sends a move request. The **server checks** the turn, the cell and the winner, so the game cannot be cheated.

## Java concepts used

OOP (inheritance, interfaces, enums), exception handling, collections (`ConcurrentHashMap`), multithreading (`synchronized`, `Runnable`, daemon threads, Swing `Timer`), file handling, serialization, socket programming, Swing/AWT and event handling.

## Project structure

| File | Purpose |
|---|---|
| `App.java` | GUI, screens, event handling and client networking |
| `GameServer.java` | Server, rooms, game rules and disconnect handling |
| `Message.java` | Serializable message sent between client and server |
| `LogoMaking.java` | Draws the logo and saves it as `logo.png` |
| `res/logo.png` | Application logo |
| `logo.ico` | Application icon for the Windows installer |

## Run from source

Requires JDK 17 or newer.
javac -d out App.java GameServer.java Message.java
copy res\logo.png out\logo.png
java -cp out App


## How to play on one computer

1. Start the app and click **Host Game**. Note the room code.
2. Start a second instance of the app.
3. Use a different username, enter `127.0.0.1` and the room code, then click **Join Game**.

## How to play on two computers

1. Both computers must be on the same network (WiFi or LAN). Internet is not needed.
2. Host clicks **Host Game**. The room code and IP address are shown on screen.
3. The other player enters that IP, the port and the room code, then clicks **Join Game**.
4. Allow the app through Windows Firewall if asked.

## Build the Windows installer
javac -d out App.java GameServer.java Message.java
Copy-Item res\logo.png out\logo.png -Force
jar cfe xoarcade.jar App -C out .
mkdir installer-input
Copy-Item xoarcade.jar installer-input\xoarcade.jar -Force
jpackage --type exe --name XOArcade --app-version 1.0 --vendor "Siddhika" --input installer-input --main-jar xoarcade.jar --main-class App --icon logo.ico --win-menu --win-shortcut --win-dir-chooser --dest output


The installer includes its own Java runtime, so Java is not needed on the user's PC.

## Author

Siddhika | Roll No. 249