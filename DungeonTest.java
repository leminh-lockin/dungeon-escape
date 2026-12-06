import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * DungeonTest class
 * JUnit 5 (Jupiter) tests for the Dungeon movement model. Every test builds
 * its own fresh Dungeon instance so the cases stay independent, and the tests
 * only touch the pure game-logic API (no Swing window is created).
 *
 * <p>Reference behavior under test, as implemented in Dungeon:
 * <ul>
 *   <li>The grid is {@code ROWS x COLS} with a wall border around a floor
 *       interior.</li>
 *   <li>The player starts at {@code (ROWS / 2, COLS / 2)} on a floor tile with
 *       a turn count of zero.</li>
 *   <li>{@code movePlayer(dRow, dCol)} succeeds only when exactly one axis
 *       changes by one cell and the target is a walkable, in-bounds floor; any
 *       diagonal, zero, multi-cell, wall, or off-grid move is rejected with no
 *       state change.</li>
 * </ul>
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
public class DungeonTest {

    /** Number of legal steps needed to reach the top interior row from the center. */
    private static int stepsToTopRow(Dungeon d) {
        return d.getPlayerRow() - 1;
    }

    /**
     * Drives the player straight up to the topmost walkable row (the interior
     * row directly below the wall border). Each step is a real, successful move.
     */
    private static void movePlayerToTopInteriorRow(Dungeon d) {
        int needed = stepsToTopRow(d);
        for (int i = 0; i < needed; i++) {
            assertTrue(d.movePlayer(-1, 0), "setup: upward step " + i + " should succeed");
        }
        assertEquals(1, d.getPlayerRow(), "setup: player should rest on the top interior row");
    }

    /** Case 1: moving up decreases the player's row by one. */
    @Test
    public void movingUpDecreasesPlayerRow() {
        Dungeon d = new Dungeon();
        int startRow = d.getPlayerRow();
        int startCol = d.getPlayerCol();

        boolean moved = d.movePlayer(-1, 0);

        assertTrue(moved, "moving up onto floor should succeed");
        assertEquals(startRow - 1, d.getPlayerRow(), "row should decrease by one");
        assertEquals(startCol, d.getPlayerCol(), "column should be unchanged when moving up");
    }

    /** Case 2: moving right increases the player's column by one. */
    @Test
    public void movingRightIncreasesPlayerCol() {
        Dungeon d = new Dungeon();
        int startRow = d.getPlayerRow();
        int startCol = d.getPlayerCol();

        boolean moved = d.movePlayer(0, 1);

        assertTrue(moved, "moving right onto floor should succeed");
        assertEquals(startRow, d.getPlayerRow(), "row should be unchanged when moving right");
        assertEquals(startCol + 1, d.getPlayerCol(), "column should increase by one");
    }

    /** Case 3: moving into a wall leaves the player position unchanged. */
    @Test
    public void movingIntoWallIsRejectedAndLeavesPositionUnchanged() {
        Dungeon d = new Dungeon();
        // Position the player on the top interior row so the cell above is the
        // wall border (a single upward step would target a non-walkable tile).
        movePlayerToTopInteriorRow(d);

        int rowBefore = d.getPlayerRow();
        int colBefore = d.getPlayerCol();
        assertEquals(TileType.WALL, d.tileAt(rowBefore - 1, colBefore),
                "the tile above the top interior row must be a wall for this test");

        boolean moved = d.movePlayer(-1, 0);

        assertFalse(moved, "stepping into a wall must be rejected");
        assertEquals(rowBefore, d.getPlayerRow(), "row must not change on a blocked move");
        assertEquals(colBefore, d.getPlayerCol(), "column must not change on a blocked move");
    }

