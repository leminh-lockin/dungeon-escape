/**
 * Enemy interface
 * The shared contract for every dungeon enemy. An enemy owns only its own
 * position and movement rules; it reads the dungeon's walkability (and, where
 * relevant, the player's position) through the {@link Dungeon} passed to
 * {@link #step(Dungeon)}. Keeping this abstraction lets the Dungeon drive a
 * list of heterogeneous enemies without knowing their individual behaviors,
 * so new enemy types can be added later without touching the game loop.
 *
 * <p>Implementations must contain no Swing/AWT dependencies so that movement
 * rules can be tested independently from rendering.
 *
 * @author Le Minh Loc
 * @version December 9, 2026
 */
public interface Enemy {

    /**
     * Advances the enemy by a single step according to its own rules. The
     * Dungeon only calls this on a cadence determined by
     * {@link #getMoveInterval()}; an enemy never moves after a rejected
     * player move because the Dungeon skips stepping entirely in that case.
     * @param dungeon the dungeon whose walkability and player position guide
     *                the move
     */
    void step(Dungeon dungeon);

    /**
     * Returns the enemy's current row.
     * @return row index
     */
    int getRow();

    /**
     * Returns the enemy's current column.
     * @return column index
     */
    int getCol();

    /**
     * Returns how often this enemy acts, measured in successful player turns.
     * An interval of {@code 1} means the enemy steps after every successful
     * player move; an interval of {@code 2} means it steps only on every second
     * successful move, and so on.
     * @return the move interval, a positive integer
     */
    int getMoveInterval();
}
