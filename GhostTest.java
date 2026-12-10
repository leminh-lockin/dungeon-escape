import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * GhostTest class
 * JUnit 5 (Jupiter) tests for the chasing {@link Ghost} enemy and its
 * integration with the {@link Dungeon}. Movement rules are exercised directly
 * on a freshly constructed {@code Ghost} (so its start tile is fully
 * controlled), while the every-other-turn cadence is checked through the real
 * {@link Dungeon#movePlayer(int, int)} API. The tests touch only the pure
 * game-logic model; no Swing window is created and no private state is reached.
 *
 * <p>Reference layout (matches {@code Dungeon}): the grid is 11 rows by 15
 * columns with a wall border; the player starts at {@code (5, 7)}, the slime at
 * {@code (1, 3)}, and the ghost at {@code (9, 2)}.
 *
 * @author Le Minh Loc
 * @version December 9, 2026
 */
public class GhostTest {

    /** Manhattan distance helper mirroring the ghost's own metric. */
    private static int dist(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2);
    }

    /** Case 1: a fresh dungeon places the ghost away from the player and slime. */
    @Test
    public void ghostStartsAwayFromPlayerAndSlime() {
        Dungeon d = new Dungeon();
        Ghost ghost = d.getGhost();

        // Not on the player.
        assertFalse(ghost.getRow() == d.getPlayerRow()
                && ghost.getCol() == d.getPlayerCol(),
                "ghost must not start on the player's tile");
        // Not on the slime.
        assertFalse(ghost.getRow() == d.getSlime().getRow()
                        && ghost.getCol() == d.getSlime().getCol(),
                "ghost must not start on the slime's tile");
        // On a walkable interior tile.
        assertTrue(d.isWalkable(ghost.getRow(), ghost.getCol()),
                "ghost must start on a walkable tile");
    }

    /** Case 2: a chase step strictly reduces the ghost's distance to the player. */
    @Test
    public void chaseStepReducesManhattanDistance() {
        Dungeon d = new Dungeon();
        // Player sits at (5, 7). Build a ghost a few tiles away.
        Ghost ghost = new Ghost(5, 3);
        int before = dist(ghost.getRow(), ghost.getCol(),
                d.getPlayerRow(), d.getPlayerCol());

        ghost.step(d);

        int after = dist(ghost.getRow(), ghost.getCol(),
                d.getPlayerRow(), d.getPlayerCol());
        assertTrue(after < before,
                "a chase step should reduce the Manhattan distance to the player");
    }

    /** Case 3: the ghost moves orthogonally, one tile at a time (never diagonally). */
    @Test
    public void ghostMovesOrthogonallyByOneTile() {
        Dungeon d = new Dungeon();
        Ghost ghost = new Ghost(5, 3);
        int startRow = ghost.getRow();
        int startCol = ghost.getCol();

        ghost.step(d);

        int dRow = Math.abs(ghost.getRow() - startRow);
        int dCol = Math.abs(ghost.getCol() - startCol);
        assertEquals(1, dRow + dCol,
                "the ghost must change exactly one axis by exactly one cell");
    }

    /** Case 4: when several neighbors tie, the ghost prefers up over right. */
    @Test
    public void tieBreakPrefersUpOverRight() {
        Dungeon d = new Dungeon();
        // Drive the player up to (3, 7). The dungeon's own ghost is irrelevant
        // here because we test a separately constructed instance.
        assertTrue(d.movePlayer(-1, 0));
        assertTrue(d.movePlayer(-1, 0));
        assertEquals(3, d.getPlayerRow());
        assertEquals(7, d.getPlayerCol());

        // From (5, 5): both up (4, 5) and right (5, 6) reduce the distance and
        // tie; the fixed order must pick up.
        Ghost ghost = new Ghost(5, 5);
        ghost.step(d);
        assertEquals(4, ghost.getRow(), "tie should be broken toward the up direction");
        assertEquals(5, ghost.getCol(), "column must be unchanged when moving up");
    }

    /** Case 5: when several neighbors tie, the ghost prefers down over left. */
    @Test
    public void tieBreakPrefersDownOverLeft() {
        Dungeon d = new Dungeon();
        // Drive the player to (7, 3): down twice, then left four times.
        assertTrue(d.movePlayer(1, 0));
        assertTrue(d.movePlayer(1, 0));
        assertTrue(d.movePlayer(0, -1));
        assertTrue(d.movePlayer(0, -1));
        assertTrue(d.movePlayer(0, -1));
        assertTrue(d.movePlayer(0, -1));
        assertEquals(7, d.getPlayerRow());
        assertEquals(3, d.getPlayerCol());

        // From (5, 5): down (6, 5) and left (5, 4) both tie; the order picks down.
        Ghost ghost = new Ghost(5, 5);
        ghost.step(d);
        assertEquals(6, ghost.getRow(), "tie should be broken toward the down direction");
        assertEquals(5, ghost.getCol(), "column must be unchanged when moving down");
    }

    /** Case 6: the ghost stays put when no legal neighbor reduces the distance. */
    @Test
    public void ghostStaysWhenNoMoveReducesDistance() {
        Dungeon d = new Dungeon();
        // The only interior situation where no orthogonal neighbor can strictly
        // reduce the (Manhattan) distance is when the ghost is already standing
        // on the player's tile, so the current distance is zero. Every neighbor
        // would move it away, so it must remain stationary.
        Ghost ghost = new Ghost(d.getPlayerRow(), d.getPlayerCol());
        int startRow = ghost.getRow();
        int startCol = ghost.getCol();

        ghost.step(d);

        assertEquals(startRow, ghost.getRow(), "ghost must not move when no step helps");
        assertEquals(startCol, ghost.getCol(), "ghost must not move when no step helps");
    }

    /** Case 7: the ghost never walks into a wall or off the grid. */
    @Test
    public void ghostNeverMovesIntoWallOrOffGrid() {
        Dungeon d = new Dungeon();
        // Park the ghost in the bottom-right interior corner (9, 13) and put the
        // player at the center; run several steps and assert every position is
        // in-bounds and walkable.
        Ghost ghost = new Ghost(d.getRows() - 2, d.getCols() - 2);
        for (int i = 0; i < 6; i++) {
            ghost.step(d);
            int r = ghost.getRow();
            int c = ghost.getCol();
            assertTrue(r >= 0 && r < d.getRows() && c >= 0 && c < d.getCols(),
                    "ghost position must stay inside the grid");
            assertTrue(d.isWalkable(r, c), "ghost position must stay on a floor tile");
        }
    }

    /** Case 8: through the Dungeon, the ghost acts only every second successful move. */
    @Test
    public void dungeonMovesGhostOnceEveryTwoSuccessfulPlayerTurns() {
        Dungeon d = new Dungeon();
        int startRow = d.getGhost().getRow();
        int startCol = d.getGhost().getCol();

        // First successful move (turn 1): the ghost must not have acted.
        assertTrue(d.movePlayer(-1, 0), "first move should succeed");
        assertEquals(startRow, d.getGhost().getRow(), "ghost should not move on turn 1");
        assertEquals(startCol, d.getGhost().getCol(), "ghost should not move on turn 1");

        // Second successful move (turn 2): the ghost must now act toward (4, 7).
        assertTrue(d.movePlayer(-1, 0), "second move should succeed");
        boolean ghostMoved = d.getGhost().getRow() != startRow
                || d.getGhost().getCol() != startCol;
        assertTrue(ghostMoved, "ghost should move on turn 2");
    }

    /** Case 9: a rejected player move never lets the ghost act. */
    @Test
    public void ghostDoesNotMoveAfterRejectedPlayerMove() {
        Dungeon d = new Dungeon();
        int startRow = d.getGhost().getRow();
        int startCol = d.getGhost().getCol();

        // Two successful moves bring the ghost to act once and change position.
        assertTrue(d.movePlayer(-1, 0));
        assertTrue(d.movePlayer(-1, 0));
        int rowAfterValid = d.getGhost().getRow();
        int colAfterValid = d.getGhost().getCol();
        assertFalse(rowAfterValid == startRow && colAfterValid == startCol,
                "precondition: the ghost should have moved by now");

        // A blocked move (turn count unchanged) must leave the ghost stationary.
        assertFalse(d.movePlayer(0, 0), "a zero move must be rejected");
        assertEquals(rowAfterValid, d.getGhost().getRow(),
                "ghost must not move after a rejected player move");
        assertEquals(colAfterValid, d.getGhost().getCol(),
                "ghost must not move after a rejected player move");
    }
}
