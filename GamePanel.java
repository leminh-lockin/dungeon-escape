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
    private static final Color GRID_COLOR = Color.decode("#26262f");
    private static final Color HUD_BG_COLOR = Color.decode("#15151c");
    private static final Color HUD_TEXT_COLOR = Color.decode("#ffd23f");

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

        // Draw any remaining coins on top of the floor tiles.
        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                if (dungeon.hasCoin(row, col)) {
                    drawCoin(g2, row, col);
                }
            }
        }

        // Draw the player on top of the tiles.
        drawPlayer(g2, dungeon.getPlayerRow(), dungeon.getPlayerCol());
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
     * Draws the heads-up display band and the current score within it.
     */
    private void drawHud(Graphics2D g2) {
        g2.setColor(HUD_BG_COLOR);
        g2.fillRect(0, 0, getWidth(), HUD_HEIGHT);

        g2.setColor(HUD_TEXT_COLOR);
        g2.setFont(getFont().deriveFont(Font.BOLD, 18f));
        String text = "Score: " + dungeon.getScore();
        int textX = 12;
        int textY = (HUD_HEIGHT + g2.getFontMetrics().getAscent()
                - g2.getFontMetrics().getDescent()) / 2;
        g2.drawString(text, textX, textY);
    }
}
