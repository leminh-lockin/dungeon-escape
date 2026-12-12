/**
 * GameSession class
 * The high-level controller for a complete multi-floor run. It owns the current
 * {@link Dungeon} floor, the cumulative score earned on floors already cleared,
 * and the overall run state (title screen, active play, victory, or defeat).
 * The Dungeon itself keeps its own per-floor score and health; the session adds
 * the score carried in from earlier floors and, when a floor is cleared, hands
 * the player's remaining health to the next floor.
 *
 * <p>Two ways exist to leave a floor: the player can genuinely reach the exit
 * (a normal clear, which awards the Dungeon's completion bonus) or the grader
 * can press the N key to jump straight to the next floor (a skip). Any run that
 * uses a skip is marked ineligible for the leaderboard, and skipped floors
 * never earn the completion bonus because their exit was not actually reached.
 * Clearing or skipping the last floor ends the run in victory.
 *
 * <p>This class contains no Swing/AWT dependencies so that progression and
 * scoring can be unit-tested independently from rendering and input.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class GameSession {

    /** The run has not started; the title screen is shown. */
    public static final int STATE_TITLE = 0;

    /** The player is actively navigating a dungeon floor. */
    public static final int STATE_PLAYING = 1;

    /** The player has finished all floors and won. */
    public static final int STATE_VICTORY = 2;

    /** The player's health reached zero and the run ended. */
    public static final int STATE_DEFEAT = 3;

    // The current floor model being played (only meaningful while PLAYING).
    private Dungeon dungeon;

    // The cumulative score from floors already cleared before this one.
    private int carriedScore;

    // The current overall run state (one of the STATE_* constants).
    private int state;

    // Whether this run used a grader N-key skip and is therefore ineligible
    // for the leaderboard.
    private boolean usedSkip;

    /**
     * Creates a session sitting on the title screen with no active floor yet.
     */
    public GameSession() {
        this.state = STATE_TITLE;
        this.dungeon = null;
        this.carriedScore = 0;
        this.usedSkip = false;
    }

    /**
     * Starts (or fully restarts) a fresh run from floor one at full health. Any
     * prior score, floor, or skip flag is discarded so a restart always begins
     * from clean state.
     */
    public void startNewRun() {
        this.dungeon = new Dungeon(1);
        this.carriedScore = 0;
        this.usedSkip = false;
        this.state = STATE_PLAYING;
    }

    /**
     * Attempts a player move on the active floor. Moves are ignored unless the
     * run is actively playing, so the title and ending screens cannot advance
     * the game. When a move actually clears the floor's exit, the session
     * advances to the next floor, or to victory if this was the last floor.
     * @param dRow the row delta
     * @param dCol the column delta
     * @return true if the player moved
     */
    public boolean move(int dRow, int dCol) {
        if (state != STATE_PLAYING) {
            return false;
        }
        boolean moved = dungeon.movePlayer(dRow, dCol);
        if (!moved) {
            return false;
        }
        if (dungeon.isDefeated()) {
            state = STATE_DEFEAT;
        } else if (dungeon.isCompleted()) {
            // A genuine completion awards its bonus inside the Dungeon; clear
            // the floor exactly once.
            advanceToNextFloor(false);
        }
        return true;
    }

    /**
     * Advances the run to the next floor (grader N key). On the last floor this
     * jumps straight to victory. Because the exit was not genuinely reached,
     * the run is marked ineligible for the leaderboard and the skipped floor
     * contributes no completion bonus. The player's current health is carried
     * forward just as with a normal clear.
     */
    public void skipFloor() {
        if (state != STATE_PLAYING) {
            return;
        }
        usedSkip = true;
        advanceToNextFloor(true);
    }

    /*
     * Moves the session off the current floor onto the next one, or into the
     * victory state if there is no next floor. For a non-final floor, the
     * finished floor's full score (including any completion bonus already
     * applied by the Dungeon) is folded into the carried total and the player's
     * remaining health is passed to the freshly created next floor so damage
     * persists across the run. On the final floor there is no next floor to
     * create, so the finished floor is intentionally NOT folded into the carried
     * total: {@link #getScore()} already adds the still-active (final) floor's
     * score, and folding it here too would double-count its completion bonus.
     * The {@code skip} flag is unused here except to document intent; eligibility
     * is recorded when the skip is requested.
     */
    private void advanceToNextFloor(boolean skip) {
        int nextFloor = dungeon.getFloorNumber() + 1;
        if (nextFloor > Dungeon.TOTAL_FLOORS) {
            state = STATE_VICTORY;
            return;
        }
        carriedScore += dungeon.getScore();
        dungeon = new Dungeon(nextFloor, dungeon.getHealth());
        // Note: dungeon.getFloorNumber() now reports the new floor.
    }

    /**
     * Returns the active floor model, or {@code null} before a run has started.
     * @return the current dungeon
     */
    public Dungeon getDungeon() {
        return dungeon;
    }

    /**
     * Returns the current run state.
     * @return one of the {@code STATE_*} constants
     */
    public int getState() {
        return state;
    }

    /**
     * Returns the total score across cleared floors plus the current floor's
     * score.
     * @return the cumulative score
     */
    public int getScore() {
        int current = (dungeon == null) ? 0 : dungeon.getScore();
        return carriedScore + current;
    }

    /**
     * Returns the player's remaining health on the active floor.
     * @return current health (zero when no floor is active)
     */
    public int getHealth() {
        return (dungeon == null) ? 0 : dungeon.getHealth();
    }

    /**
     * Returns the number of the floor currently being played.
     * @return the floor number (1-based), or zero before a run starts
     */
    public int getFloorNumber() {
        return (dungeon == null) ? 0 : dungeon.getFloorNumber();
    }

    /**
     * Reports whether this run used a grader skip and is therefore not allowed
     * on the leaderboard.
     * @return true if the run is ineligible due to skipping
     */
    public boolean isEligibleForLeaderboard() {
        return !usedSkip;
    }

    /**
     * Reports whether the run has finished, either in victory or defeat, and so
     * a final score could be recorded.
     * @return true when the run is over
     */
    public boolean isFinished() {
        return state == STATE_VICTORY || state == STATE_DEFEAT;
    }
}
