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
    private int exitRow;
    private int exitCol;

    // The number of the dungeon floor this model represents (1, 2, or 3).
    // Floor 1 is the original open layout used by the default constructor and
    // the pre-existing tests; floors 2 and 3 add interior walls for increasing
    // difficulty. This value is immutable for the life of a Dungeon instance.
    private final int floorNumber;

    // Whether the player has completed the dungeon by reaching the exit.
    private boolean completed;

    // The player's remaining health points. The player starts at MAX_HEALTH
    // and loses one point each time an enemy makes contact, clamped so it can
    // never drop below zero. Reaching zero ends the run in defeat.
    private int health;

    // Whether the player has been defeated (health reached zero). Once true,
    // neither the player nor the enemies may act any further.
    private boolean defeated;

    // The number of remaining successful turns during which the player is
    // shielded from damage. When the player is hit this is set to
    // PROTECTION_TURNS and then decremented by exactly one at the start of each
    // later successful turn. Rejected (blocked) moves never reach this logic, so
    // they cannot consume or shorten the protection window. While the value is
    // positive, enemy contact is ignored.
    private int protectionTurns;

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

    // The number of health points the player starts with. The HUD renders one
    // heart per point, so this also fixes the maximum number of hearts shown.
    public static final int MAX_HEALTH = 3;

    // The number of successful turns the player is protected from damage
    // immediately after taking a hit. During this window enemy contact is
    // ignored, giving the player a chance to move away.
    public static final int PROTECTION_TURNS = 2;

    // Fixed, reachable coin positions as {row, col} pairs for the first floor.
    // Every coordinate is an interior floor tile well inside the wall border, so
    // all are reachable. None coincides with the key, the exit, or the player's
    // starting tile. These are the positions relied upon by the pre-existing
    // floor-1 tests.
    private static final int[][] COIN_POSITIONS = {
            {1, 1},
            {1, COLS - 2},
            {ROWS - 2, 1},
            {ROWS - 2, COLS - 2},
            {ROWS / 2, 2}
    };

    // The number of distinct dungeon floors a full run must clear.
    public static final int TOTAL_FLOORS = 3;

    // Fixed, reachable key position (interior floor, not on the player start,
    // a coin, or the exit) for the first floor.
    private static final int KEY_ROW = ROWS - 2;
    private static final int KEY_COL = COLS / 2;

    // Fixed, reachable exit position (interior floor, not on the player start,
    // a coin, or the key) for the first floor.
    private static final int EXIT_ROW = ROWS / 2;
    private static final int EXIT_COL = COLS - 2;

    /**
     * Builds the default (first-floor) dungeon: a rectangular wall border
     * surrounding an open floor interior, with the player placed at the center
     * floor tile. This is the exact layout the pre-existing tests rely upon.
     */
    public Dungeon() {
        this(1);
    }

    /**
     * Builds the dungeon for the requested floor number. Floor 1 is the open
     * layout used by the default constructor and the original tests. Floors 2
     * and 3 add scattered interior wall pillars (which never seal off a region,
     * so every special tile stays reachable) together with different key, exit,
     * coin, player, and enemy placements, giving a visibly harder maze as the
     * player descends. The supplied floor number is clamped to the range
     * {@code 1..}{@link #TOTAL_FLOORS}.
     * @param floorNumber the floor to build (1, 2, or 3)
     */
    public Dungeon(int floorNumber) {
        this(floorNumber, MAX_HEALTH);
    }

    /**
     * Builds the dungeon for the requested floor number, starting the player
     * with a given amount of health. This is the constructor the multi-floor
     * session uses to carry the player's remaining health from one floor to the
     * next; the health is clamped into the range {@code 0..}{@link #MAX_HEALTH}
     * and, when it reaches zero, the run starts already defeated. The two-arg
     * form leaves the original one-arg behavior unchanged because it defaults
     * to full health.
     * @param floorNumber the floor to build (1, 2, or 3)
     * @param startingHealth the health the player begins this floor with
     */
    public Dungeon(int floorNumber, int startingHealth) {
        int floor = Math.max(1, Math.min(TOTAL_FLOORS, floorNumber));
        this.floorNumber = floor;
        grid = new TileType[ROWS][COLS];
        coinGrid = new boolean[ROWS][COLS];

        // Start from a fully open interior, then raise the border walls.
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                boolean border = (row == 0 || row == ROWS - 1
                        || col == 0 || col == COLS - 1);
                grid[row][col] = border ? TileType.WALL : TileType.FLOOR;
            }
        }

        // Raise this floor's interior wall pillars. Floor 1 has none, matching
        // the original open layout. Because each pillar is an isolated
        // (non-cutting) cluster inside the open field, the interior always
        // remains fully connected, so the key and exit below are reachable.
        for (int[] wall : interiorWallsFor(floor)) {
            grid[wall[0]][wall[1]] = TileType.WALL;
        }

        // Place the player on an open floor tile near the center.
        int[] start = playerStartFor(floor);
        playerRow = start[0];
        playerCol = start[1];

        // Place coins at this floor's positions, skipping any that would
        // overlap the player's starting tile so the player never spawns on a
        // coin. Coin positions are chosen to avoid walls for every floor.
        for (int[] pos : coinPositionsFor(floor)) {
            int row = pos[0];
            int col = pos[1];
            if (grid[row][col] == TileType.FLOOR
                    && !(row == playerRow && col == playerCol)) {
                coinGrid[row][col] = true;
            }
        }

        // Place the single key and the single exit at this floor's tiles.
        int[] key = keyPosFor(floor);
        keyRow = key[0];
        keyCol = key[1];
        keyPresent = true;
        int[] exit = exitPosFor(floor);
        exitRow = exit[0];
        exitCol = exit[1];

        // The game starts with no key, not completed, on turn zero, and zero points.
        hasKey = false;
        completed = false;
        turnCount = 0;
        score = 0;

        // The game starts at full health, not defeated, and with no active
        // protection. The shield counter is armed to a positive value only once
        // the player is damaged.
        health = Math.max(0, Math.min(MAX_HEALTH, startingHealth));
        defeated = health == 0;
        protectionTurns = 0;

        // Place the patrolling slime on an open floor tile away from the
        // player's start, the coins, the key, and the exit.
        int[] slimePos = slimeStartFor(floor);
        slime = new Slime(slimePos[0], slimePos[1], Slime.DIR_RIGHT);

        // Place the chasing ghost on an open floor tile far from the player's
        // start and the slime, giving it room to approach without immediately
        // reaching the player.
        int[] ghostPos = ghostStartFor(floor);
        ghost = new Ghost(ghostPos[0], ghostPos[1]);

        // Register both enemies so the game loop can step each on its own
        // cadence. Order is irrelevant since their movement is independent.
        enemies = new java.util.ArrayList<>();
        enemies.add(slime);
        enemies.add(ghost);
    }

    /*
     * Per-floor interior wall pillar coordinates as {row, col} pairs. Floor 1
     * returns an empty array (the original open layout). Floors 2 and 3 return
     * progressively larger pillar sets that never form a full cut across the
     * interior, so the field stays connected.
     */
    private static int[][] interiorWallsFor(int floor) {
        if (floor == 1) {
            return new int[][] {};
        }
        if (floor == 2) {
            return new int[][] {
                    {2, 2}, {2, 3},
                    {3, 11}, {4, 11},
                    {7, 4}, {7, 5},
                    {8, 10}
            };
        }
        // floor == 3: more pillars than floor 2 for greater difficulty.
        return new int[][] {
                {2, 2}, {2, 3}, {2, 4},
                {3, 8}, {4, 8},
                {5, 10},
                {6, 3}, {6, 4},
                {7, 11}, {8, 11}, {8, 12},
                {2, 11}, {2, 12},
                {9, 5}
        };
    }

    /*
     * Per-floor player starting tile as {row, col}. The player keeps the
     * central start on every floor.
     */
    private static int[] playerStartFor(int floor) {
        return new int[] {ROWS / 2, COLS / 2};
    }

    /*
     * Per-floor coin positions as {row, col} pairs, chosen to sit on open floor
     * tiles for the given layout and away from the start, key, and exit.
     */
    private static int[][] coinPositionsFor(int floor) {
        if (floor == 1) {
            return COIN_POSITIONS;
        }
        if (floor == 2) {
            return new int[][] {
                    {1, 1}, {1, 13}, {9, 1}, {5, 2}, {1, 5}
            };
        }
        // floor == 3
        return new int[][] {
                {1, 1}, {1, 7}, {5, 2}, {5, 13}, {9, 13}
        };
    }

    /*
     * Per-floor key position as {row, col}.
     */
    private static int[] keyPosFor(int floor) {
        if (floor == 1) {
            return new int[] {KEY_ROW, KEY_COL};
        }
        if (floor == 2) {
            return new int[] {1, 7};
        }
        // floor == 3
        return new int[] {1, 13};
    }

    /*
     * Per-floor exit position as {row, col}.
     */
    private static int[] exitPosFor(int floor) {
        if (floor == 1) {
            return new int[] {EXIT_ROW, EXIT_COL};
        }
        if (floor == 2) {
            return new int[] {9, 13};
        }
        // floor == 3
        return new int[] {9, 1};
    }

    /*
     * Per-floor slime starting tile as {row, col}.
     */
    private static int[] slimeStartFor(int floor) {
        if (floor == 1) {
            return new int[] {1, 3};
        }
        if (floor == 2) {
            return new int[] {1, 9};
        }
        // floor == 3
        return new int[] {1, 5};
    }

    /*
     * Per-floor ghost starting tile as {row, col}.
     */
    private static int[] ghostStartFor(int floor) {
        if (floor == 1) {
            return new int[] {ROWS - 2, 2};
        }
        if (floor == 2) {
            return new int[] {9, 5};
        }
        // floor == 3
        return new int[] {9, 9};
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
     * Returns the number of the floor this dungeon represents.
     * @return the floor number (1, 2, or 3)
     */
    public int getFloorNumber() {
        return floorNumber;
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
        // Once the dungeon is complete OR the player is defeated, the run is
        // over: no further movement is allowed and nothing else changes.
        if (completed || defeated) {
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
        // Contact damage (1): check whether the player has stepped onto a tile
        // that is already occupied by an enemy. Rejected moves never reach
        // this code, so blocked movement cannot advance or erode the shield.
        boolean damagedThisTurn = tryApplyContactDamage();
        // Enemies act only in response to a successful player move, and only
        // while the player has not just been defeated. Each enemy steps on its
        // own cadence: an enemy moves when the turn count is a multiple of its
        // interval, so the slime (interval 1) acts every turn while the ghost
        // (interval 2) acts once every two successful moves.
        if (!defeated) {
            for (Enemy enemy : enemies) {
                if (turnCount % enemy.getMoveInterval() == 0) {
                    enemy.step(this);
                }
            }
            // Contact damage (2): after enemies move, check again for overlap.
            // At most one damage event may occur per successful turn, so this
            // second check only fires when the first one did not already land.
            if (!damagedThisTurn) {
                damagedThisTurn = tryApplyContactDamage();
            }
        }
        // Entering the (now unlocked) exit completes the dungeon and awards
        // the completion bonus, but only if the player survived this turn.
        // Defeat takes priority over completion: on a losing turn reaching the
        // exit does not finish the run and no bonus is added.
        if (targetIsExit && !defeated) {
            completed = true;
            score += COMPLETION_BONUS;
        }
        // Advance the shield clock by exactly one successful turn. The turn on
        // which the player was hit does not consume the window it just opened,
        // and a rejected (blocked) move never reaches this line, so blocked
        // movement cannot shorten the protection period.
        if (protectionTurns > 0 && !damagedThisTurn) {
            protectionTurns--;
        }
        return true;
    }

    /*
     * Inspects every enemy for a tile-level collision with the player and, if
     * exactly one is found and the player is not currently shielded, applies
     * one point of damage, arms the post-hit protection window, and (if
     * health hits zero) marks the run as defeated. Returns true when damage
     * was applied this call, false when the player is shielded or no enemy is
     * on the player's tile.
     */
    private boolean tryApplyContactDamage() {
        // The shield suppresses contact for a fixed number of successful
        // turns immediately after the previous hit, and blocks re-entry while
        // the player is standing on an enemy's tile for several turns in a row.
        if (isShielded()) {
            return false;
        }
        for (Enemy enemy : enemies) {
            if (enemy.getRow() == playerRow && enemy.getCol() == playerCol) {
                applyDamage();
                return true;
            }
        }
        return false;
    }

    /*
     * Removes one health point (clamped at zero), arms the protection window,
     * and records defeat the moment health runs out. Never drops health
     * below zero, and once defeated the flag stays set for the rest of the run.
     */
    private void applyDamage() {
        health = Math.max(0, health - 1);
        protectionTurns = PROTECTION_TURNS;
        if (health == 0) {
            defeated = true;
        }
    }

    /*
     * Reports whether the player is currently inside the post-hit protection
     * window. The shield simply counts down one per successful turn (never on a
     * blocked move), so contact is ignored while any turns remain.
     */
    private boolean isShielded() {
        return protectionTurns > 0;
    }

    /**
     * Returns the player's remaining health points. The value is always in
     * the range {@code 0} to {@link #MAX_HEALTH} and reaches zero exactly when
     * the player is defeated.
     * @return the current health
     */
    public int getHealth() {
        return health;
    }

    /**
     * Reports whether the player has been defeated (health reached zero).
     * When true, further player moves are rejected and enemies no longer act.
     * @return true if the player has lost the run
     */
    public boolean isDefeated() {
        return defeated;
    }

    /**
     * Reports whether the player is currently inside the short protection
     * window granted after taking damage. While shielded, contact with an
     * enemy does not reduce health.
     * @return true if the player is temporarily protected from damage
     */
    public boolean isProtected() {
        return isShielded();
    }

    /*
     * Forces the player's health to a given value. This is a test-only seam:
     * it lets the health/defeat tests start from a specific amount without
     * choreographing many real hits, and it clears any active protection so a
     * freshly placed enemy contact is guaranteed to register. It changes no
     * gameplay behavior because the game itself never calls it.
     */
    void setHealthForTesting(int value) {
        this.health = Math.max(0, Math.min(MAX_HEALTH, value));
        this.protectionTurns = 0;
        this.defeated = this.health == 0;
    }

    /*
     * Places the player at a given tile. This is a test-only seam: it lets the
     * health/defeat tests start from a precise position without walking a
     * multi-tile route past enemies. It leaves the turn count and protection
     * window untouched, so blocked/protection timing can be checked exactly. It
     * changes no gameplay behavior because the game itself never calls it.
     */
    void setPlayerForTesting(int row, int col) {
        this.playerRow = row;
        this.playerCol = col;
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
