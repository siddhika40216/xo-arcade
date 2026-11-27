import java.io.Serializable;

public class Message implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Type { CREATE, JOIN, ROOM_CREATED, GAME_START, MOVE, UPDATE,
                   REMATCH, REMATCH_REQUEST, CHAT, OPPONENT_LEFT, ERROR,
                   PING, PONG }

    public Type type;
    public String name, text, board, result = "", score = "0,0,0";
    public int cell, turn;
    public char symbol;
    public int[] line;

    public Message(Type type) { this.type = type; }
}