    /**
     * Case 4: out-of-bounds movement is rejected.
     *
     * <p>The outer ring of the dungeon is wall, so from any reachable floor
     * tile a single orthogonal step always lands on an in-bounds coordinate;
     * the player is physically unable to leave the grid. This test asserts that
     * invariant directly: after driving the player to a border and repeatedly
     * attempting to step off the board, the player stays inside
     * {@code [0, ROWS) x [0, COLS)}. It also verifies the model's off-grid
     * contract that out-of-bounds coordinates are never walkable.
     */
    @Test
    public void outOfBoundsMovementIsRejected() {
        Dungeon d = new Dungeon();

        // Walk to the very top of the playable area, then hammer the wall/border.
        movePlayerToTopInteriorRow(d);
        for (int attempt = 0; attempt < 3; attempt++) {
            boolean moved = d.movePlayer(-1, 0);
            assertFalse(moved, "an upward step that would leave the board must be rejected");
            // The player must never be placed on an out-of-grid index.
            assertTrue(d.getPlayerRow() >= 0 && d.getPlayerRow() < d.getRows(),
                    "player row must remain within the grid");
            assertTrue(d.getPlayerCol() >= 0 && d.getPlayerCol() < d.getCols(),
                    "player column must remain within the grid");
        }

        // The model treats off-grid coordinates as non-walkable ...
        assertFalse(d.isWalkable(-1, 0), "row -1 is out of bounds and not walkable");
        assertFalse(d.isWalkable(0, -1), "column -1 is out of bounds and not walkable");
        assertFalse(d.isWalkable(d.getRows(), 0), "row == ROWS is out of bounds and not walkable");
        assertFalse(d.isWalkable(0, d.getCols()), "column == COLS is out of bounds and not walkable");
        // ... and rejects queries for them outright.
        assertThrows(IndexOutOfBoundsException.class, () -> d.tileAt(-1, 0),
                "tileAt must reject an out-of-bounds coordinate");
    }

    /** Case 5: diagonal movement (both axes change) is rejected. */
    @Test
    public void diagonalMovementIsRejected() {
        Dungeon d = new Dungeon();
        int rowBefore = d.getPlayerRow();
        int colBefore = d.getPlayerCol();

        boolean moved = d.movePlayer(1, 1);

        assertFalse(moved, "a diagonal move must be rejected");
        assertEquals(rowBefore, d.getPlayerRow(), "row must not change on a rejected diagonal");
        assertEquals(colBefore, d.getPlayerCol(), "column must not change on a rejected diagonal");
    }

    /** Case 6: movement spanning multiple tiles is rejected. */
    @Test
    public void multiTileMovementIsRejected() {
        Dungeon d = new Dungeon();
        int startRow = d.getPlayerRow();
        int startCol = d.getPlayerCol();
        // Target the cell two tiles to the right: it is a valid in-bounds floor
        // tile, so this isolates the "more than one tile" rule from any bounds
        // or wall concerns.
        assertTrue(d.isWalkable(startRow, startCol + 2),
                "precondition: the two-tiles-right target is normally walkable");

        boolean moved = d.movePlayer(0, 2);

        assertFalse(moved, "a two-tile move must be rejected even when the target is floor");
        assertEquals(startRow, d.getPlayerRow(), "row must be unchanged after a rejected multi-tile move");
        assertEquals(startCol, d.getPlayerCol(), "column must be unchanged after a rejected multi-tile move");
    }

    /** Case 7: a successful movement increases the turn counter by one. */
    @Test
    public void successfulMovementIncrementsTurnCounter() {
        Dungeon d = new Dungeon();
        assertEquals(0, d.getTurnCount(), "a fresh dungeon starts on turn zero");

        boolean moved = d.movePlayer(-1, 0);

        assertTrue(moved, "the setup move should succeed");
        assertEquals(1, d.getTurnCount(), "a successful move should raise the turn count by one");

        d.movePlayer(0, 1);
        assertEquals(2, d.getTurnCount(), "a second successful move should raise the count again");
    }

    /** Case 8: a blocked movement does not increase the turn counter. */
    @Test
    public void blockedMovementDoesNotIncrementTurnCounter() {
        Dungeon d = new Dungeon();
        // Move up to the top interior row so the next upward step is blocked by
        // the wall border. Record the turn count accrued by the legal steps.
        movePlayerToTopInteriorRow(d);
        int turnsBefore = d.getTurnCount();

        boolean moved = d.movePlayer(-1, 0);

        assertFalse(moved, "the wall step should be blocked");
        assertEquals(turnsBefore, d.getTurnCount(),
                "a blocked move must not change the turn counter");
    }
}
