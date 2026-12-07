import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * ExitTest class
 * JUnit 5 (Jupiter) tests for the key-collection and locked-exit behavior of
 * the {@link Dungeon} model. Every test builds a fresh {@code Dungeon} so the
 * cases stay independent, and the player is driven only through the public
 * movement API along real, reachable, coin-free paths. Results are observed
 * through the public accessors. No reflection is used and no Swing window is
 * created.
 *
 * <p>Layout reference (matches {@code Dungeon}): the grid is 11 rows by 15
 * columns with a wall border; the player starts at {@code (5, 7)}; the single
 * key sits at {@code (9, 7)}; the single exit sits at {@code (5, 13)}. Coins
 * occupy {@code (1, 1)}, {@code (1, 13)}, {@code (9, 1)}, {@code (9, 13)} and
 * {@code (5, 2)}, none of which lie on the paths used here.
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
public class ExitTest {

    /** Fixed key coordinates, matching the model. */
    private static final int KEY_ROW = 9;
    private static final int KEY_COL = 7;

    /** Fixed exit coordinates, matching the model. */
    private static final int EXIT_ROW = 5;
    private static final int EXIT_COL = 13;

    /**
     * Walks the player from its current tile to {@code (targetRow, targetCol)}
     * one orthogonal step at a time (vertical first, then horizontal), asserting
     * that every step succeeds. The routes used in these tests are coin-free, so
     * this helper never changes the score.
     */
    private static void walkTo(Dungeon d, int targetRow, int targetCol) {
        while (d.getPlayerRow() != targetRow) {
            int step = Integer.signum(targetRow - d.getPlayerRow());
            assertTrue(d.movePlayer(step, 0),
                    "setup: vertical step toward (" + targetRow + ", " + targetCol + ")");
        }
        while (d.getPlayerCol() != targetCol) {
            int step = Integer.signum(targetCol - d.getPlayerCol());
            assertTrue(d.movePlayer(0, step),
                    "setup: horizontal step toward (" + targetRow + ", " + targetCol + ")");
        }
    }

    /** Drives the player straight onto the key tile, collecting the key. */
    private static void collectKey(Dungeon d) {
        walkTo(d, KEY_ROW, KEY_COL);
        assertEquals(KEY_ROW, d.getPlayerRow(), "setup: player should be on the key tile");
        assertEquals(KEY_COL, d.getPlayerCol(), "setup: player should be on the key tile");
    }

    /**
     * Drives the player to the tile directly left of the exit, {@code (5, 12)},
     * so the next rightward step targets the exit itself.
     */
    private static void moveToTileLeftOfExit(Dungeon d) {
        walkTo(d, EXIT_ROW, EXIT_COL - 1);
        assertEquals(EXIT_ROW, d.getPlayerRow(), "setup: player beside the exit (row)");
        assertEquals(EXIT_COL - 1, d.getPlayerCol(), "setup: player beside the exit (col)");
    }

    /** Case 1: a brand-new dungeon starts with the key unheld. */
    @Test
    public void newGameStartsWithoutKey() {
        Dungeon d = new Dungeon();

        assertFalse(d.hasKey(), "the player should start without the key");
        assertTrue(d.isKeyPresent(), "the key should still be on the map at the start");
    }

    /** Case 2: entering the locked exit (no key) is rejected. */
    @Test
    public void enteringLockedExitIsRejected() {
        Dungeon d = new Dungeon();
        assertFalse(d.hasKey(), "precondition: the exit is still locked");

        moveToTileLeftOfExit(d);

        assertFalse(d.movePlayer(0, 1),
                "stepping into the locked exit must be rejected");
        assertEquals(EXIT_COL - 1, d.getPlayerCol(),
                "the player must not move onto a locked exit");
    }

    /** Case 3: a rejected attempt on the locked exit does not advance the turns. */
    @Test
    public void attemptingLockedExitDoesNotAdvanceTurnCounter() {
        Dungeon d = new Dungeon();
        assertFalse(d.hasKey(), "precondition: the exit is still locked");

        moveToTileLeftOfExit(d);
        int turnsBefore = d.getTurnCount();

        assertFalse(d.movePlayer(0, 1), "the locked-exit step should be rejected");

        assertEquals(turnsBefore, d.getTurnCount(),
                "a blocked locked-exit move must not change the turn counter");
    }

