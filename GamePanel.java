import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

/**
 * GamePanel class
 * The Swing drawing surface responsible for rendering the Dungeon model.
 * It walks the tile grid and paints each tile, then draws the player on top.
 * This class only draws; all state and rules live in the Dungeon model.
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
class GamePanel extends JPanel {

    /** Pixel size of a single square tile. */
    public static final int TILE_SIZE = 48;

    /** Pixel height of the heads-up display drawn above the dungeon grid. */
    public static final int HUD_HEIGHT = 40;

    // The model this panel renders.
    private final Dungeon dungeon;

    // Colors used for the temporary placeholder graphics.
    private static final Color FLOOR_COLOR = Color.decode("#3a3a4d");
    private static final Color WALL_COLOR = Color.decode("#8a5a2b");
    private static final Color PLAYER_COLOR = Color.decode("#ffd23f");
    private static final Color COIN_COLOR = Color.decode("#f5b400");
    private static final Color COIN_EDGE_COLOR = Color.decode("#7a5200");
    private static final Color KEY_COLOR = Color.decode("#d4af37");
    private static final Color KEY_EDGE_COLOR = Color.decode("#6e5410");
    private static final Color EXIT_LOCKED_COLOR = Color.decode("#7a2e2e");
    private static final Color EXIT_LOCKED_EDGE = Color.decode("#2a0f0f");
    private static final Color EXIT_UNLOCKED_COLOR = Color.decode("#2ecc71");
    private static final Color EXIT_UNLOCKED_EDGE = Color.decode("#146b3a");
    private static final Color GRID_COLOR = Color.decode("#26262f");
    private static final Color HUD_BG_COLOR = Color.decode("#15151c");
    private static final Color HUD_TEXT_COLOR = Color.decode("#ffd23f");
    private static final Color KEY_HELD_COLOR = Color.decode("#2ecc71");
    private static final Color COMPLETION_OVERLAY = new Color(0, 0, 0, 170);
    private static final Color COMPLETION_TEXT_COLOR = Color.decode("#ffffff");
    private static final Color SLIME_COLOR = Color.decode("#3ddc5a");
    private static final Color SLIME_EDGE_COLOR = Color.decode("#1f7a33");
    private static final Color SLIME_EYE_COLOR = Color.decode("#10231a");
    private static final Color GHOST_COLOR = Color.decode("#dceffb");
    private static final Color GHOST_EDGE_COLOR = Color.decode("#7fb4d6");
    private static final Color GHOST_EYE_COLOR = Color.decode("#1b3a52");
    private static final Color HEART_FULL_COLOR = Color.decode("#ff4d5e");
    private static final Color HEART_EMPTY_COLOR = Color.decode("#3a2530");
    private static final Color HEART_EDGE_COLOR = Color.decode("#7a1f2a");
    private static final Color SHIELD_COLOR = Color.decode("#36c5ff");
    private static final Color DEFEAT_OVERLAY = new Color(20, 0, 0, 195);
    private static final Color DEFEAT_TEXT_COLOR = Color.decode("#ff5566");

    /**
     * Creates a panel that renders the given dungeon.
     * @param model the dungeon to draw
     */
    public GamePanel(Dungeon model) {
        this.dungeon = model;
        setFocusable(true);
        setBackground(GRID_COLOR);
        setPreferredSize(new Dimension(
                dungeon.getCols() * TILE_SIZE,
                HUD_HEIGHT + dungeon.getRows() * TILE_SIZE));
        setupKeyBindings();
    }

    /*
     * Registers Swing key bindings so that WASD and the arrow keys move the
     * player one tile at a time while this panel has window focus.
     */
    private void setupKeyBindings() {
        InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();

        bindMove(im, am, "UP", KeyEvent.VK_UP, -1, 0);
        bindMove(im, am, "DOWN", KeyEvent.VK_DOWN, 1, 0);
        bindMove(im, am, "LEFT", KeyEvent.VK_LEFT, 0, -1);
        bindMove(im, am, "RIGHT", KeyEvent.VK_RIGHT, 0, 1);
        bindMove(im, am, "UP_W", KeyEvent.VK_W, -1, 0);
        bindMove(im, am, "DOWN_S", KeyEvent.VK_S, 1, 0);
        bindMove(im, am, "LEFT_A", KeyEvent.VK_A, 0, -1);
        bindMove(im, am, "RIGHT_D", KeyEvent.VK_D, 0, 1);
    }

    /*
     * Binds a single key to an action that attempts the given move and
     * repaints only when the move succeeds.
     */
    private void bindMove(InputMap im, ActionMap am, String action,
                          int key, int dRow, int dCol) {
        im.put(KeyStroke.getKeyStroke(key, 0), action);
        am.put(action, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (dungeon.movePlayer(dRow, dCol)) {
                    repaint();
                }
            }
        });
    }

    /**
     * Paints the dungeon: every tile, then the player.
     * @param g the graphics context
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Draw the score HUD above the dungeon grid.
        drawHud(g2);

        // Draw the tile grid, shifted down by the HUD height.
        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                drawTile(g2, row, col, dungeon.tileAt(row, col));
            }
        }

        // Draw the exit, colored by whether it is locked or unlocked.
        drawExit(g2, dungeon.getExitRow(), dungeon.getExitCol(), dungeon.hasKey());

        // Draw any remaining coins on top of the floor tiles.
        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                if (dungeon.hasCoin(row, col)) {
                    drawCoin(g2, row, col);
                }
            }
        }

        // Draw the key on top of the floor, if it has not been collected.
        if (dungeon.isKeyPresent()) {
            drawKey(g2, dungeon.getKeyRow(), dungeon.getKeyCol());
        }

        // Draw the patrolling slime on top of the floor tiles.
        drawSlime(g2, dungeon.getSlime());

        // Draw the chasing ghost on top of the floor tiles.
        drawGhost(g2, dungeon.getGhost());

        // Draw the player on top of the tiles.
        drawPlayer(g2, dungeon.getPlayerRow(), dungeon.getPlayerCol());

        // Overlay a completion message once the dungeon is finished.
        if (dungeon.isCompleted()) {
            drawCompletionMessage(g2);
        }

        // Overlay a Game Over message once the player has been defeated. The
        // model keeps completion and defeat mutually exclusive, so at most one
        // of these banners is ever shown.
        if (dungeon.isDefeated()) {
            drawDefeatMessage(g2);
        }
    }

    /*
     * Draws a single tile of the given type as a filled square with a thin
     * border so the grid lines are visible with temporary placeholder art.
     */
    private void drawTile(Graphics2D g2, int row, int col, TileType type) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;

        g2.setColor(type == TileType.WALL ? WALL_COLOR : FLOOR_COLOR);
        g2.fillRect(x, y, TILE_SIZE, TILE_SIZE);

        g2.setColor(GRID_COLOR);
        g2.drawRect(x, y, TILE_SIZE, TILE_SIZE);
    }

    /*
     * Draws the player as a circle centered within its tile.
     */
    private void drawPlayer(Graphics2D g2, int row, int col) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int margin = TILE_SIZE / 6;

        g2.setColor(PLAYER_COLOR);
        g2.fillOval(x + margin, y + margin,
                TILE_SIZE - 2 * margin, TILE_SIZE - 2 * margin);
    }

    /*
     * Draws the patrolling slime as a temporary green creature: a rounded,
     * dome-topped body resting on the floor line with two small eyes, clearly
     * distinct from the circular gold player. The eyes sit toward the slime's
     * facing direction to hint at which way it is moving.
     */
    private void drawSlime(Graphics2D g2, Slime slime) {
        int x = slime.getCol() * TILE_SIZE;
        int y = HUD_HEIGHT + slime.getRow() * TILE_SIZE;
        int margin = TILE_SIZE / 6;
        int bodyX = x + margin;
        int bodyY = y + TILE_SIZE / 3;
        int bodyW = TILE_SIZE - 2 * margin;
        int bodyH = TILE_SIZE / 2;

        // Dome-shaped body: a rounded rectangle sitting on the lower half.
        g2.setColor(SLIME_COLOR);
        g2.fillRoundRect(bodyX, bodyY, bodyW, bodyH, 16, 16);
        g2.setColor(SLIME_EDGE_COLOR);
        g2.drawRoundRect(bodyX, bodyY, bodyW, bodyH, 16, 16);

        // Two eyes, nudged toward the facing direction.
        int eyeR = TILE_SIZE / 14;
        int eyeY = bodyY + bodyH / 3 - eyeR;
        int look = (slime.getDirection() == Slime.DIR_LEFT) ? -TILE_SIZE / 12
                : TILE_SIZE / 12;
        int leftEyeX = bodyX + bodyW / 3 - eyeR + look;
        int rightEyeX = bodyX + 2 * bodyW / 3 - eyeR + look;
        g2.setColor(SLIME_EYE_COLOR);
        g2.fillOval(leftEyeX, eyeY, eyeR * 2, eyeR * 2);
        g2.fillOval(rightEyeX, eyeY, eyeR * 2, eyeR * 2);
    }

    /*
     * Draws the chasing ghost as a temporary pale blue-white specter: a
     * dome-topped body with a wavy, scalloped bottom edge and two dark eyes.
     * The rounded top and rippling skirt make it read clearly differently from
     * both the circular gold player and the squat green slime.
     */
    private void drawGhost(Graphics2D g2, Ghost ghost) {
        int x = ghost.getCol() * TILE_SIZE;
        int y = HUD_HEIGHT + ghost.getRow() * TILE_SIZE;
        int margin = TILE_SIZE / 6;
        int bodyX = x + margin;
        int bodyW = TILE_SIZE - 2 * margin;
        int topY = y + margin;
        int bottomY = y + TILE_SIZE - margin;
        int domeH = bodyW; // dome arc height matches its width for a round top

        // Body: a rounded-top rectangle whose lower edge is replaced by the
        // scalloped skirt drawn below.
        g2.setColor(GHOST_COLOR);
        g2.fillArc(bodyX, topY, bodyW, domeH, 0, 180);
        g2.fillRect(bodyX, topY + domeH / 2, bodyW,
                bottomY - (topY + domeH / 2));

        // Scalloped skirt: three downward bumps along the bottom edge.
        int waveW = bodyW / 3;
        for (int i = 0; i < 3; i++) {
            int wx = bodyX + i * waveW;
            g2.fillArc(wx, bottomY - waveW, waveW, waveW, 180, 180);
        }

        // Outline the dome top so the silhouette is distinct from the floor.
        g2.setColor(GHOST_EDGE_COLOR);
        g2.drawArc(bodyX, topY, bodyW, domeH, 0, 180);

        // Two dark eyes centered in the upper body.
        int eyeR = TILE_SIZE / 14;
        int eyeY = topY + domeH / 2;
        int leftEyeX = bodyX + bodyW / 3 - eyeR;
        int rightEyeX = bodyX + 2 * bodyW / 3 - eyeR;
        g2.setColor(GHOST_EYE_COLOR);
        g2.fillOval(leftEyeX, eyeY, eyeR * 2, eyeR * 2);
        g2.fillOval(rightEyeX, eyeY, eyeR * 2, eyeR * 2);
    }

    /*
     * Draws a coin as a small gold diamond, centered in its tile and outlined
     * so it reads clearly and looks different from the circular player.
     */
    private void drawCoin(Graphics2D g2, int row, int col) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int cx = x + TILE_SIZE / 2;
        int cy = y + TILE_SIZE / 2;
        int r = TILE_SIZE / 5;

        int[] xs = { cx, cx + r, cx, cx - r };
        int[] ys = { cy - r, cy, cy + r, cy };

        g2.setColor(COIN_COLOR);
        g2.fillPolygon(xs, ys, 4);
        g2.setColor(COIN_EDGE_COLOR);
        g2.drawPolygon(xs, ys, 4);
    }

    /*
     * Draws the exit tile. A locked exit is rendered as a dark red square with
     * a small keyhole; an unlocked exit is a green square with an open doorway,
     * so the two states are visually distinct.
     */
    private void drawExit(Graphics2D g2, int row, int col, boolean unlocked) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int pad = TILE_SIZE / 6;

        Color face = unlocked ? EXIT_UNLOCKED_COLOR : EXIT_LOCKED_COLOR;
        Color edge = unlocked ? EXIT_UNLOCKED_EDGE : EXIT_LOCKED_EDGE;

        g2.setColor(face);
        g2.fillRoundRect(x + pad, y + pad, TILE_SIZE - 2 * pad,
                TILE_SIZE - 2 * pad, 10, 10);
        g2.setColor(edge);
        g2.drawRoundRect(x + pad, y + pad, TILE_SIZE - 2 * pad,
                TILE_SIZE - 2 * pad, 10, 10);

        int cx = x + TILE_SIZE / 2;
        if (unlocked) {
            // Open doorway: a tall rounded rectangle arch.
            int dw = TILE_SIZE / 3;
            int dh = TILE_SIZE - 2 * pad;
            g2.setColor(edge);
            g2.fillRoundRect(cx - dw / 2, y + pad, dw, dh, 12, 12);
        } else {
            // Keyhole: a small circle with a short stem beneath it.
            int kr = TILE_SIZE / 10;
            g2.setColor(edge);
            g2.fillOval(cx - kr, y + TILE_SIZE / 2 - kr * 2, kr * 2, kr * 2);
            g2.fillRect(cx - kr / 2, y + TILE_SIZE / 2 - kr, kr, TILE_SIZE / 4);
        }
    }

    /*
     * Draws the collectible key as a simple gold key: a round bow (head) with a
     * shaft and two teeth. This is clearly different from the coin diamond and
     * the circular player.
     */
    private void drawKey(Graphics2D g2, int row, int col) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int s = TILE_SIZE;

        int bowR = s / 5;
        int bowCx = x + s / 4;
        int bowCy = y + s / 2;

        // Shaft from the bow to the tip of the key.
        int shaftY = bowCy;
        int shaftLeft = bowCx + bowR - 2;
        int shaftRight = x + 3 * s / 4;

        g2.setColor(KEY_COLOR);
        g2.fillRect(shaftLeft, shaftY - 2, shaftRight - shaftLeft, 4);

        // Two teeth near the tip, pointing downward.
        g2.fillRect(shaftRight - 2, shaftY, 3, s / 6);
        g2.fillRect(shaftRight - s / 6, shaftY, 3, s / 8);

        // Bow (head): a filled ring.
        g2.setColor(KEY_COLOR);
        g2.fillOval(bowCx - bowR, bowCy - bowR, bowR * 2, bowR * 2);
        g2.setColor(FLOOR_COLOR);
        int hole = bowR / 2;
        g2.fillOval(bowCx - hole, bowCy - hole, hole * 2, hole * 2);
        g2.setColor(KEY_EDGE_COLOR);
        g2.drawOval(bowCx - bowR, bowCy - bowR, bowR * 2, bowR * 2);
    }

    /*
     * Overlays a translucent band and a temporary completion message across the
     * center of the dungeon once the player reaches the exit.
     */
    private void drawCompletionMessage(Graphics2D g2) {
        int w = getWidth();
        int h = getHeight();
        int bandHeight = HUD_HEIGHT + 2 * TILE_SIZE;
        int bandY = (h - bandHeight) / 2;

        g2.setColor(COMPLETION_OVERLAY);
        g2.fillRect(0, bandY, w, bandHeight);

        g2.setColor(COMPLETION_TEXT_COLOR);
        g2.setFont(getFont().deriveFont(Font.BOLD, 28f));
        String message = "Dungeon Completed!";
        FontMetrics fm = g2.getFontMetrics();
        int textX = (w - fm.stringWidth(message)) / 2;
        int textY = bandY + bandHeight / 2 + fm.getAscent() / 2;
        g2.drawString(message, textX, textY);
    }

    /*
     * Overlays a translucent dark-red band and a clear Game Over message across
     * the center of the dungeon once the player has been defeated.
     */
    private void drawDefeatMessage(Graphics2D g2) {
        int w = getWidth();
        int h = getHeight();
        int bandHeight = HUD_HEIGHT + 2 * TILE_SIZE;
        int bandY = (h - bandHeight) / 2;

        g2.setColor(DEFEAT_OVERLAY);
        g2.fillRect(0, bandY, w, bandHeight);

        g2.setColor(DEFEAT_TEXT_COLOR);
        g2.setFont(getFont().deriveFont(Font.BOLD, 28f));
        String message = "Game Over";
        FontMetrics fm = g2.getFontMetrics();
        int textX = (w - fm.stringWidth(message)) / 2;
        int textY = bandY + bandHeight / 2 + fm.getAscent() / 2;
        g2.drawString(message, textX, textY);
    }

    /*
     * Draws the heads-up display band showing the current score, the player's
     * health as a row of hearts, whether the player is temporarily protected
     * from damage, and whether the player currently possesses the key.
     */
    private void drawHud(Graphics2D g2) {
        g2.setColor(HUD_BG_COLOR);
        g2.fillRect(0, 0, getWidth(), HUD_HEIGHT);

        g2.setFont(getFont().deriveFont(Font.BOLD, 18f));
        FontMetrics fm = g2.getFontMetrics();
        int textY = (HUD_HEIGHT + fm.getAscent() - fm.getDescent()) / 2;

        // Score, on the left.
        g2.setColor(HUD_TEXT_COLOR);
        String scoreText = "Score: " + dungeon.getScore();
        g2.drawString(scoreText, 12, textY);

        // Health hearts, immediately right of the score. One heart per maximum
        // health point: filled hearts show what remains, dark hearts show what
        // was lost.
        int heartSize = 18;
        int heartGap = 6;
        int heartX = 12 + fm.stringWidth(scoreText) + 20;
        int heartY = (HUD_HEIGHT - heartSize) / 2;
        for (int i = 0; i < Dungeon.MAX_HEALTH; i++) {
            boolean filled = i < dungeon.getHealth();
            drawHeart(g2, heartX, heartY, heartSize, filled);
            heartX += heartSize + heartGap;
        }

        // Temporary damage-protection indicator, shown only while shielded, so
        // the player can tell when contact will not cost a heart.
        if (dungeon.isProtected()) {
            g2.setColor(SHIELD_COLOR);
            g2.drawString("PROTECTED", heartX + 14, textY);
        }

        // Key possession, on the right.
        String keyText = dungeon.hasKey() ? "Key: Yes" : "Key: No";
        g2.setColor(dungeon.hasKey() ? KEY_HELD_COLOR : HUD_TEXT_COLOR);
        g2.drawString(keyText, getWidth() - fm.stringWidth(keyText) - 12, textY);
    }

    /*
     * Draws a single small heart at the given top-left corner. A filled heart
     * uses the bright health color; an empty heart uses a dark color to read as
     * a lost point, both outlined so the silhouette stays clear at HUD size.
     */
    private void drawHeart(Graphics2D g2, int x, int y, int size, boolean filled) {
        int half = size / 2;
        // Two lobes across the top and a point at the bottom form the heart.
        g2.setColor(filled ? HEART_FULL_COLOR : HEART_EMPTY_COLOR);
        g2.fillOval(x, y, half, half);
        g2.fillOval(x + half, y, half, half);
        int[] xs = { x, x + size, x + half };
        int[] ys = { y + half, y + half, y + size };
        g2.fillPolygon(xs, ys, 3);

        g2.setColor(HEART_EDGE_COLOR);
        g2.drawOval(x, y, half, half);
        g2.drawOval(x + half, y, half, half);
        g2.drawPolygon(xs, ys, 3);
    }
}
