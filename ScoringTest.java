import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * ScoringTest class
 * JUnit 5 (Jupiter) tests for the coin-collection and scoring behavior of the
 * {@link Dungeon} model. Every test builds its own fresh {@code Dungeon}
 * instance so the cases stay independent. The tests drive the player with the
 * real movement API ({@link Dungeon#movePlayer(int, int)}) along fixed,
 * coin-free paths, and observe results only through the public accessors
 * ({@link Dungeon#getScore()} and {@link Dungeon#hasCoin(int, int)}). No
 * reflection is used to touch private state, and no Swing window is created.
 *
 * <p>Layout reference (matches {@code Dungeon}): the grid is 11 rows by 15
 * columns with a wall border; the player starts at {@code (5, 7)}; the five
 * fixed coins sit at {@code (1, 1)}, {@code (1, 13)}, {@code (9, 1)},
 * {@code (9, 13)} and {@code (5, 2)}. Each coin is worth
 * {@link Dungeon#COIN_VALUE} points.
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
public class ScoringTest {

    /** A known coin position near the top-left that a simple route can reach. */
    private static final int COIN_ROW = 1;
    private static final int COIN_COL = 1;

    /**
     * Drives the player from its start tile to the coin at {@code (1, 1)} using
     * only successful orthogonal steps. The route goes straight up to the top
     * interior row (column 7 holds no coin) and then straight left along row 1,
     * so exactly one coin is collected, on the final step.
     */
    private static void walkToTopLeftCoin(Dungeon d) {
        while (d.getPlayerRow() > COIN_ROW) {
            assertTrue(d.movePlayer(-1, 0), "setup: step up should succeed");
        }
        while (d.getPlayerCol() > COIN_COL) {
            assertTrue(d.movePlayer(0, -1), "setup: step left should succeed");
        }
    }

    /** Case 1: a brand-new dungeon starts with a score of zero. */
    @Test
    public void newDungeonStartsWithZeroScore() {
        Dungeon d = new Dungeon();

        assertEquals(0, d.getScore(), "a fresh dungeon should have no points yet");
    }

    /** Case 2: stepping onto a coin raises the score by exactly one coin's value. */
    @Test
    public void collectingCoinIncreasesScoreByTen() {
        Dungeon d = new Dungeon();
        assertEquals(0, d.getScore(), "precondition: score starts at zero");

        walkToTopLeftCoin(d);

        assertEquals(COIN_ROW, d.getPlayerRow(), "setup: player should be on the coin tile");
        assertEquals(COIN_COL, d.getPlayerCol(), "setup: player should be on the coin tile");
        assertEquals(Dungeon.COIN_VALUE, d.getScore(),
                "collecting one coin should award exactly COIN_VALUE points");
    }

    /** Case 3: once collected, the coin is no longer present on its tile. */
    @Test
    public void collectedCoinIsRemoved() {
        Dungeon d = new Dungeon();
        assertTrue(d.hasCoin(COIN_ROW, COIN_COL),
                "precondition: the target coin exists before collection");

        walkToTopLeftCoin(d);

        assertFalse(d.hasCoin(COIN_ROW, COIN_COL),
                "the coin should be removed from the dungeon after it is collected");
    }

    /**
     * Case 4: returning to a tile whose coin was already collected does not add
     * points again, because the coin is gone.
     */
    @Test
    public void returningToCollectedCoinDoesNotAwardPointsAgain() {
        Dungeon d = new Dungeon();

        // First pass: collect the coin.
        walkToTopLeftCoin(d);
        int scoreAfterFirstPickup = d.getScore();
        assertEquals(Dungeon.COIN_VALUE, scoreAfterFirstPickup,
                "setup: the first pickup should award one coin's value");

        // Step off the coin and come back onto the same tile.
        assertTrue(d.movePlayer(0, 1), "setup: step right off the coin should succeed");
        assertTrue(d.movePlayer(0, -1), "setup: step back left onto the coin tile should succeed");
        assertEquals(COIN_ROW, d.getPlayerRow(), "setup: player returned to the coin tile");
        assertEquals(COIN_COL, d.getPlayerCol(), "setup: player returned to the coin tile");

        assertEquals(scoreAfterFirstPickup, d.getScore(),
                "re-entering a collected coin's tile must not award additional points");
    }

    /**
     * Case 5: collecting several coins accumulates their values correctly. The
     * player picks up the top-left coin, then walks the entire top interior row
     * to the top-right coin, gathering exactly two coins.
     */
    @Test
    public void collectingMultipleCoinsIncreasesScoreCorrectly() {
        Dungeon d = new Dungeon();

        // First coin at (1, 1).
        walkToTopLeftCoin(d);

        // Travel right along row 1 to the coin at (1, 13). The only coin on
        // this row other than the target is the one just collected, so this
        // stretch adds exactly one more coin.
        int rightCoinCol = Dungeon.COLS - 2; // the top-right coin's column == 13
        while (d.getPlayerCol() < rightCoinCol) {
            assertTrue(d.movePlayer(0, 1), "setup: step right should succeed");
        }

        assertEquals(Dungeon.COIN_VALUE * 2, d.getScore(),
                "two collected coins should be worth twice COIN_VALUE points");
    }

    /**
     * Case 6: a rejected (blocked) move never changes the score. This is checked
     * both before and after a coin has been collected.
     */
    @Test
    public void blockedMovementDoesNotChangeScore() {
        Dungeon d = new Dungeon();

        // Collect a coin first so there is a non-zero baseline to protect.
        walkToTopLeftCoin(d);
        int scoreBefore = d.getScore();
        assertTrue(scoreBefore > 0, "setup: a coin should already have been collected");

        // The player sits at (1, 1); the cell above is the wall border.
        assertEquals(1, d.getPlayerRow(), "setup: player is on the top interior row");
        assertEquals(1, d.getPlayerCol(), "setup: player is on the left interior column");

        assertFalse(d.movePlayer(-1, 0), "up should be blocked by the wall");
        assertFalse(d.movePlayer(0, -1), "left should be blocked by the wall");
        // A zero move is also invalid and must not change anything.
        assertFalse(d.movePlayer(0, 0), "a zero move must be rejected");

        assertEquals(scoreBefore, d.getScore(),
                "blocked and invalid moves must leave the score unchanged");
    }
}
