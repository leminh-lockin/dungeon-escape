import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * GameSessionTest class
 * JUnit 5 (Jupiter) tests for the multi-floor {@link GameSession} controller:
 * fresh-run state, score/health carry between floors, single completion bonus
 * per floor, victory on clearing the last floor, defeat ending the run, and the
 * grader N-key skip (which reaches victory, forbids movement on non-playing
 * states, and makes the run ineligible for the leaderboard). Genuine floor
 * completions are driven through the public {@link GameSession#move(int, int)}
 * API after positioning the player via the {@link Dungeon} test seams, so the
 * real completion-and-advance path is exercised rather than a fake one. No
 * Swing window is created.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class GameSessionTest {

    /*
     * Drives the session's active floor to a genuine completion: it teleports
     * the player next to the key, steps onto it to collect the key, then
     * teleports the player next to the exit and steps onto the (now unlocked)
     * exit. Movement uses the public Dungeon move, so the completion bonus and
     * the session's floor-advance logic run exactly as they would in play.
     */
    private static void completeCurrentFloor(GameSession s) {
        Dungeon d = s.getDungeon();
        // Collect the key.
        d.setPlayerForTesting(d.getKeyRow() - 1, d.getKeyCol());
        assertTrue(d.movePlayer(1, 0), "stepping onto the key tile must succeed");
        assertTrue(d.hasKey(), "the player must hold the key after collecting it");
        // Reach the exit.
        d.setPlayerForTesting(d.getExitRow(), d.getExitCol() - 1);
        assertTrue(s.move(0, 1), "stepping onto the unlocked exit must succeed");
    }

    /** Case 1: a brand-new run starts on floor one, playing, at full health. */
    @Test
    public void newRunStartsPlayingOnFloorOne() {
        GameSession s = new GameSession();
        s.startNewRun();

        assertEquals(GameSession.STATE_PLAYING, s.getState(),
                "starting a run must switch the session into the playing state");
        assertEquals(1, s.getFloorNumber(), "a new run begins on floor one");
        assertEquals(Dungeon.MAX_HEALTH, s.getHealth(),
                "a new run begins at full health");
        assertEquals(0, s.getScore(), "a new run begins with a zero score");
        assertTrue(s.isEligibleForLeaderboard(),
                "a fresh, unskipped run must be leaderboard-eligible");
    }

    /** Case 2: moves are ignored until a run has started. */
    @Test
    public void movementIsIgnoredBeforeARunStarts() {
        GameSession s = new GameSession();
        assertEquals(GameSession.STATE_TITLE, s.getState(),
                "a new session starts on the title screen");
        assertFalse(s.move(1, 0), "no move may register on the title screen");
        assertFalse(s.move(-1, 0), "no move may register on the title screen");
    }

    /** Case 3: clearing a floor advances to the next and keeps the earned score. */
    @Test
    public void completingAFloorAdvancesAndCarriesScore() {
        GameSession s = new GameSession();
        s.startNewRun();
        completeCurrentFloor(s);

        assertEquals(2, s.getFloorNumber(),
                "after clearing floor one the session must move to floor two");
        // The floor-one score is the single completion bonus (no coins were
        // deliberately collected on the forced path).
        assertEquals(Dungeon.COMPLETION_BONUS, s.getScore(),
                "a cleared floor must contribute exactly its completion bonus");
        assertEquals(GameSession.STATE_PLAYING, s.getState(),
                "clearing a non-final floor keeps the run playing");
    }

    /** Case 4: the completion bonus is awarded once, not per extra turn. */
    @Test
    public void completionBonusIsAwardedOncePerFloor() {
        GameSession s = new GameSession();
        s.startNewRun();
        completeCurrentFloor(s);
        int afterFirstFloor = s.getScore();
        // Moving around floor two must not re-add floor one's bonus.
        s.move(1, 0);
        s.move(-1, 0);
        assertEquals(afterFirstFloor, s.getScore(),
                "turns on the next floor must not re-award a cleared floor's bonus");
    }

    /** Case 5: remaining health carries from one floor to the next. */
    @Test
    public void remainingHealthCarriesAcrossFloors() {
        GameSession s = new GameSession();
        s.startNewRun();
        // Damage the player to two health before clearing floor one.
        s.getDungeon().setHealthForTesting(Dungeon.MAX_HEALTH - 1);
        assertEquals(Dungeon.MAX_HEALTH - 1, s.getHealth(),
                "precondition: the player should be down one health");
        completeCurrentFloor(s);

        assertEquals(2, s.getFloorNumber(), "the run should now be on floor two");
        assertEquals(Dungeon.MAX_HEALTH - 1, s.getHealth(),
                "the reduced health must carry into the next floor");
    }

    /** Case 6: clearing the third floor wins the whole run. */
    @Test
    public void clearingTheLastFloorWins() {
        GameSession s = new GameSession();
        s.startNewRun();
        completeCurrentFloor(s); // -> floor 2
        completeCurrentFloor(s); // -> floor 3
        assertEquals(3, s.getFloorNumber(), "the run should now be on floor three");
        completeCurrentFloor(s); // -> victory

        assertEquals(GameSession.STATE_VICTORY, s.getState(),
                "clearing the final floor must win the run");
        assertTrue(s.isFinished(), "a won run is finished");
        // The forced completion path collects no coins, so each of the three
        // genuine completions contributes exactly one completion bonus. The
        // winning score must therefore be exactly three bonuses (300); an exact
        // assertion catches the final-floor double-counting regression that a
        // lower bound would hide.
        assertEquals(3 * Dungeon.COMPLETION_BONUS, s.getScore(),
                "three coin-free floor completions must award exactly three bonuses");
    }

    /** Case 7: a defeat on any floor ends the run and stops movement. */
    @Test
    public void defeatEndsTheRun() {
        GameSession s = new GameSession();
        s.startNewRun();
        Dungeon d = s.getDungeon();
        // Drop to one health, then park the ghost on the tile directly below
        // the player. Stepping down onto it triggers immediate contact damage,
        // finishing the last health point and defeating the run.
        d.setHealthForTesting(1);
        int targetRow = d.getPlayerRow() + 1;
        int targetCol = d.getPlayerCol();
        assertTrue(d.isWalkable(targetRow, targetCol),
                "precondition: the tile below the player must be walkable");
        d.getGhost().setTileForTesting(targetRow, targetCol);

        assertTrue(s.move(1, 0),
                "the step onto the ghost tile must be a legal move");
        assertEquals(GameSession.STATE_DEFEAT, s.getState(),
                "a lethal hit must put the session into the defeat state");
        assertTrue(s.isFinished(), "a defeated run is finished");
        assertFalse(s.move(1, 0), "no movement may continue after defeat");
    }

    /** Case 8: skipping floors reaches victory but forfeits leaderboard entry. */
    @Test
    public void skipReachesVictoryButForfeitsLeaderboardEligibility() {
        GameSession s = new GameSession();
        s.startNewRun();
        s.skipFloor(); // -> floor 2
        s.skipFloor(); // -> floor 3
        s.skipFloor(); // -> victory

        assertEquals(GameSession.STATE_VICTORY, s.getState(),
                "skipping past the last floor must still reach the victory state");
        assertFalse(s.isEligibleForLeaderboard(),
                "a run that used a skip must not be leaderboard-eligible");
        assertEquals(0, s.getScore(),
                "skipped floors earn no completion bonus");
    }

    /** Case 9: skipping does not damage the player, so health is preserved. */
    @Test
    public void skipPreservesHealthAndAdvancesFloor() {
        GameSession s = new GameSession();
        s.startNewRun();
        s.skipFloor();
        assertEquals(2, s.getFloorNumber(), "the first skip moves to floor two");
        assertEquals(Dungeon.MAX_HEALTH, s.getHealth(),
                "skipping a floor must not cost the player any health");
        assertTrue(s.getState() == GameSession.STATE_PLAYING,
                "skipping a non-final floor keeps the run playing");
    }

    /** Case 10: a normal completed run stays leaderboard-eligible. */
    @Test
    public void honestRunRemainsEligibleForLeaderboard() {
        GameSession s = new GameSession();
        s.startNewRun();
        completeCurrentFloor(s);
        completeCurrentFloor(s);
        completeCurrentFloor(s);
        assertNotNull(s.getState());
        assertEquals(GameSession.STATE_VICTORY, s.getState(),
                "precondition: the honest run should have won");
        assertTrue(s.isEligibleForLeaderboard(),
                "a run that never skipped must remain leaderboard-eligible");
    }

    /** Case 11: restarting clears the skip flag and returns to floor one. */
    @Test
    public void restartResetsAllRunState() {
        GameSession s = new GameSession();
        s.startNewRun();
        s.skipFloor(); // marks ineligible and moves to floor 2
        assertFalse(s.isEligibleForLeaderboard());
        s.startNewRun(); // full restart

        assertEquals(1, s.getFloorNumber(), "a restart returns to floor one");
        assertTrue(s.isEligibleForLeaderboard(),
                "a restart must clear the skip flag");
        assertEquals(Dungeon.MAX_HEALTH, s.getHealth(),
                "a restart restores full health");
        assertEquals(0, s.getScore(), "a restart zeroes the score");
    }
}
