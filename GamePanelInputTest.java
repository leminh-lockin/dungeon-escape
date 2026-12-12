import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.AbstractAction;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * GamePanelInputTest class
 * Headless JUnit 5 tests for the keyboard-input routing in {@link GamePanel},
 * covering the fix for the leaderboard name-entry conflict (ISSUE 3): while the
 * player is typing their name on the victory screen, the {@code R}/{@code r}
 * key must be treated as a normal character (appended to the name) and must NOT
 * restart the run; outside name entry, {@code R}/{@code r} must still restart.
 *
 * <p>No Swing window is shown. Each test drives a real {@link GameSession} to
 * an end screen through the genuine move/completion path (the same seams
 * {@link GameSessionTest} uses), wraps it in a real {@link GamePanel}, and
 * replays an {@code R} press the way the live app does: {@code Main}'s
 * {@code KeyListener} forwards the typed character into
 * {@link GamePanel#handleTypedChar} (the {@code keyTyped} phase) while the
 * panel's {@code RESTART} key binding fires from its {@code ActionMap} (the
 * {@code keyPressed} phase). Asserting on the session state and the name
 * buffer then proves which subsystem consumed the key.
 *
 * @author Le Minh Loc
 * @version December 12, 2026
 */
public class GamePanelInputTest {

    /*
     * Temp directories created by this test instance (each JUnit 5 test runs on
     * its own instance). Every temp resource produced through newTempDir is
     * recorded here so @AfterEach can delete it even if an assertion fails,
     * preventing leaked temp dirs/files. None of these ever resolve to the real
     * workspace ./scores.txt, so the live leaderboard is never touched.
     */
    private final List<Path> tempDirs = new ArrayList<>();

    /* Creates a temp directory and registers it for reliable cleanup. */
    private Path newTempDir(String prefix) throws IOException {
        Path dir = Files.createTempDirectory(prefix);
        tempDirs.add(dir);
        return dir;
    }

    /*
     * Removes every temp directory created during the current test (and all of
     * its contents, including any nested files/dirs) after the test finishes,
     * regardless of pass/fail.
     */
    @AfterEach
    void cleanUpTempDirs() {
        for (Path dir : tempDirs) {
            if (!Files.exists(dir)) {
                continue;
            }
            try (var paths = Files.walk(dir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(p -> {
                    try {
                        Files.deleteIfExists(p);
                    } catch (IOException ignored) {
                        // best-effort cleanup; nothing actionable here
                    }
                });
            } catch (IOException ignored) {
                // best-effort cleanup; nothing actionable here
            }
        }
        tempDirs.clear();
    }

    /*
     * Drives the session's active floor to a genuine completion, mirroring the
     * helper in GameSessionTest so an end state is reached through the real
     * progression logic rather than a shortcut.
     */
    private static void completeCurrentFloor(GameSession s) {
        Dungeon d = s.getDungeon();
        d.setPlayerForTesting(d.getKeyRow() - 1, d.getKeyCol());
        assertTrue(d.movePlayer(1, 0), "stepping onto the key tile must succeed");
        assertTrue(d.hasKey(), "the player must hold the key after collecting it");
        d.setPlayerForTesting(d.getExitRow(), d.getExitCol() - 1);
        assertTrue(s.move(0, 1), "stepping onto the unlocked exit must succeed");
    }

    /*
     * Returns a session driven to an eligible victory (all three floors cleared
     * honestly, no skip).
     */
    private static GameSession eligibleVictorySession() {
        GameSession s = new GameSession();
        s.startNewRun();
        completeCurrentFloor(s); // floor 2
        completeCurrentFloor(s); // floor 3
        completeCurrentFloor(s); // victory
        assertEquals(GameSession.STATE_VICTORY, s.getState(),
                "precondition: the honest run should have won");
        assertTrue(s.isEligibleForLeaderboard(),
                "precondition: an unskipped run is leaderboard-eligible");
        return s;
    }

    /*
     * A leaderboard backed by a file in a throwaway temp directory, so tests
     * never touch the real scores.txt. The directory is registered for cleanup
     * in @AfterEach.
     */
    private Leaderboard tempLeaderboard() throws Exception {
        Path dir = newTempDir("de-lb-");
        return new Leaderboard(dir.resolve("scores.txt"));
    }

    /*
     * Fires the panel's RESTART key binding exactly as Swing would when the R
     * key is pressed (the keyPressed phase).
     */
    private static void fireRestart(GamePanel panel) {
        AbstractAction restart =
                (AbstractAction) panel.getActionMap().get("RESTART");
        assertNotNull(restart, "the panel must register a RESTART action");
        restart.actionPerformed(
                new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, "RESTART"));
    }

