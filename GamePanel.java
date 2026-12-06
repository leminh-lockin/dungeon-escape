import javax.swing.*;
import java.awt.*;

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

    // The model this panel renders.
    private final Dungeon dungeon;

    // Colors used for the temporary placeholder graphics.
    private static final Color FLOOR_COLOR = Color.decode("#3a3a4d");
    private static final Color WALL_COLOR = Color.decode("#8a5a2b");
    private static final Color PLAYER_COLOR = Color.decode("#ffd23f");
    private static final Color GRID_COLOR = Color.decode("#26262f");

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
                dungeon.getRows() * TILE_SIZE));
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

        // Draw the tile grid.
        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                drawTile(g2, row, col, dungeon.tileAt(row, col));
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
        int y = row * TILE_SIZE;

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
        int y = row * TILE_SIZE;
        int margin = TILE_SIZE / 6;

        g2.setColor(PLAYER_COLOR);
        g2.fillOval(x + margin, y + margin,
                TILE_SIZE - 2 * margin, TILE_SIZE - 2 * margin);
    }
}
