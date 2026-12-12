import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * EnemyTest class
 * JUnit 5 (Jupiter) tests for enemy movement: the patrolling {@link Slime},
 * the chasing {@link Ghost}, and how the {@link Dungeon} drives them in
 * response to the player's turns. Most cases exercise the real
 * {@link Dungeon#movePlayer(int, int)} loop and read the result back through
 * the public accessors, so the tests validate actual game behavior rather than
 * an isolated unit. A handful of cases need a position that the live patrol /
 * chase schedule would not produce on its own; for those the tests reposition
 * the enemies through the small package-private test seams
 * ({@code Slime.setTileForTesting}, {@code Slime.setDirectionForTesting},
 * {@code Ghost.setTileForTesting}) so the starting tile is fully deterministic.
 *
 * <p>Every test builds its own fresh {@code Dungeon} (or a fresh standalone
 * enemy against a fresh dungeon) so cases stay independent, and no test creates
 * a Swing window.
 *
 * <p>Reference layout (matches {@code Dungeon}): the grid is 11 rows by 15
 * columns with a wall border around a floor interior; the player starts at
 * {@code (5, 7)}, the slime at {@code (1, 3)} facing right, and the ghost at
 * {@code (9, 2)}. The slime acts on every successful turn (interval 1) while
 * the ghost acts on every second successful turn (interval 2).
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class EnemyTest {

    /** The right border wall column, matching {@code Dungeon.COLS - 1}. */
    private static final int RIGHT_WALL_COL = Dungeon.COLS - 1;

    /** Manhattan distance helper mirroring the ghost's own metric. */
    private static int dist(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2);
    }

    /** Asserts an enemy sits on an in-bounds, walkable floor tile. */
    private static void assertInsideAndWalkable(Dungeon d, int row, int col) {
        assertTrue(row >= 0 && row < d.getRows(),
                "enemy row must stay within [0, ROWS), but was " + row);
        assertTrue(col >= 0 && col < d.getCols(),
                "enemy column must stay within [0, COLS), but was " + col);
        assertTrue(d.isWalkable(row, col),
                "enemy at (" + row + ", " + col + ") must be on a walkable tile");
    }

    /**
     * Case 1: the slime moves horizontally after a successful player turn.
     *
     * <p>The slime's interval is one, so a single legal player move makes it
     * take exactly one horizontal patrol step. The player is sent straight up,
     * far from the slime's row, so no contact interferes with the observation.
     */
    @Test
    public void slimeMovesHorizontallyAfterSuccessfulPlayerTurn() {
        Dungeon d = new Dungeon();
        Slime slime = d.getSlime();
        int rowBefore = slime.getRow();
        int colBefore = slime.getCol();
        int dir = slime.getDirection();

        assertTrue(d.movePlayer(-1, 0), "the upward player move should succeed");

        assertEquals(rowBefore, slime.getRow(),
                "the slime never changes its row while patrolling");
        assertEquals(colBefore + dir, slime.getCol(),
                "the slime should advance one column in its facing direction");
    }

    /**
     * Case 2: the slime reverses direction when blocked by a wall.
     *
     * <p>The slime is parked against the right border facing right. The tile
     * ahead is the wall border, so on its next step it must flip to face left
     * and move onto the open tile behind it.
     */
    @Test
    public void slimeReversesDirectionWhenBlockedByWall() {
        Dungeon d = new Dungeon();
        Slime slime = d.getSlime();
        // Deterministic start: one tile left of the right wall, facing right.
        slime.setTileForTesting(1, RIGHT_WALL_COL - 1);
        slime.setDirectionForTesting(Slime.DIR_RIGHT);
        assertEquals(TileType.WALL, d.tileAt(1, RIGHT_WALL_COL),
                "precondition: the tile ahead must be a wall");

        assertTrue(d.movePlayer(-1, 0), "the upward player move should succeed");

        assertEquals(Slime.DIR_LEFT, slime.getDirection(),
                "hitting a wall should make the slime face the opposite way");
        assertEquals(RIGHT_WALL_COL - 2, slime.getCol(),
                "the slime should back away from the wall by one tile");
        assertEquals(1, slime.getRow(), "the slime must stay on its patrol row");
    }

    /**
     * Case 3: the slime remains stationary if both directions are blocked.
     *
     * <p>In the open interior no floor tile has walls on both sides, so this
     * rule is exercised on a freshly built slime placed on the top wall row,
     * where every horizontal neighbour is unwalkable. A single step must leave
     * it on the same tile (it only flips its facing).
     */
    @Test
    public void slimeStaysPutWhenBothDirectionsBlocked() {
        Dungeon d = new Dungeon();
        Slime slime = new Slime(0, 5, Slime.DIR_RIGHT);
        int rowBefore = slime.getRow();
        int colBefore = slime.getCol();
        assertFalse(d.isWalkable(0, colBefore + 1),
                "precondition: the tile ahead is blocked");
        assertFalse(d.isWalkable(0, colBefore - 1),
                "precondition: the tile behind is blocked");

        slime.step(d);

        assertEquals(rowBefore, slime.getRow(), "a fully blocked slime must not move off its row");
        assertEquals(colBefore, slime.getCol(), "a fully blocked slime must keep its column");
    }

    /**
     * Case 4: the ghost moves toward the player.
     *
     * <p>The ghost's interval is two, so two successful player turns make it
     * act exactly once. The player steps down and then back up, ending the
     * second turn on its starting tile, so the ghost cannot gain distance by
     * the player fleeing. When the ghost acts it must therefore end strictly
     * closer (in Manhattan distance) to the player than it started.
     */
    @Test
    public void ghostMovesTowardPlayer() {
        Dungeon d = new Dungeon();
        Ghost ghost = d.getGhost();
        int distanceBefore = dist(ghost.getRow(), ghost.getCol(),
                d.getPlayerRow(), d.getPlayerCol());

        // Turn 1 (odd): the ghost must not act yet. Turn 2 (even): it chases.
        assertTrue(d.movePlayer(1, 0), "first move should succeed");
        assertTrue(d.movePlayer(-1, 0), "second move should succeed");

        int distanceAfter = dist(ghost.getRow(), ghost.getCol(),
                d.getPlayerRow(), d.getPlayerCol());
        assertTrue(distanceAfter < distanceBefore,
                "after the ghost acts it should be closer to the player than before");
    }

    /**
     * Case 5: the ghost moves only on its scheduled turns.
     *
     * <p>The ghost's interval is two, so it must be frozen after the first
     * successful turn and may only step after the second.
     */
    @Test
    public void ghostMovesOnlyOnScheduledTurns() {
        Dungeon d = new Dungeon();
        Ghost ghost = d.getGhost();
        int startRow = ghost.getRow();
        int startCol = ghost.getCol();

        assertTrue(d.movePlayer(-1, 0), "first move should succeed");
        assertEquals(startRow, ghost.getRow(), "the ghost must not act on turn 1");
        assertEquals(startCol, ghost.getCol(), "the ghost must not act on turn 1");

        assertTrue(d.movePlayer(-1, 0), "second move should succeed");
        boolean acted = ghost.getRow() != startRow || ghost.getCol() != startCol;
        assertTrue(acted, "the ghost must act on turn 2");
    }

    /**
     * Case 6: the ghost does not enter walls.
     *
     * <p>A standalone ghost is seeded in the bottom-right interior corner, the
     * spot most likely to push it toward the border while chasing the centered
     * player. Every tile it lands on across several steps must be in-bounds
     * floor.
     */
    @Test
    public void ghostDoesNotEnterWalls() {
        Dungeon d = new Dungeon();
        Ghost ghost = new Ghost(d.getRows() - 2, d.getCols() - 2);

        for (int i = 0; i < 6; i++) {
            ghost.step(d);
            assertInsideAndWalkable(d, ghost.getRow(), ghost.getCol());
        }
    }

    /**
     * Case 7: unsuccessful player movement does not move enemies.
     *
     * <p>After both enemies have taken their scheduled steps, the player hammers
     * the model with illegal moves (a wall step, a zero move, and a diagonal).
     * Because the Dungeon skips the entire enemy-step block on a rejected move,
     * neither enemy may change position.
     */
    @Test
    public void unsuccessfulPlayerMovementDoesNotMoveEnemies() {
        Dungeon d = new Dungeon();
        // Walk to the top interior row so the next upward step hits a wall.
        while (d.movePlayer(-1, 0)) {
            // keep stepping up until the wall stops us
        }
        assertEquals(TileType.WALL,
                d.tileAt(d.getPlayerRow() - 1, d.getPlayerCol()),
                "precondition: the player is pressed against the top wall");

        int slimeRow = d.getSlime().getRow();
        int slimeCol = d.getSlime().getCol();
        int ghostRow = d.getGhost().getRow();
        int ghostCol = d.getGhost().getCol();

        assertFalse(d.movePlayer(-1, 0), "stepping into the wall must be rejected");
        assertFalse(d.movePlayer(0, 0), "a zero move must be rejected");
        assertFalse(d.movePlayer(1, 1), "a diagonal move must be rejected");

        assertEquals(slimeRow, d.getSlime().getRow(), "the slime must not move on a rejected turn");
        assertEquals(slimeCol, d.getSlime().getCol(), "the slime must not move on a rejected turn");
        assertEquals(ghostRow, d.getGhost().getRow(), "the ghost must not move on a rejected turn");
        assertEquals(ghostCol, d.getGhost().getCol(), "the ghost must not move on a rejected turn");
    }

    /**
     * Case 8: enemies remain inside the dungeon boundaries.
     *
     * <p>The player is shuffled back and forth across an interior row for many
     * turns, which lets both enemies act repeatedly. After every turn both the
     * slime and the ghost must still occupy an in-bounds, walkable tile. Once
     * the run would end (defeat or completion) there is nothing left to move,
     * so the loop simply stops checking.
     */
    @Test
    public void enemiesRemainInsideDungeonBoundaries() {
        Dungeon d = new Dungeon();
        final int turns = 30;
        int[][] deltas = {{0, 1}, {0, -1}, {-1, 0}, {1, 0}};

        for (int i = 0; i < turns; i++) {
            int[] step = deltas[i % deltas.length];
            d.movePlayer(step[0], step[1]);
            if (d.isDefeated() || d.isCompleted()) {
                break;
            }
            assertInsideAndWalkable(d, d.getSlime().getRow(), d.getSlime().getCol());
            assertInsideAndWalkable(d, d.getGhost().getRow(), d.getGhost().getCol());
        }
    }
}
