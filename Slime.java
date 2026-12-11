/**
 * Slime class
 * A simple dungeon enemy that patrols back and forth along a single row,
 * moving exactly one tile horizontally per turn. The slime owns only its own
 * position and facing; it reads the dungeon's walkability to decide when to
 * reverse direction. It never moves diagonally, through walls, or off the grid,
 * and it does not deal damage or have health (those features are out of scope
 * for this class).
 *
 * <p>This class contains no Swing/AWT dependencies so that its movement rules
 * can be reasoned about and tested separately from rendering.
 *
 * @author Le Minh Loc
 * @version December 9, 2026
 */
public class Slime implements Enemy {

    /** Horizontal movement step to the right. */
    public static final int DIR_RIGHT = 1;

    /** Horizontal movement step to the left. */
    public static final int DIR_LEFT = -1;

    // The slime's position in grid coordinates.
    private int row;
    private int col;

    // The current horizontal facing as a column delta (DIR_RIGHT or DIR_LEFT).
    private int direction;

    /**
     * Creates a slime at the given tile, facing the given horizontal direction.
     * @param row the starting row
     * @param col the starting column
     * @param direction the initial facing, either {@link #DIR_RIGHT} or {@link #DIR_LEFT}
     */
    public Slime(int row, int col, int direction) {
        this.row = row;
        this.col = col;
        this.direction = (direction == DIR_LEFT) ? DIR_LEFT : DIR_RIGHT;
    }

    /**
     * Advances the slime by one patrol step. It tries the tile directly ahead
     * in its current direction. If that tile is blocked (a wall or off-grid),
     * it reverses and tries the tile behind it; if that is also blocked, it
     * stays put. The slime only ever changes its column, never its row, so it
     * cannot move diagonally or vertically.
     * @param dungeon the dungeon whose walkability determines where the slime may move
     */
    public void step(Dungeon dungeon) {
        // Try moving forward first.
        int forwardCol = col + direction;
        if (dungeon.isWalkable(row, forwardCol)) {
            col = forwardCol;
            return;
        }
        // Forward is blocked: reverse and try the opposite direction once.
        direction = -direction;
        int backwardCol = col + direction;
        if (dungeon.isWalkable(row, backwardCol)) {
            col = backwardCol;
        }
        // If both directions are blocked, the slime remains stationary and
        // keeps its reversed facing for the next attempt.
    }

    /**
     * Returns the slime's current row.
     * @return row index
     */
    public int getRow() {
        return row;
    }

    /**
     * Returns the slime's current column.
     * @return column index
     */
    public int getCol() {
        return col;
    }

    /**
     * Returns the slime's current horizontal facing.
     * @return {@link #DIR_RIGHT} or {@link #DIR_LEFT}
     */
    public int getDirection() {
        return direction;
    }

    /*
     * Relocates the slime to the given tile. This is a test-only seam: it lets
     * the health/contact tests place the enemy at a precise position without
     * relying on its patrol schedule. It changes no gameplay behavior because
     * the game itself never calls it.
     */
    void setTileForTesting(int row, int col) {
        this.row = row;
        this.col = col;
    }

    /*
     * Sets the slime's horizontal facing. This is a test-only seam used to
     * place the patrolling enemy so it steps onto the player on a predictable
     * turn. It changes no gameplay behavior because the game never calls it.
     */
    void setDirectionForTesting(int direction) {
        this.direction = (direction == DIR_LEFT) ? DIR_LEFT : DIR_RIGHT;
    }

    /**
     * Returns the slime's move interval. The patrolling slime acts after every
     * successful player move, so its interval is one.
     * @return {@code 1}
     */
    @Override
    public int getMoveInterval() {
        return 1;
    }
}
