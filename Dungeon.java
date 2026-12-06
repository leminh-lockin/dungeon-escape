/**
 * Dungeon class
 * The independent game-logic model for the dungeon. It owns a fixed-size
 * grid of tiles (15 columns by 11 rows) and the player's current position.
 * This class contains no Swing/AWT dependencies so that the logic can be
 * tested and reasoned about separately from rendering.
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
public class Dungeon {

    /** Number of tile columns in the dungeon. */
    public static final int COLS = 15;

    /** Number of tile rows in the dungeon. */
    public static final int ROWS = 11;

    // The tile grid, indexed as grid[row][col].
    private final TileType[][] grid;

    // The player's position in grid coordinates.
    private int playerRow;
    private int playerCol;

    /**
     * Builds the default dungeon: a rectangular wall border surrounding an
     * open floor interior, with the player placed at the center floor tile.
     */
    public Dungeon() {
        grid = new TileType[ROWS][COLS];

        // Fill the interior with floor, then raise the border walls.
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                boolean border = (row == 0 || row == ROWS - 1
                        || col == 0 || col == COLS - 1);
                grid[row][col] = border ? TileType.WALL : TileType.FLOOR;
            }
        }

        // Place the player on an open floor tile near the center.
        playerRow = ROWS / 2;
        playerCol = COLS / 2;
    }

    /**
     * Returns the number of columns in the grid.
     * @return column count
     */
    public int getCols() {
        return COLS;
    }

    /**
     * Returns the number of rows in the grid.
     * @return row count
     */
    public int getRows() {
        return ROWS;
    }

    /**
     * Returns the tile type at the given coordinates.
     * @param row the row index
     * @param col the column index
     * @return the tile type at that cell
     * @throws IndexOutOfBoundsException if the coordinates are outside the grid
     */
    public TileType tileAt(int row, int col) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS) {
            throw new IndexOutOfBoundsException(
                    "Tile (" + row + ", " + col + ") is outside the dungeon.");
        }
        return grid[row][col];
    }

    /**
     * Reports whether the tile at the given coordinates is walkable.
     * @param row the row index
     * @param col the column index
     * @return true if the cell is inside the grid and is a floor tile
     */
    public boolean isWalkable(int row, int col) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS) {
            return false;
        }
        return grid[row][col] == TileType.FLOOR;
    }

    /**
     * Returns the player's current row.
     * @return player row index
     */
    public int getPlayerRow() {
        return playerRow;
    }

    /**
     * Returns the player's current column.
     * @return player column index
     */
    public int getPlayerCol() {
        return playerCol;
    }

    /**
     * Attempts to move the player by the given row/column delta. The move is
     * only applied if the destination tile is walkable.
     * @param dRow the row delta (typically -1, 0, or 1)
     * @param dCol the column delta (typically -1, 0, or 1)
     * @return true if the player moved, false if the move was blocked
     */
    public boolean movePlayer(int dRow, int dCol) {
        int newRow = playerRow + dRow;
        int newCol = playerCol + dCol;
        if (isWalkable(newRow, newCol)) {
            playerRow = newRow;
            playerCol = newCol;
            return true;
        }
        return false;
    }
}
