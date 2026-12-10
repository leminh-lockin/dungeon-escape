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

    // Tracks which floor tiles still hold a collectible coin. Indexed as
    // coinGrid[row][col]; a collected coin sets its cell back to false so it
    // can never award points again.
    private final boolean[][] coinGrid;

    // The player's position in grid coordinates.
    private int playerRow;
    private int playerCol;

    // Counts the number of successful moves made by the player.
    private int turnCount;

    // The player's current score, increased when coins are collected.
    private int score;

    // Whether the player currently possesses the key.
    private boolean hasKey;

    // The fixed location of the single key, as {row, col}.
    private int keyRow;
    private int keyCol;

    // Whether the key still lies uncollected on its tile.
    private boolean keyPresent;

    // The fixed location of the single exit, as {row, col}.
    private final int exitRow;
    private final int exitCol;

    // Whether the player has completed the dungeon by reaching the exit.
    private boolean completed;

    // The enemies that act in response to the player's successful moves. Each
    // enemy takes a step according to its own move interval (see Enemy), so the
    // slime acts every turn while the ghost acts every second turn. Holding
    // them in a list keeps the game loop independent of any specific enemy type
    // and lets more enemies be added later.
    private final java.util.List<Enemy> enemies;

    // The patrolling slime enemy, kept as a named field for accessors.
    private final Slime slime;

    // The chasing ghost enemy, kept as a named field for accessors.
    private final Ghost ghost;

    // Points awarded for collecting a single coin.
    public static final int COIN_VALUE = 10;

    // Points awarded once for completing the dungeon.
    public static final int COMPLETION_BONUS = 100;

    // Fixed, reachable coin positions as {row, col} pairs. Every coordinate is
    // an interior floor tile well inside the wall border, so all are reachable.
    // None coincides with the key, the exit, or the player's starting tile.
    private static final int[][] COIN_POSITIONS = {
            {1, 1},
            {1, COLS - 2},
            {ROWS - 2, 1},
            {ROWS - 2, COLS - 2},
            {ROWS / 2, 2}
    };

    // Fixed, reachable key position (interior floor, not on the player start,
    // a coin, or the exit).
    private static final int KEY_ROW = ROWS - 2;
    private static final int KEY_COL = COLS / 2;

    // Fixed, reachable exit position (interior floor, not on the player start,
    // a coin, or the key).
    private static final int EXIT_ROW = ROWS / 2;
    private static final int EXIT_COL = COLS - 2;

    /**
     * Builds the default dungeon: a rectangular wall border surrounding an
     * open floor interior, with the player placed at the center floor tile.
     */
    public Dungeon() {
        grid = new TileType[ROWS][COLS];
        coinGrid = new boolean[ROWS][COLS];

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

        // Place coins at the fixed positions, skipping any that would overlap
        // the player's starting tile so the player never spawns on a coin.
        for (int[] pos : COIN_POSITIONS) {
            int row = pos[0];
            int col = pos[1];
            if (grid[row][col] == TileType.FLOOR
                    && !(row == playerRow && col == playerCol)) {
                coinGrid[row][col] = true;
            }
        }

        // Place the single key and the single exit at their fixed tiles.
        keyRow = KEY_ROW;
        keyCol = KEY_COL;
        keyPresent = true;
        exitRow = EXIT_ROW;
        exitCol = EXIT_COL;

        // The game starts with no key, not completed, on turn zero, and zero points.
        hasKey = false;
        completed = false;
        turnCount = 0;
        score = 0;

        // Place the patrolling slime on an open floor tile away from the
        // player's start, the coins, the key, and the exit. Row 1, column 3 is
        // a clear interior floor that does not coincide with any of those.
        slime = new Slime(1, 3, Slime.DIR_RIGHT);

        // Place the chasing ghost on an open floor tile far from both the
        // player's start (center) and the slime. Row 9, column 2 is a clear
        // interior floor that holds no coin and does not coincide with the key,
        // the exit, the player's start, or the slime, giving the ghost room to
        // approach without immediately reaching the player.
        ghost = new Ghost(ROWS - 2, 2);

        // Register both enemies so the game loop can step each on its own
        // cadence. Order is irrelevant since their movement is independent.
        enemies = new java.util.ArrayList<>();
        enemies.add(slime);
        enemies.add(ghost);
    }

    /**
     * Returns the patrolling slime enemy.
     * @return the slime
     */
    public Slime getSlime() {
        return slime;
    }

    /**
     * Returns the chasing ghost enemy.
     * @return the ghost
     */
    public Ghost getGhost() {
        return ghost;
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
     * Attempts to move the player by the given row/column delta. A move is
     * valid only if it shifts the player exactly one cell horizontally or
     * vertically and lands on a walkable tile inside the grid. Diagonal moves,
     * multi-cell moves, zero moves, wall moves, and out-of-bounds moves are all
     * rejected and leave the player position and turn count unchanged.
     * @param dRow the row delta
     * @param dCol the column delta
     * @return true if the player moved, false if the move was rejected
     */
    public boolean movePlayer(int dRow, int dCol) {
        // Once the dungeon is complete, the player can no longer move.
        if (completed) {
            return false;
        }
        // A legal step changes exactly one axis by exactly one cell. This
        // rejects diagonals (both axes change), multi-cell, and zero moves.
        if (Math.abs(dRow) + Math.abs(dCol) != 1) {
            return false;
        }
        int newRow = playerRow + dRow;
        int newCol = playerCol + dCol;
        if (!isWalkable(newRow, newCol)) {
            return false;
        }
        // The exit tile is only enterable once the player holds the key. A
        // locked exit behaves like a wall: the move is rejected with no change
        // to position, turn count, or score.
        boolean targetIsExit = (newRow == exitRow && newCol == exitCol);
        if (targetIsExit && !hasKey) {
            return false;
        }
        playerRow = newRow;
        playerCol = newCol;
        turnCount++;
        // Collect any coin on the tile the player just entered, removing it
        // so it can never award points again.
        if (coinGrid[newRow][newCol]) {
            coinGrid[newRow][newCol] = false;
            score += COIN_VALUE;
        }
        // Collect the key if the player entered its tile, unlocking the exit.
        if (keyPresent && newRow == keyRow && newCol == keyCol) {
            keyPresent = false;
            hasKey = true;
        }
        // Entering the (now unlocked) exit completes the dungeon and awards
        // the completion bonus exactly once.
        if (targetIsExit) {
            completed = true;
            score += COMPLETION_BONUS;
        }
        // Enemies act only in response to a successful player move (rejected
        // moves skip this block entirely). Each enemy steps on its own cadence:
        // an enemy moves when the turn count is a multiple of its interval, so
        // the slime (interval 1) acts every turn while the ghost (interval 2)
        // acts once every two successful moves.
        for (Enemy enemy : enemies) {
            if (turnCount % enemy.getMoveInterval() == 0) {
                enemy.step(this);
            }
        }
        return true;
    }

    /**
     * Returns the number of successful moves the player has made.
     * @return the current turn count
     */
    public int getTurnCount() {
        return turnCount;
    }

    /**
     * Returns the player's current score.
     * @return the score
     */
    public int getScore() {
        return score;
    }

    /**
     * Reports whether an uncollected coin remains on the given tile.
     * @param row the row index
     * @param col the column index
     * @return true if a coin is present at those coordinates
     */
    public boolean hasCoin(int row, int col) {
        if (row < 0 || row >= ROWS || col < 0 || col >= COLS) {
            return false;
        }
        return coinGrid[row][col];
    }

    /**
     * Reports whether the player currently possesses the key.
     * @return true if the key has been collected
     */
    public boolean hasKey() {
        return hasKey;
    }

    /**
     * Reports whether the key still lies uncollected on its tile.
     * @return true if the key is present and not yet collected
     */
    public boolean isKeyPresent() {
        return keyPresent;
    }

    /**
     * Returns the key's fixed row.
     * @return key row index
     */
    public int getKeyRow() {
        return keyRow;
    }

    /**
     * Returns the key's fixed column.
     * @return key column index
     */
    public int getKeyCol() {
        return keyCol;
    }

    /**
     * Returns the exit's fixed row.
     * @return exit row index
     */
    public int getExitRow() {
        return exitRow;
    }

    /**
     * Returns the exit's fixed column.
     * @return exit column index
     */
    public int getExitCol() {
        return exitCol;
    }

    /**
     * Reports whether the dungeon has been completed by reaching the exit.
     * @return true if the dungeon is complete
     */
    public boolean isCompleted() {
        return completed;
    }
}
