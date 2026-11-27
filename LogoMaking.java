import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

public class LogoMaking {

    static final String[] X_PIX = { "10001", "01010", "00100", "01010", "10001" };
    static final String[] O_PIX = { "01110", "10001", "10001", "10001", "01110" };

    // pixel-block symbol draw karta hai (glow=true to peeche halka glow)
    static void pixelSymbol(Graphics2D g, String[] pat, int ox, int oy, int b, Color c, boolean glow) {
        for (int r = 0; r < 5; r++)
            for (int col = 0; col < 5; col++)
                if (pat[r].charAt(col) == '1') {
                    int x = ox + col * b, y = oy + r * b;
                    if (glow) {
                        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 45));
                        g.fillRect(x - 5, y - 5, b + 10, b + 10);
                    }
                    g.setColor(c);
                    g.fillRect(x, y, b - 1, b - 1);
                }
    }

    public static void main(String[] args) throws Exception {
        int S = 256;
        BufferedImage img = new BufferedImage(S, S, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Color orange = new Color(0xff, 0x9f, 0x1c);
        Color pink   = new Color(0xf7, 0x25, 0x85);
        Color dark   = new Color(0x14, 0x14, 0x14);

        // rounded shape ke bahar kuch draw na ho
        g.setClip(new RoundRectangle2D.Float(0, 0, S, S, 48, 48));

        // background
        g.setPaint(new GradientPaint(0, 0, new Color(0x2a, 0x1f, 0x14), 0, S, dark));
        g.fillRect(0, 0, S, S);

        // board
        int cell = 56, bx = 44, by = 20;
        g.setColor(new Color(0xff, 0x9f, 0x1c, 160));
        for (int i = 1; i < 3; i++) {
            g.fillRect(bx + i * cell - 2, by + 4, 4, 3 * cell - 8);
            g.fillRect(bx + 4, by + i * cell - 2, 3 * cell - 8, 4);
        }

        // symbols: X ne diagonal pe jeet li
        String[][] layout = { {"X","O",""}, {"O","X",""}, {"","O","X"} };
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++) {
                String s = layout[r][c];
                int ox = bx + c * cell + 8, oy = by + r * cell + 8;
                if (s.equals("X")) pixelSymbol(g, X_PIX, ox, oy, 8, pink, true);
                if (s.equals("O")) pixelSymbol(g, O_PIX, ox, oy, 8, orange, false);
            }

        // jeet ki line (diagonal)
        g.setColor(new Color(255, 255, 255, 200));
        g.setStroke(new BasicStroke(4, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(bx + 8, by + 8, bx + 3 * cell - 8, by + 3 * cell - 8);

        // naam
        g.setFont(new Font("Consolas", Font.BOLD, 30));
        FontMetrics fm = g.getFontMetrics();
        String t = "XO ARCADE";
        int tx = (S - fm.stringWidth(t)) / 2;
        g.setColor(new Color(pink.getRed(), pink.getGreen(), pink.getBlue(), 90));
        g.drawString(t, tx + 2, 227);        // shadow
        g.setColor(orange);
        g.drawString(t, tx, 225);

        // CRT scanlines
        g.setColor(new Color(0, 0, 0, 50));
        for (int y = 0; y < S; y += 4) g.fillRect(0, y, S, 1);

        // border
        g.setClip(null);
        g.setColor(orange);
        g.setStroke(new BasicStroke(5));
        g.drawRoundRect(3, 3, S - 7, S - 7, 46, 46);

        g.dispose();

        File dir = new File(System.getProperty("user.dir"), "res");
        if (!dir.exists() && !dir.mkdirs()) {
            System.out.println("Cannot create folder: " + dir.getAbsolutePath());
            return;
        }
        File f = new File(dir, "logo.png");
        ImageIO.write(img, "png", f);
        System.out.println("Done: " + f.getAbsolutePath());
    }
}