    /*
     * Types a printable character through the same path Main's KeyListener uses
     * (the keyTyped phase), returning whether name entry consumed it.
     */
    private static boolean typeChar(GamePanel panel, char c) {
        return panel.handleTypedChar(c, KeyEvent.VK_UNDEFINED, false, false);
    }

    /**
     * ISSUE 3 core case: typing the name "Racer" must land every letter,
     * including both R and r, in the name buffer, and must never restart the
     * run despite R being wired to the RESTART binding.
     */
    @Test
    public void pressingRWhileEnteringNameAppendsItAndDoesNotRestart() throws Exception {
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, tempLeaderboard());

        assertTrue(panel.isInNameEntry(),
                "a fresh eligible victory should be in name-entry mode");
        assertEquals(GameSession.STATE_VICTORY, s.getState());

        // Replay each keystroke as the app does: keyTyped feeds the character
        // to the buffer, and the same physical R/r key press also fires the
        // RESTART action on the keyPressed phase.
        for (char c : "Racer".toCharArray()) {
            assertTrue(typeChar(panel, c),
                    "every name character must be consumed by name entry");
            fireRestart(panel); // harmless no-op during name entry (post-fix)
        }

        assertEquals("Racer", panel.nameBufferForTesting(),
                "the full name, R/r included, must accumulate in the buffer");
        assertEquals(GameSession.STATE_VICTORY, s.getState(),
                "typing R/r during name entry must never restart the run");
        assertTrue(panel.isInNameEntry(),
                "name entry must still be active after typing");
    }

    /**
     * Spaces, Backspace and Enter keep working during name entry; once the
     * score is saved (name entry ends), R restarts again.
     */
    @Test
    public void nameEntryHandlesSpaceBackspaceEnterThenRestartWorksAfterSave() throws Exception {
        Leaderboard board = tempLeaderboard();
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, board);

        // A leading space is a printable, non-control char and should append.
        assertTrue(typeChar(panel, ' '), "space should be appended during name entry");
        assertEquals(" ", panel.nameBufferForTesting());
        // Backspace removes it.
        assertTrue(panel.handleTypedChar('\b', KeyEvent.VK_BACK_SPACE, false, true),
                "backspace should be consumed by name entry");
        assertEquals("", panel.nameBufferForTesting(),
                "backspace should delete the space");

        // Build a valid name and save it with Enter.
        for (char c : "Racer".toCharArray()) {
            typeChar(panel, c);
        }
        assertEquals("Racer", panel.nameBufferForTesting());
        assertTrue(panel.handleTypedChar('\n', KeyEvent.VK_ENTER, true, false),
                "enter should be consumed by name entry");

        assertEquals(1, board.size(), "submitting a valid name records one entry");
        assertEquals("Racer", board.getEntries().get(0).getName(),
                "the submitted name must include the typed R/r letters");
        assertFalse(panel.isInNameEntry(),
                "name entry must end once the score is recorded");
        assertTrue(panel.shouldRestart(),
                "after saving, R should be free to restart");

        fireRestart(panel);
        assertEquals(GameSession.STATE_PLAYING, s.getState(),
                "R must restart once name entry is finished");
    }

    /**
     * Restart controls still work at a defeat screen, where name entry is never
     * active.
     */
    @Test
    public void restartWorksAtDefeatScreen() throws Exception {
        GameSession s = new GameSession();
        s.startNewRun();
        Dungeon d = s.getDungeon();
        d.setHealthForTesting(1);
        int targetRow = d.getPlayerRow() + 1;
        int targetCol = d.getPlayerCol();
        d.getGhost().setTileForTesting(targetRow, targetCol);
        s.move(1, 0); // lethal contact -> defeat
        assertEquals(GameSession.STATE_DEFEAT, s.getState(),
                "precondition: the run should be in defeat");

        GamePanel panel = new GamePanel(s, tempLeaderboard());
        assertFalse(panel.isInNameEntry(), "the defeat screen is never in name entry");
        assertTrue(panel.shouldRestart(), "R must restart from the defeat screen");
        fireRestart(panel);
        assertEquals(GameSession.STATE_PLAYING, s.getState(),
                "R restarts the run from the defeat screen");
    }

    /**
     * During name entry the restart predicate is false, so the RESTART binding
     * is a no-op; this documents the exact guard the fix relies on, and shows
     * a non-R printable char is likewise routed to the buffer.
     */
    @Test
    public void shouldRestartIsFalseDuringNameEntry() throws Exception {
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, tempLeaderboard());

        assertTrue(panel.isInNameEntry());
        assertFalse(panel.shouldRestart(),
                "the RESTART guard must be suppressed while entering a name");
        assertTrue(typeChar(panel, 'x'),
                "a printable char should be consumed by name entry");
        assertEquals("x", panel.nameBufferForTesting());
    }

    /* ===== Issue 4: submission feedback + duplicate prevention ===== */

    /* Presses Enter through the same path Main's KeyListener uses. */
    private static void pressEnter(GamePanel panel) {
        panel.handleTypedChar('\n', KeyEvent.VK_ENTER, true, false);
    }

    /* Types a whole name one character at a time. */
    private static void typeName(GamePanel panel, String name) {
        for (char c : name.toCharArray()) {
            typeChar(panel, c);
        }
    }

    /**
     * A valid, qualifying name saved to a writable leaderboard shows the success
     * message, ends name entry, and a second Enter must NOT add a duplicate.
     */
    @Test
    public void successfulSubmitShowsSavedMessageAndBlocksDuplicate() throws Exception {
        Leaderboard board = tempLeaderboard();
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, board);

        typeName(panel, "Hero");
        pressEnter(panel);

        assertEquals(1, board.size(), "the first Enter records exactly one entry");
        assertEquals("Score saved to the leaderboard!", panel.submitFeedbackForTesting(),
                "a persisted save reports the success message");
        assertFalse(panel.submitFeedbackIsErrorForTesting(),
                "a successful save is not an error");
        assertFalse(panel.isInNameEntry(),
                "name entry ends after a recorded save");

        // Pressing Enter again (and typing more) must not double-record.
        pressEnter(panel);
        typeName(panel, "Ghost");
        pressEnter(panel);
        assertEquals(1, board.size(),
                "a second submit must not add a duplicate entry after the score is recorded");
        assertEquals("Hero", board.getEntries().get(0).getName(),
                "the first recorded entry must be the one kept");
    }

    /**
     * An invalid (blank) name is rejected: name entry stays active for a retry,
     * an error is shown, nothing is saved, and no success message appears.
     */
    @Test
    public void invalidNameSubmitShowsErrorAndStaysEditable() throws Exception {
        Leaderboard board = tempLeaderboard();
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, board);

        // Enter with an empty buffer -> invalid name.
        pressEnter(panel);

        assertEquals(0, board.size(), "an invalid name must not save anything");
        assertTrue(panel.isInNameEntry(),
                "an invalid name leaves name entry active so the player can retry");
        assertTrue(panel.submitFeedbackIsErrorForTesting(),
                "an invalid name surfaces as an error, not success");
        assertTrue(panel.submitFeedbackForTesting().startsWith("Invalid name"),
                "the message must be the distinct invalid-name message");

        // A retry with a valid name now succeeds.
        typeName(panel, "Retry");
        pressEnter(panel);
        assertEquals(1, board.size(), "the corrected name is recorded on retry");
        assertFalse(panel.submitFeedbackIsErrorForTesting(),
                "a successful retry reports non-error feedback");
    }

    /**
     * When persistence fails (unwritable path), the panel must NOT show a success
     * message; it shows a distinct save-failure error and blocks a duplicate.
     */
    @Test
    public void failedSaveDoesNotReportSuccess() throws Exception {
        // Back the leaderboard by a directory so every write fails at the OS level.
        Path dir = newTempDir("de-lb-fail-");
        Path notAFile = dir.resolve("a-directory");
        Files.createDirectory(notAFile);
        Leaderboard board = new Leaderboard(notAFile);
        GameSession s = eligibleVictorySession();
        GamePanel panel = new GamePanel(s, board);

        typeName(panel, "Robust");
        pressEnter(panel);

        assertNotEquals("Score saved to the leaderboard!", panel.submitFeedbackForTesting(),
                "a failed save must never display the success message");
        assertTrue(panel.submitFeedbackIsErrorForTesting(),
                "a failed save surfaces as an error");
        assertTrue(panel.submitFeedbackForTesting().contains("save"),
                "the message should mention the save failure");
        assertFalse(panel.isInNameEntry(),
                "a save-failure outcome is still recorded (no duplicate) for this run");

        pressEnter(panel); // second Enter must be blocked
        assertEquals(1, board.size(),
                "a blocked re-submit keeps only the single in-memory entry");
    }
}
