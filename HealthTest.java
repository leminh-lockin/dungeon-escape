import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * HealthTest class
 * JUnit 5 (Jupiter) tests for the player health, enemy contact damage, and
 * defeat behavior of the {@link Dungeon} model. Every test builds its own
 * fresh {@code Dungeon} so the cases stay independent, and each one drives the
 * player through the real {@link Dungeon#movePlayer(int, int)} API while
 * observing results only through the public accessors
 * ({@link Dungeon#getHealth()}, {@link Dungeon#isDefeated()},
 * {@link Dungeon#isProtected()}, {@link Dungeon#isCompleted()} and
 * {@link Dungeon#getScore()}).
 *
 * <p>To make the multi-hit, protection-window and defeat-priority rules
 * deterministic instead of depending on enemy patrol timing, a few tests use
 * small package-private seams ({@code setHealthForTesting},
 * {@code setPlayerForTesting}, {@code Slime.setTileForTesting},
 * {@code Ghost.setTileForTesting}). These seams only position state; no test
 * reaches into the game's damage rules themselves. No Swing window is created.
 *
 * <p>Reference layout (matches {@code Dungeon}): the grid is 11 rows by 15
 * columns with a wall border; the player starts at {@code (5, 7)}, the slime at
 * {@code (1, 3)}, and the ghost at {@code (9, 2)}. The key sits at {@code (9, 7)}
 * and the exit at {@code (5, 13)}.
 *
 * @author Le Minh Loc
 * @version December 10, 2026
 */
public class HealthTest {

    /** The exit column, matching the model. */
    private static final int EXIT_COL = 13;

    /** Case 1: a brand-new dungeon starts at full health, alive, and unshielded. */
    @Test
    public void newDungeonStartsAtFullHealth() {
        Dungeon d = new Dungeon();

        assertEquals(Dungeon.MAX_HEALTH, d.getHealth(),
                "a fresh dungeon should start the player at maximum health");
        assertFalse(d.isDefeated(), "a fresh dungeon must not be a defeat");
        assertFalse(d.isProtected(),
                "the player should start with no damage protection active");
    }

    /** Case 2: an ordinary move that touches no enemy leaves health untouched. */
    @Test
    public void movingWithoutContactDoesNotChangeHealth() {
        Dungeon d = new Dungeon();
        int healthBefore = d.getHealth();

        assertTrue(d.movePlayer(-1, 0), "the setup move should succeed");

        assertEquals(healthBefore, d.getHealth(),
                "a move that lands on no enemy must not cost health");
    }

    /**
     * Case 3: stepping onto a tile already occupied by an enemy costs exactly
     * one health point and arms protection.
     */
    @Test
    public void enteringAnEnemyTileCostsOneHealth() {
        Dungeon d = new Dungeon();
        // Put the slime on the tile directly to the player's right, then move
        // onto it. The contact is detected when the player enters the tile.
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);

        assertTrue(d.movePlayer(0, 1), "stepping onto the enemy tile should succeed");

        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(),
                "contact with an enemy should cost exactly one health point");
        assertTrue(d.isProtected(),
                "taking damage should immediately protect the player");
    }

    /**
     * Case 4: contact is also detected after enemies move, when an enemy steps
     * onto the player on the same turn the player did not enter an enemy tile.
     */
    @Test
    public void enemyMovingOntoPlayerCostsOneHealth() {
        Dungeon d = new Dungeon();
        // Stand the player on (5,5) with the slime on it facing left, so that
        // after the player steps left the slime's own patrol step lands on the
        // player's new tile. The first contact check (player entry) finds no
        // overlap; the damage must instead come from the post-move check.
        d.setPlayerForTesting(5, 5);
        Slime slime = d.getSlime();
        slime.setTileForTesting(5, 5);
        slime.setDirectionForTesting(Slime.DIR_LEFT);

        assertTrue(d.movePlayer(0, -1), "stepping left should succeed");
        assertEquals(5, d.getPlayerRow());
        assertEquals(4, d.getPlayerCol(), "setup: player should now be at (5,4)");

        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(),
                "an enemy that moves onto the player should cost one health point");
    }

    /**
     * Case 5: at most one damage event can occur per successful turn, even when
     * two enemies occupy the player's tile at the same moment.
     */
    @Test
    public void overlappingEnemiesDealAtMostOneDamagePerTurn() {
        Dungeon d = new Dungeon();
        int targetCol = d.getPlayerCol() + 1;
        // Stack both enemies on the tile the player is about to enter.
        d.getSlime().setTileForTesting(d.getPlayerRow(), targetCol);
        d.getGhost().setTileForTesting(d.getPlayerRow(), targetCol);

        assertTrue(d.movePlayer(0, 1), "the move onto the occupied tile should succeed");

        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(),
                "two simultaneous overlaps must still cost only one health point");
    }

    /**
     * Case 6: after a hit the player is protected for the next two successful
     * turns and takes no damage during that window; the third turn is exposed.
     */
    @Test
    public void protectionLastsTwoSuccessfulTurnsThenExpires() {
        Dungeon d = new Dungeon();

        // Turn 1: take the hit. Protection should cover turns 2 and 3.
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1));
        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(), "setup: hit taken");
        assertTrue(d.isProtected(), "setup: protection armed after the hit");

        // Turn 2: force contact again but expect no damage (still shielded).
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1));
        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(),
                "turn 2 should be protected: no further health loss");

        // Turn 3: force contact again, still shielded.
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1));
        assertEquals(Dungeon.MAX_HEALTH - 1, d.getHealth(),
                "turn 3 should be protected: no further health loss");

        // Turn 4: the window has closed, so contact now costs a point again.
        assertFalse(d.isProtected(), "protection should have expired by turn 4");
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1));
        assertEquals(Dungeon.MAX_HEALTH - 2, d.getHealth(),
                "the first turn after protection ends must allow damage again");
    }

    /**
     * Case 7: blocked (rejected) movement neither consumes a turn nor erodes the
     * protection window.
     */
    @Test
    public void blockedMovementDoesNotAdvanceProtection() {
        Dungeon d = new Dungeon();

        // Take a hit so the player is protected and note the turn count.
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1));
        int turnsAfterHit = d.getTurnCount();
        assertTrue(d.isProtected(), "setup: player is protected after the hit");

        // Hammer the model with illegal moves: a zero move and a diagonal.
        assertFalse(d.movePlayer(0, 0), "a zero move must be rejected");
        assertFalse(d.movePlayer(1, 1), "a diagonal move must be rejected");

        assertEquals(turnsAfterHit, d.getTurnCount(),
                "blocked moves must not advance the turn counter");
        assertTrue(d.isProtected(),
                "blocked moves must not consume or shorten the protection window");
    }

    /**
     * Case 8: a fatal contact drops health to zero, triggers defeat, and never
     * lets health go negative.
     */
    @Test
    public void reachingZeroHealthCausesDefeat() {
        Dungeon d = new Dungeon();
        d.setHealthForTesting(1);

        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1), "the fatal move should succeed");

        assertEquals(0, d.getHealth(), "health should land exactly on zero");
        assertTrue(d.isDefeated(), "zero health must trigger defeat");
    }

    /**
     * Case 9: once defeated, all further player movement is rejected and the
     * position is frozen.
     */
    @Test
    public void movementStopsAfterDefeat() {
        Dungeon d = new Dungeon();
        d.setHealthForTesting(1);
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1), "setup: take the fatal hit");

        int row = d.getPlayerRow();
        int col = d.getPlayerCol();
        int turns = d.getTurnCount();

        assertFalse(d.movePlayer(0, 1), "movement after defeat must be rejected");
        assertFalse(d.movePlayer(-1, 0), "movement after defeat must be rejected");

        assertEquals(row, d.getPlayerRow(), "the player must not move after defeat");
        assertEquals(col, d.getPlayerCol(), "the player must not move after defeat");
        assertEquals(turns, d.getTurnCount(), "defeated turns must not advance");
    }

    /**
     * Case 10: once defeated, enemies stop moving because a rejected player
     * move never reaches the enemy step block.
     */
    @Test
    public void enemiesStopMovingAfterDefeat() {
        Dungeon d = new Dungeon();
        d.setHealthForTesting(1);
        d.getSlime().setTileForTesting(d.getPlayerRow(), d.getPlayerCol() + 1);
        assertTrue(d.movePlayer(0, 1), "setup: take the fatal hit");
        assertTrue(d.isDefeated(), "setup: the player is defeated");

        int slimeRow = d.getSlime().getRow();
        int slimeCol = d.getSlime().getCol();
        int ghostRow = d.getGhost().getRow();
        int ghostCol = d.getGhost().getCol();

        d.movePlayer(0, -1);
        d.movePlayer(-1, 0);
        d.movePlayer(0, 1);

        assertEquals(slimeRow, d.getSlime().getRow(), "the slime must not move after defeat");
        assertEquals(slimeCol, d.getSlime().getCol(), "the slime must not move after defeat");
        assertEquals(ghostRow, d.getGhost().getRow(), "the ghost must not move after defeat");
        assertEquals(ghostCol, d.getGhost().getCol(), "the ghost must not move after defeat");
    }

    /**
     * Case 11: when a fatal hit and reaching the exit would occur on the same
     * turn, defeat wins: the dungeon is not completed and the completion bonus
     * is not awarded.
     */
    @Test
    public void defeatTakesPriorityOverExitCompletion() {
        Dungeon d = new Dungeon();

        // Collect the key by stepping onto it from the adjacent tile. The route
        // holds no coins and no enemy overlap, so health is untouched here.
        d.setPlayerForTesting(9, 8);
        assertTrue(d.movePlayer(0, -1), "setup: step onto the key tile");
        assertTrue(d.hasKey(), "setup: the key should now be held");

        // Stand beside the exit at one health with an enemy on the exit tile, so
        // entering the exit is simultaneously a fatal contact.
        d.setPlayerForTesting(5, EXIT_COL - 1);
        d.setHealthForTesting(1);
        d.getSlime().setTileForTesting(5, EXIT_COL);

        assertTrue(d.movePlayer(0, 1), "the move onto the exit tile should succeed");

        assertTrue(d.isDefeated(), "the fatal contact must cause defeat");
        assertFalse(d.isCompleted(), "defeat takes priority over completion");
        assertEquals(0, d.getScore(),
                "the completion bonus must not be awarded on a losing turn");
    }

    /**
     * Case 12: a healthy player still completes the dungeon normally and is
     * awarded exactly the completion bonus.
     */
    @Test
    public void healthyPlayerStillCompletesWithBonus() {
        Dungeon d = new Dungeon();

        d.setPlayerForTesting(9, 8);
        assertTrue(d.movePlayer(0, -1), "setup: collect the key");
        assertTrue(d.hasKey(), "setup: the key should now be held");

        d.setPlayerForTesting(5, EXIT_COL - 1);
        d.setHealthForTesting(Dungeon.MAX_HEALTH);

        assertTrue(d.movePlayer(0, 1), "setup: enter the unlocked exit");

        assertTrue(d.isCompleted(), "a healthy player reaching the exit completes the dungeon");
        assertFalse(d.isDefeated(), "completing while healthy is not a defeat");
        assertEquals(Dungeon.COMPLETION_BONUS, d.getScore(),
                "a clean completion awards exactly the completion bonus");
    }
}
