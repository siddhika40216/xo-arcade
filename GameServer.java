import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class GameServer {
    private static final int[][] WINS = {
        {0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}
    };
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final int port;
    private ServerSocket ss;
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();

    static class Room {
        String code;
        Handler[] p = new Handler[2];          // p[0] = X, p[1] = O
        char[] board = new char[9];
        int turn = 0, starter = 0;
        int[] score = new int[3];              // xWins, oWins, draws
        boolean over;
        boolean[] rematch = new boolean[2];
        Room(String code) { this.code = code; Arrays.fill(board, ' '); }
    }

    public GameServer(int port) { this.port = port; }

    public void start() throws IOException {
        ss = new ServerSocket(port);
        Thread t = new Thread(() -> {
            while (!ss.isClosed()) {
                try {
                    new Thread(new Handler(ss.accept())).start();   // thread per client
                } catch (IOException e) { break; }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    public void stop() { try { if (ss != null) ss.close(); } catch (IOException ignored) {} }

    private String newCode() {
        Random r = new Random();
        String c;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 4; i++) sb.append(CODE_CHARS.charAt(r.nextInt(CODE_CHARS.length())));
            c = sb.toString();
        } while (rooms.containsKey(c));
        return c;
    }

    private static String scoreStr(Room r) { return r.score[0] + "," + r.score[1] + "," + r.score[2]; }

    private static void startGame(Room r) {
        r.over = false;
        Arrays.fill(r.board, ' ');
        Arrays.fill(r.rematch, false);
        r.turn = r.starter;
        for (int i = 0; i < 2; i++) {
            Message g = new Message(Message.Type.GAME_START);
            g.symbol = (i == 0) ? 'X' : 'O';
            g.name = r.p[1 - i].name;
            g.turn = r.turn;
            g.board = new String(r.board);
            g.score = scoreStr(r);
            r.p[i].send(g);
        }
    }

    class Handler implements Runnable {
        Socket s;
        ObjectOutputStream out;
        ObjectInputStream in;
        String name = "?";
        Room room;
        int idx;

        Handler(Socket s) { this.s = s; }

        synchronized void send(Message m) {
            try { out.writeObject(m); out.flush(); out.reset(); }
            catch (IOException ignored) {}
        }

        void err(String t) { Message m = new Message(Message.Type.ERROR); m.text = t; send(m); }

        public void run() {
            try {
                 s.setSoTimeout(10000);
                out = new ObjectOutputStream(s.getOutputStream());
                out.flush();
                in = new ObjectInputStream(s.getInputStream());
                in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
        "Message;Message$Type;java.lang.Enum;java.lang.String;!*"));
                while (true) handle((Message) in.readObject());
            } catch (Exception e) {
                // client disconnect
            } finally {
                leave();
            }
        }

        void handle(Message m) {
            switch (m.type) {
                case CREATE: {
                    name = m.name;
                    room = new Room(newCode());
                    room.p[0] = this; idx = 0;
                    rooms.put(room.code, room);
                    Message r = new Message(Message.Type.ROOM_CREATED);
                    r.text = room.code;
                    send(r);
                    break;
                }
                case JOIN: {
                    Room r = rooms.get(m.text == null ? "" : m.text.trim().toUpperCase());
                    if (r == null) { err("Room not found. Check the code."); return; }
                    synchronized (r) {
                        if (r.p[1] != null) { err("Room is full."); return; }
                        if (r.p[0].name.equalsIgnoreCase(m.name)) { err("Username already used in this room."); return; }
                        name = m.name; room = r; idx = 1; r.p[1] = this;
                        startGame(r);
                    }
                    break;
                }
                case MOVE:  move(m.cell); break;
                case REMATCH: rematch(); break;
                case CHAT:
                    if (room != null && room.p[1 - idx] != null) room.p[1 - idx].send(m);
                    break;
                case PING: send(new Message(Message.Type.PONG)); break;
                default:
            }
        }

        void move(int cell) {
            Room r = room;
            if (r == null) return;
            synchronized (r) {                       // thread safety
                if (r.p[1] == null || r.over || r.turn != idx || cell < 0 || cell > 8 || r.board[cell] != ' ') {
                    err("Invalid move."); return;
                }
                char sym = (idx == 0) ? 'X' : 'O';
                r.board[cell] = sym;

                int[] line = null;
                for (int[] w : WINS)
                    if (r.board[w[0]] != ' ' && r.board[w[0]] == r.board[w[1]] && r.board[w[1]] == r.board[w[2]])
                        line = w;

                String result = "";
                if (line != null)                         { result = "" + sym; r.score[idx]++; r.over = true; }
                else if (new String(r.board).indexOf(' ') < 0) { result = "DRAW"; r.score[2]++; r.over = true; }
                else r.turn = 1 - r.turn;

                Message u = new Message(Message.Type.UPDATE);
                u.board = new String(r.board); u.turn = r.turn;
                u.result = result; u.line = line; u.score = scoreStr(r);
                r.p[0].send(u); r.p[1].send(u);
            }
        }

        void rematch() {
            Room r = room;
            if (r == null) return;
            synchronized (r) {
                if (!r.over || r.p[1] == null) return;
                r.rematch[idx] = true;
                if (r.rematch[0] && r.rematch[1]) { r.starter = 1 - r.starter; startGame(r); }
                else r.p[1 - idx].send(new Message(Message.Type.REMATCH_REQUEST));
            }
        }

       void leave() {
    try { s.close(); } catch (IOException ignored) {}
    Room r = room;
    if (r == null) return;
    synchronized (r) {
        Handler other = r.p[1 - idx];
        if (idx == 0) {
            rooms.remove(r.code);            // host gaya -> room khatam
        } else {                             // joiner gaya -> room waiting mein
            r.p[1] = null;
            Arrays.fill(r.board, ' ');
            Arrays.fill(r.rematch, false);
            r.score = new int[3];
            r.turn = 0; r.starter = 0; r.over = true;
        }
        if (other != null) other.send(new Message(Message.Type.OPPONENT_LEFT));
    }
}
    }
}