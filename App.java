import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;

public class App extends JFrame {
    static final String APP_NAME = "XO Arcade";         
    static final int PORT = 5000;
  static final Color BG = new Color(0x1a, 0x1a, 0x1a), C1 = new Color(0xff, 0x9f, 0x1c),
                   C2 = new Color(0xf7, 0x25, 0x85), TXT = new Color(0xf0, 0xf0, 0xf0);


    CardLayout cards = new CardLayout();
    JPanel root = new JPanel(cards);
    JTextField nameF = new JTextField(System.getProperty("user.name"));
    JTextField ipF = new JTextField("127.0.0.1");
    JTextField codeF = new JTextField();
    JLabel menuStatus = label(" ");
    Board board = new Board();
    JLabel infoL = label(" "), status = label(" "), scoreL = label(" ");
    JButton rematchB = btn("Rematch"), leaveB = btn("Leave");
    JTextArea chatArea = new JTextArea();
    JTextField chatF = new JTextField();
    

    GameServer server;
    JTextField portF = new JTextField("5000");
    volatile Socket socket;
    volatile ObjectOutputStream out;
    volatile ObjectInputStream in;
    javax.swing.Timer hb;
    String myName = "", roomCode = "";
    char me = ' ';
    boolean myTurn, over, inGame, closing;
    int[] score = {0, 0, 0};
    String opp = "";

    static JLabel label(String t) {
        JLabel l = new JLabel(t); l.setForeground(TXT); l.setFont(new Font("Segoe UI", Font.PLAIN, 14)); return l;
    }
    static JButton btn(String t) {
        JButton b = new JButton(t); b.setBackground(C1); b.setForeground(BG);
        b.setFont(new Font("Segoe UI", Font.BOLD, 14)); b.setFocusPainted(false);
        b.setOpaque(true); b.setBorderPainted(false); return b;
    }

    App() {
        super(APP_NAME + " | 249");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        URL u = App.class.getResource("/logo.png");
        if (u != null) setIconImage(new ImageIcon(u).getImage());
        root.add(menuPanel(), "menu");
        root.add(gamePanel(), "game");
        setContentPane(root);
        pack();
        setLocationRelativeTo(null);
    }

    // ---------- UI ----------
    JPanel menuPanel() {
        JPanel p = new JPanel(new GridLayout(0, 1, 8, 8));
        p.setBackground(BG);
        p.setBorder(BorderFactory.createEmptyBorder(30, 60, 30, 60));
        JLabel t = label(APP_NAME);
        t.setFont(new Font("Segoe UI", Font.BOLD, 34)); t.setForeground(C1);
        t.setHorizontalAlignment(SwingConstants.CENTER);
        JButton hostB = btn("Host Game"), joinB = btn("Join Game"), histB = btn("Match History");
        p.add(t); p.add(label("Username")); p.add(nameF);
        p.add(label("Port")); p.add(portF);
        p.add(hostB);
        p.add(label("Host IP (for joining)")); p.add(ipF);
        p.add(label("Room code (for joining)")); p.add(codeF); p.add(joinB);
        p.add(histB); p.add(menuStatus);
        hostB.addActionListener(e -> host());
        joinB.addActionListener(e -> join());
        histB.addActionListener(e -> showHistory());
        return p;
    }
    int getPort() {
    try {
        int p = Integer.parseInt(portF.getText().trim());
        if (p >= 1024 && p <= 65535) return p;
    } catch (NumberFormatException ignored) {}
    return -1;
}

File historyFile() { return new File(System.getProperty("user.home"), "xoarcade_history.txt"); }

void showHistory() {
    String text;
    try { text = java.nio.file.Files.readString(historyFile().toPath()); }
    catch (IOException ex) { text = "No matches played yet."; }
    JTextArea ta = new JTextArea(text, 12, 40);
    ta.setEditable(false);
    JOptionPane.showMessageDialog(this, new JScrollPane(ta), "Match History", JOptionPane.PLAIN_MESSAGE);
}

    JPanel gamePanel() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBackground(BG);
        p.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel top = new JPanel(new GridLayout(0, 1)); top.setOpaque(false);
        top.add(infoL); top.add(status);

