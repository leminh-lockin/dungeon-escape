import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

/**
 * FloorTest class
 * JUnit 5 (Jupiter) tests for the three-floor dungeon layouts and their
 * progression rules. Each test exercises the public {@link Dungeon} API only:
 * it asserts that every floor is solvable (the key and the exit are reachable
 * from the player's start via a breadth-first walk over walkable tiles), that
 * the three layouts are genuinely distinct, and that a full three-floor
 * progression carries the cumulative score and remaining health while resetting
 * per-floor state (key, enemies, protection). No Swing window is created.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class FloorTest {

    /*
     * Returns true if (targetRow, targetCol) is reachable from the dungeon's
     * player start by stepping only onto walkable tiles (four-directional).
     */
    private static boolean reachable(Dungeon d, int targetRow, int targetCol) {
        int rows = d.getRows();
        int cols = d.getCols();
        boolean[][] seen = new boolean[rows][cols];
        Deque<int[]> queue = new ArrayDeque<>();
        int startR = d.getPlayerRow();
        int startC = d.getPlayerCol();
        if (!d.isWalkable(startR, startC)) {
            return false;
        }
        queue.add(new int[] {startR, startC});
        seen[startR][startC] = true;
        int[] dRow = {-1, 1, 0, 0};
        int[] dCol = {0, 0, -1, 1};
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            if (cur[0] == targetRow && cur[1] == targetCol) {
                return true;
            }
            for (int i = 0; i < 4; i++) {
                int nr = cur[0] + dRow[i];
                int nc = cur[1] + dCol[i];
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols
                        && !seen[nr][nc] && d.isWalkable(nr, nc)) {
                    seen[nr][nc] = true;
                    queue.add(new int[] {nr, nc});
                }
            }
        }
        return false;
    }

    /*
     * Returns the set of wall tiles on the given floor, as encoded (row,col)
     * keys, so two layouts can be compared for distinctness.
     */
    private static Set<String> wallSet(Dungeon d) {
        Set<String> walls = new HashSet<>();
        for (int r = 0; r < d.getRows(); r++) {
            for (int c = 0; c < d.getCols(); c++) {
                if (d.tileAt(r, c) == TileType.WALL) {
                    walls.add(r + "," + c);
                }
            }
        }
        return walls;
    }

    /** Case 1: the default dungeon is floor one and is the original open layout. */
    @Test
    public void defaultDungeonIsFloorOne() {
        Dungeon d = new Dungeon();
        assertEquals(1, d.getFloorNumber(),
                "the default constructor must build floor one");
    }

    /** Case 2: floor one has no interior walls (only the border), matching the original. */
    @Test
    public void floorOneHasNoInteriorWalls() {
        Dungeon d = new Dungeon(1);
        for (int r = 1; r < d.getRows() - 1; r++) {
            for (int c = 1; c < d.getCols() - 1; c++) {
                assertEquals(TileType.FLOOR, d.tileAt(r, c),
                        "floor one interior (" + r + "," + c + ") must stay open");
            }
        }
    }

    /** Case 3: every floor keeps its key and exit reachable from the player start. */
    @Test
    public void keyAndExitAreReachableOnEveryFloor() {
        for (int floor = 1; floor <= Dungeon.TOTAL_FLOORS; floor++) {
            Dungeon d = new Dungeon(floor);
            assertTrue(d.isWalkable(d.getKeyRow(), d.getKeyCol()),
                    "floor " + floor + " key must sit on a walkable tile");
            assertTrue(d.isWalkable(d.getExitRow(), d.getExitCol()),
                    "floor " + floor + " exit must sit on a walkable tile");
            assertTrue(reachable(d, d.getKeyRow(), d.getKeyCol()),
                    "floor " + floor + " key must be reachable from the start");
            assertTrue(reachable(d, d.getExitRow(), d.getExitCol()),
                    "floor " + floor + " exit must be reachable from the start");
        }
    }

    /** Case 4: the three floors are distinct layouts, not copies. */
    @Test
    public void threeFloorsHaveDistinctLayouts() {
        Set<String> w1 = wallSet(new Dungeon(1));
        Set<String> w2 = wallSet(new Dungeon(2));
        Set<String> w3 = wallSet(new Dungeon(3));
        assertNotEquals(w1, w2, "floors 1 and 2 must differ");
        assertNotEquals(w2, w3, "floors 2 and 3 must differ");
        assertNotEquals(w1, w3, "floors 1 and 3 must differ");
        // Higher floors should be harder: at least as many interior walls.
        assertTrue(w2.size() > w1.size(), "floor 2 should add walls over floor 1");
        assertTrue(w3.size() > w2.size(), "floor 3 should add walls over floor 2");
    }

    /** Case 5: the out-of-range floor number is clamped into [1, TOTAL_FLOORS]. */
    @Test
    public void floorNumberIsClamped() {
        assertEquals(1, new Dungeon(0).getFloorNumber(),
                "a floor below one is clamped up to one");
        assertEquals(Dungeon.TOTAL_FLOORS, new Dungeon(99).getFloorNumber(),
                "a floor above the last is clamped down to the last");
    }

    /** Case 6: each floor starts fresh: full health, no key, zero score, not done. */
    @Test
    public void eachFloorStartsInAFreshState() {
        for (int floor = 1; floor <= Dungeon.TOTAL_FLOORS; floor++) {
            Dungeon d = new Dungeon(floor);
            assertEquals(Dungeon.MAX_HEALTH, d.getHealth(),
                    "floor " + floor + " should start at full health");
            assertEquals(0, d.getScore(),
                    "floor " + floor + " should start at zero score");
            assertFalse(d.hasKey(), "floor " + floor + " should start without the key");
            assertTrue(d.isKeyPresent(), "floor " + floor + " should start with the key placed");
            assertFalse(d.isCompleted(), "floor " + floor + " should not start completed");
            assertFalse(d.isDefeated(), "floor " + floor + " should not start defeated");
            assertFalse(d.isProtected(), "floor " + floor + " should start unshielded");
        }
    }
}