    /** Case 4: stepping onto the key tile gives the player the key. */
    @Test
    public void collectingKeyChangesKeyPossession() {
        Dungeon d = new Dungeon();
        assertFalse(d.hasKey(), "precondition: the player does not yet hold the key");

        collectKey(d);

        assertTrue(d.hasKey(), "collecting the key should give the player possession of it");
    }

    /** Case 5: once collected, the key is removed from the dungeon. */
    @Test
    public void collectedKeyIsRemoved() {
        Dungeon d = new Dungeon();
        assertTrue(d.isKeyPresent(), "precondition: the key is on the map at the start");

        collectKey(d);

        assertFalse(d.isKeyPresent(), "the key should be removed after it is collected");
    }

    /**
     * Case 6: after the key is collected, the exit tile is no longer blocked, so
     * entering it is allowed (the move is not rejected).
     */
    @Test
    public void collectingKeyUnlocksTheExit() {
        Dungeon d = new Dungeon();
        assertFalse(d.hasKey(), "precondition: the exit begins locked");

        collectKey(d);
        assertTrue(d.hasKey(), "setup: the key is now held");

        moveToTileLeftOfExit(d);

        assertTrue(d.movePlayer(0, 1),
                "the exit should be passable once the player holds the key");
    }

    /** Case 7: entering the unlocked exit completes the dungeon. */
    @Test
    public void enteringUnlockedExitCompletesDungeon() {
        Dungeon d = new Dungeon();
        assertFalse(d.isCompleted(), "precondition: the dungeon is not yet complete");

        collectKey(d);
        moveToTileLeftOfExit(d);

        assertTrue(d.movePlayer(0, 1), "setup: the unlocked exit step should succeed");

        assertTrue(d.isCompleted(), "reaching the exit should complete the dungeon");
        assertEquals(EXIT_ROW, d.getPlayerRow(), "the player should rest on the exit tile");
        assertEquals(EXIT_COL, d.getPlayerCol(), "the player should rest on the exit tile");
    }

    /** Case 8: completing the dungeon awards exactly the completion bonus. */
    @Test
    public void completionAddsExactlyOneHundredPoints() {
        Dungeon d = new Dungeon();

        // The chosen routes avoid every coin, so the only points are the bonus.
        collectKey(d);
        moveToTileLeftOfExit(d);
        assertTrue(d.movePlayer(0, 1), "setup: entering the unlocked exit should succeed");

        assertEquals(Dungeon.COMPLETION_BONUS, d.getScore(),
                "completing the dungeon should add exactly 100 points");
    }

    /** Case 9: after completion, all further movement is rejected. */
    @Test
    public void movementIsRejectedAfterCompletion() {
        Dungeon d = new Dungeon();

        collectKey(d);
        moveToTileLeftOfExit(d);
        assertTrue(d.movePlayer(0, 1), "setup: complete the dungeon first");
        assertTrue(d.isCompleted(), "setup: the dungeon should now be complete");

        int turnsAfterCompletion = d.getTurnCount();

        assertFalse(d.movePlayer(0, -1), "a left move after completion must be rejected");
        assertFalse(d.movePlayer(-1, 0), "an up move after completion must be rejected");
        assertFalse(d.movePlayer(1, 0), "a down move after completion must be rejected");

        assertEquals(EXIT_COL, d.getPlayerCol(), "the player must stay on the exit tile");
        assertEquals(turnsAfterCompletion, d.getTurnCount(),
                "rejected post-completion moves must not advance the turn counter");
    }

    /**
     * Case 10: once complete, no further movement can re-award the completion
     * bonus; the score stays frozen at its post-completion value.
     */
    @Test
    public void furtherMovementCannotAwardAnotherCompletionBonus() {
        Dungeon d = new Dungeon();

        collectKey(d);
        moveToTileLeftOfExit(d);
        assertTrue(d.movePlayer(0, 1), "setup: complete the dungeon first");

        int scoreAfterCompletion = d.getScore();
        assertEquals(Dungeon.COMPLETION_BONUS, scoreAfterCompletion,
                "setup: score should equal the completion bonus so far");

        // Hammer every direction; none should move the player or add points.
        d.movePlayer(0, -1);
        d.movePlayer(-1, 0);
        d.movePlayer(1, 0);
        d.movePlayer(0, 1);

        assertTrue(d.isCompleted(), "the dungeon should remain complete");
        assertEquals(scoreAfterCompletion, d.getScore(),
                "the completion bonus must be awarded exactly once");
    }
}