        chatArea.setEditable(false); chatArea.setLineWrap(true);
        chatArea.setBackground(new Color(0x1c, 0x1c, 0x40)); chatArea.setForeground(TXT);
        JPanel chat = new JPanel(new BorderLayout(4, 4)); chat.setOpaque(false);
        chat.setPreferredSize(new Dimension(220, 0));
        chat.add(label("Chat"), BorderLayout.NORTH);
        chat.add(new JScrollPane(chatArea), BorderLayout.CENTER);
        chat.add(chatF, BorderLayout.SOUTH);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 5)); bottom.setOpaque(false);
        bottom.add(scoreL); bottom.add(rematchB); bottom.add(leaveB);

        p.add(top, BorderLayout.NORTH); p.add(board, BorderLayout.CENTER);
        p.add(chat, BorderLayout.EAST); p.add(bottom, BorderLayout.SOUTH);

        rematchB.setEnabled(false);
        rematchB.addActionListener(e -> {
            send(new Message(Message.Type.REMATCH));
            rematchB.setEnabled(false);
            status.setText("Waiting for opponent to accept rematch...");
        });
        leaveB.addActionListener(e -> backToMenu());
        chatF.addActionListener(e -> {
            String t = chatF.getText().trim();
            if (t.isEmpty()) return;
            Message m = new Message(Message.Type.CHAT);
         m.text = myName + ": " + t;   
            send(m);
            chatArea.append("Me: " + t + "\n");
            chatF.setText("");
        });
        return p;
    }

    class Board extends JPanel {
        char[] cells = "         ".toCharArray();
        int[] line;
        Board() {
            setBackground(BG);
            setPreferredSize(new Dimension(420, 420));
            addMouseListener(new MouseAdapter() {
                public void mousePressed(MouseEvent e) {
                       int s = Math.min(getWidth(), getHeight()) / 3;
                        int ox = (getWidth() - 3 * s) / 2, oy = (getHeight() - 3 * s) / 2;
                        if (e.getX() < ox || e.getY() < oy) return;
                        int c = (e.getX() - ox) / s, r = (e.getY() - oy) / s;
                        if (c > 2 || r > 2) return;
                    
                    int cell = r * 3 + c;
                    if (!myTurn || over || cells[cell] != ' ') { Toolkit.getDefaultToolkit().beep(); return; }
                    Message m = new Message(Message.Type.MOVE);
                    m.cell = cell;
                    send(m);                    // server decide karega, client sirf request bhejta hai
                }
            });
        }
        void set(String s) { cells = s.toCharArray(); repaint(); }

        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int s = Math.min(getWidth(), getHeight()) / 3, p = s / 5;
            g.translate((getWidth() - 3 * s) / 2, (getHeight() - 3 * s) / 2);
            g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(70, 70, 130));
            for (int i = 1; i < 3; i++) {
                g.drawLine(i * s, 10, i * s, 3 * s - 10);
                g.drawLine(10, i * s, 3 * s - 10, i * s);
            }
            for (int i = 0; i < 9; i++) {
                int x = (i % 3) * s, y = (i / 3) * s;
                if (cells[i] == 'X') {
                    g.setColor(C2);
                    g.drawLine(x + p, y + p, x + s - p, y + s - p);
                    g.drawLine(x + s - p, y + p, x + p, y + s - p);
                } else if (cells[i] == 'O') {
                    g.setColor(C1);
                    g.drawOval(x + p, y + p, s - 2 * p, s - 2 * p);
                }
            }
            if (line != null) {
                g.setColor(Color.WHITE);
                g.setStroke(new BasicStroke(7, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawLine((line[0] % 3) * s + s / 2, (line[0] / 3) * s + s / 2,
                           (line[2] % 3) * s + s / 2, (line[2] / 3) * s + s / 2);
            }
        }
    }

    // ---------- Networking ----------
   void host() {
    String name = nameF.getText().trim();
    if (!validName(name)) return;                 // pehle validate, phir server
    int port = getPort();
    if (port < 0) { menuStatus.setText("Port must be 1024-65535."); return; }
    try {
        server = new GameServer(port);
        server.start();
    } catch (IOException e) {
        menuStatus.setText("Cannot start server (port " + port + " busy?)");
        server = null;
        return;
    }
    myName = name;
    Message m = new Message(Message.Type.CREATE);
    m.name = name;
    connect("127.0.0.1", port, m);
}

    void join() {
    String name = nameF.getText().trim();
    String ip = ipF.getText().trim(), code = codeF.getText().trim();
    if (!validName(name)) return;
    int port = getPort();
    if (port < 0) { menuStatus.setText("Port must be 1024-65535."); return; }
    if (ip.isEmpty() || code.isEmpty()) { menuStatus.setText("Enter host IP and room code."); return; }
    if (!ip.matches("[A-Za-z0-9.\\-]+")) { menuStatus.setText("Invalid IP / hostname."); return; }
    if (code.length() != 4) { menuStatus.setText("Room code is 4 characters."); return; }
    myName = name;
    Message m = new Message(Message.Type.JOIN);
    m.name = name; m.text = code;
    connect(ip, port, m);
}

boolean validName(String n) {
    if (n.isEmpty()) { menuStatus.setText("Username cannot be empty."); return false; }
    if (n.length() > 15) { menuStatus.setText("Username max 15 characters."); return false; }
    if (!n.matches("[A-Za-z0-9_ ]+")) { menuStatus.setText("Only letters, digits, _ and space."); return false; }
    return true;
}

  void connect(String ip, int port, Message first) {
    menuStatus.setText("Connecting...");
    closing = false;
    new Thread(() -> {
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(ip, port), 3000);
            socket.setSoTimeout(10000);               // server se 10 sec kuch nahi -> lost
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            in = new ObjectInputStream(socket.getInputStream());
            send(first);
            startHeartbeat();
            while (true) {
                Message m = (Message) in.readObject();
                SwingUtilities.invokeLater(() -> handle(m));
            }
        } catch (Exception e) {
            if (closing) return;
            SwingUtilities.invokeLater(() -> {
                if (inGame) {
                    JOptionPane.showMessageDialog(this, "Connection lost.");
                    backToMenu();
                } else {
                    closeConn();
                    menuStatus.setText("Cannot connect to " + ip + ":" + port
                            + " - check IP, port and Windows Firewall");
                }
            });
        }
    }).start();
}

