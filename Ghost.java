/**
 * Ghost class
 * A dungeon enemy that chases the player. Each time it acts it examines its
 * four orthogonal neighbors and moves onto the one that strictly reduces its
 * Manhattan distance to the player. When several neighbors tie for the best
 * reduction, it picks the first in a fixed direction order, so its choice is
 * deterministic. If no legal neighbor reduces the distance, the ghost stays
 * put. It never moves diagonally, through walls, or off the grid, and it
 * neither deals damage nor has health (out of scope for this class).
 *
 * <p>Unlike the patrolling {@link Slime}, the ghost moves on a slower cadence:
 * it acts only once every two successful player turns, expressed through its
 * {@link #getMoveInterval() move interval}. The Dungeon enforces that cadence,
 * so this class only defines a single step.
 *
 * <p>This class contains no Swing/AWT dependencies so that its movement rules
 * can be reasoned about and tested separately from rendering.
 *
 * @author Le Minh Loc
 * @version December 9, 2026
 */
public class Ghost implements Enemy {

    /** Number of successful player turns between each ghost move. */
    public static final int MOVE_INTERVAL = 2;

    // Candidate neighbor deltas, explored in this fixed order. The order both
    // defines the legal orthogonal moves (no diagonals) and breaks ties
    // deterministically: earlier directions win when distances are equal.
    private static final int[] DELTA_ROW = {-1, 1, 0, 0};   // up, down, left, right
    private static final int[] DELTA_COL = {0, 0, -1, 1};

    // The ghost's position in grid coordinates.
    private int row;
    private int col;

    /**
     * Creates a ghost at the given tile.
     * @param row the starting row
     * @param col the starting column
     */
    public Ghost(int row, int col) {
        this.row = row;
        this.col = col;
    }

    /**
     * Advances the ghost one chase step toward the player. It scores each of
     * the four orthogonal neighbors by the Manhattan distance from that tile to
     * the player, ignoring any neighbor that is a wall or off-grid. The ghost
     * then moves onto the neighbor with the smallest distance, provided that
     * distance is strictly less than its current one; ties are resolved by the
     * fixed direction order. If no legal neighbor reduces the distance, the
     * ghost does not move.
     * @param dungeon the dungeon providing walkability and the player position
     */
    @Override
    public void step(Dungeon dungeon) {
        int playerRow = dungeon.getPlayerRow();
        int playerCol = dungeon.getPlayerCol();
        int currentDistance = manhattan(row, col, playerRow, playerCol);

        int bestRow = row;
        int bestCol = col;
        int bestDistance = currentDistance;

        for (int i = 0; i < DELTA_ROW.length; i++) {
            int candidateRow = row + DELTA_ROW[i];
            int candidateCol = col + DELTA_COL[i];
            if (!dungeon.isWalkable(candidateRow, candidateCol)) {
                continue;
            }
            int distance = manhattan(candidateRow, candidateCol, playerRow, playerCol);
            // Strictly-less comparison keeps the first direction in the fixed
            // order on ties, so the move is deterministic.
            if (distance < bestDistance) {
                bestDistance = distance;
                bestRow = candidateRow;
                bestCol = candidateCol;
            }
        }

        row = bestRow;
        col = bestCol;
    }

    /*
     * Returns the Manhattan (grid) distance between two tiles.
     */
    private static int manhattan(int rowA, int colA, int rowB, int colB) {
        return Math.abs(rowA - rowB) + Math.abs(colA - colB);
    }

    @Override
    public int getRow() {
        return row;
    }

    @Override
    public int getCol() {
        return col;
    }

    @Override
    public int getMoveInterval() {
        return MOVE_INTERVAL;
    }

    /*
     * Relocates the ghost to the given tile. This is a test-only seam: it lets
     * the health/contact tests place the enemy at a precise position without
     * relying on its chase schedule. It changes no gameplay behavior because
     * the game itself never calls it.
     */
    void setTileForTesting(int row, int col) {
        this.row = row;
        this.col = col;
    }
}