void startHeartbeat() {
    SwingUtilities.invokeLater(() -> {
        if (hb != null) hb.stop();
        hb = new javax.swing.Timer(3000, ev -> send(new Message(Message.Type.PING)));
        hb.start();
    });
}

synchronized void send(Message m) {
    try { if (out != null) { out.writeObject(m); out.flush(); out.reset(); } }
    catch (IOException e) { SwingUtilities.invokeLater(() -> status.setText("Send failed.")); }
}

void closeConn() {
    closing = true;
    if (hb != null) hb.stop();
    try { if (socket != null) socket.close(); } catch (IOException ignored) {}
    if (server != null) { server.stop(); server = null; }
}

    void backToMenu() {
        closeConn();
        inGame = false;
        menuStatus.setText(" ");
        cards.show(root, "menu");
    }

    // ---------- Message handling (EDT pe chalta hai) ----------
    int idx() { return me == 'X' ? 0 : 1; }

    void handle(Message m) {
        switch (m.type) {
            case ROOM_CREATED:
                inGame = true; over = true; myTurn = false;
                board.line = null; board.set("         ");
                score = new int[]{0, 0, 0}; scoreL.setText(" ");
                chatArea.setText("");
                roomCode = m.text;
                infoL.setText("Room code: " + roomCode + "   |   Your IP: " + localIp());
              
                status.setText("Waiting for opponent to join...");
                rematchB.setEnabled(false);
                cards.show(root, "game");
                break;
            case GAME_START:
                inGame = true; me = m.symbol; opp = m.name; over = false;
                board.line = null; board.set(m.board);
                myTurn = (m.turn == idx());
                parseScore(m.score);
                infoL.setText("You are " + me + "   vs   " + opp);
                updateStatus();
                rematchB.setEnabled(false);
                cards.show(root, "game");
                break;
            case UPDATE:
                board.line = m.line; board.set(m.board);
                myTurn = (m.turn == idx());
                parseScore(m.score);
                if (!m.result.isEmpty()) {
                    over = true; myTurn = false; rematchB.setEnabled(true);
                    String r = m.result.equals("DRAW") ? "Draw!" : m.result.equals("" + me) ? "You win!" : "You lose!";
                    status.setText(r + "  Click Rematch to play again.");
                    saveHistory(r);
                    if (r.equals("You win!")) Toolkit.getDefaultToolkit().beep();
                } else updateStatus();
                break;
            case REMATCH_REQUEST:
                status.setText("Opponent wants a rematch. Click Rematch to accept.");
                break;
            case CHAT:
                chatArea.append(m.text + "\n");
                break;
            case OPPONENT_LEFT:
                JOptionPane.showMessageDialog(this, "Opponent disconnected." + (over ? "" : " You win!"));
                if (server != null) {                      // main host hoon -> room wahi rahega
                    over = true; myTurn = false; opp = "";
                    board.line = null; board.set("         ");
                    score = new int[]{0, 0, 0}; scoreL.setText(" ");
                    rematchB.setEnabled(false);
                    infoL.setText("Room code: " + roomCode + "   |   Your IP: " + localIp());
                    status.setText("Waiting for a new opponent to join...");
                } else {
                    backToMenu();
                }
                break;
            case ERROR:
                if (inGame) status.setText(m.text);
                else { menuStatus.setText(m.text); closeConn(); }
                break;
            default:
        }
    }

    void updateStatus() { status.setText(myTurn ? "Your turn (" + me + ")" : "Opponent's turn..."); }

    void parseScore(String s) {
        String[] a = s.split(",");
        int x = Integer.parseInt(a[0]), o = Integer.parseInt(a[1]), d = Integer.parseInt(a[2]);
        int mine = me == 'X' ? x : o, theirs = me == 'X' ? o : x;
        scoreL.setText("You " + mine + "  |  " + opp + " " + theirs + "  |  Draws " + d);
    }

    String localIp() {
        try (DatagramSocket ds = new DatagramSocket()) {
            ds.connect(InetAddress.getByName("8.8.8.8"), 10002);
            return ds.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            try { return InetAddress.getLocalHost().getHostAddress(); }
            catch (UnknownHostException ex) { return "unknown"; }
        }
    }

    // File handling: match history
    void saveHistory(String result) {
    try (PrintWriter w = new PrintWriter(new FileWriter(historyFile(), true))) {
        w.println(new java.util.Date() + " | vs " + opp + " | " + result);
    } catch (IOException ignored) {}
}

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new App().setVisible(true));
    }
}