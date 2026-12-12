import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * LeaderboardTest class
 * JUnit 5 (Jupiter) tests for the persistent {@link Leaderboard}. Every test
 * injects a temporary file path (via {@code @TempDir}) so the real scores file
 * is never touched. The suite covers the three core "twist" behaviors and more:
 * descending ranking with first-in-wins ties, the strict ten-entry cap, and
 * survival of records across a simulated application restart (write, then a
 * brand-new {@code Leaderboard} reading the same file). It also checks name
 * validation, rejection of invalid submissions, skipping of malformed file
 * lines, graceful handling of a missing file, and that spaces inside names are
 * preserved.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class LeaderboardTest {

    /** Twist case 1: entries are ranked best-first with stable, first-in ties. */
    @Test
    public void entriesAreRankedDescendingWithStableTies(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("scores.txt"));
        lb.submit("Alice", 50);
        lb.submit("Bob", 120);
        lb.submit("Cara", 50);   // ties Alice; Alice was inserted first, so wins
        lb.submit("Dan", 90);

        List<Leaderboard.Entry> ranked = lb.getEntries();
        assertEquals(4, ranked.size());
        assertEquals("Bob", ranked.get(0).getName(), "the highest score ranks first");
        assertEquals(120, ranked.get(0).getScore());
        assertEquals("Dan", ranked.get(1).getName(), "second-highest next");
        // The two 50-point entries must appear, with Alice ahead of Cara.
        assertEquals("Alice", ranked.get(2).getName(),
                "among equal scores the earlier insertion must stay above");
        assertEquals("Cara", ranked.get(3).getName(),
                "a later equal-score entry ranks below the earlier one");
    }

    /** Twist case 2: only the ten best scores are kept, and weak ones are rejected. */
    @Test
    public void keepsOnlyTheTenBestScores(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("scores.txt"));
        // Add twelve entries with strictly decreasing scores 120..1.
        for (int i = 0; i < 12; i++) {
            lb.submit("P" + i, 120 - i);
        }
        assertEquals(Leaderboard.MAX_ENTRIES, lb.size(),
                "the table must never exceed ten entries");
        // The lowest two submitted (2 and 1) must have been evicted.
        List<Leaderboard.Entry> ranked = lb.getEntries();
        assertEquals(120, ranked.get(0).getScore(), "the best is retained");
        assertEquals(111, ranked.get(Leaderboard.MAX_ENTRIES - 1).getScore(),
                "the tenth-best is the last retained score");
        boolean anyBelow = ranked.stream().anyMatch(e -> e.getScore() < 111);
        assertFalse(anyBelow, "no entry below the top ten should survive");

        // A score too low to make the cut must be rejected entirely.
        assertFalse(lb.submit("Nobody", 5),
                "a score below every stored entry must not be accepted");
        assertEquals(Leaderboard.MAX_ENTRIES, lb.size(),
                "a rejected submission must not change the size");
    }

    /** Twist case 3: records survive a restart (a new Leaderboard on the same file). */
    @Test
    public void recordsPersistAcrossRestart(@TempDir Path dir) {
        Path file = dir.resolve("scores.txt");
        Leaderboard first = new Leaderboard(file);
        first.submit("Ada", 300);
        first.submit("Ben", 250);
        first.submit("Cy", 400);

        // Simulate closing and relaunching: a brand-new instance reading the
        // same file must reproduce the exact ranked table.
        Leaderboard second = new Leaderboard(file);
        List<Leaderboard.Entry> reloaded = second.getEntries();
        assertEquals(3, reloaded.size(), "all entries must reload");
        assertEquals("Cy", reloaded.get(0).getName(),
                "the best score must reload in first place");
        assertEquals(400, reloaded.get(0).getScore());
        assertEquals("Ada", reloaded.get(1).getName());
        assertEquals("Ben", reloaded.get(2).getName());
    }

    /** Case 4: blank, whitespace-only, and over-long names are rejected. */
    @Test
    public void invalidNamesAreRejected(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("scores.txt"));
        assertFalse(lb.submit("", 100), "an empty name must be rejected");
        assertFalse(lb.submit("   ", 100), "a whitespace-only name must be rejected");
        assertFalse(lb.submit(null, 100), "a null name must be rejected");
        String tooLong = "x".repeat(Leaderboard.MAX_NAME_LENGTH + 1);
        assertFalse(lb.submit(tooLong, 100), "an over-long name must be rejected");
        assertEquals(0, lb.size(), "no invalid submission may add an entry");
    }

    /** Case 5: negative scores are rejected as invalid runs. */
    @Test
    public void negativeScoresAreRejected(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("scores.txt"));
        assertFalse(lb.submit("Dee", -5), "a negative score must be rejected");
        assertEquals(0, lb.size(), "a negative score must not add an entry");
        // A zero score is valid and nonnegative, so it should be accepted.
        assertTrue(lb.submit("Zero", 0), "a zero score must be accepted");
        assertEquals(1, lb.size());
    }

    /** Case 6: malformed lines in an existing file are skipped without crashing. */
    @Test
    public void malformedFileLinesAreSkipped(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("scores.txt");
        String messy = String.join("\n",
                "200 GoodOne",        // valid
                "notanumber BadOne",  // malformed: non-integer score
                "-40 NegativeScore",  // malformed: negative score
                "",                   // blank
                "   ",                // whitespace only
                "noSpaceHere",        // malformed: no separator
                "100 MissingName  ",  // name trims to "MissingName"
                "150 Two Words");     // name may contain spaces
        Files.writeString(file, messy, StandardCharsets.UTF_8);

        Leaderboard lb = new Leaderboard(file);
        List<Leaderboard.Entry> ranked = lb.getEntries();
        // Only the three well-formed lines (200, 100, 150) should survive.
        assertEquals(3, ranked.size(), "exactly the valid lines must load");
        assertEquals(200, ranked.get(0).getScore());
        assertEquals("Two Words", ranked.get(1).getName(),
                "a name containing spaces must be preserved");
        assertEquals(150, ranked.get(1).getScore());
        assertEquals("MissingName", ranked.get(2).getName());
    }

    /** Case 7: a missing backing file simply yields an empty, usable table. */
    @Test
    public void missingFileStartsEmpty(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("does-not-exist.txt"));
        assertEquals(0, lb.size(), "a missing file must load as an empty table");
        assertTrue(lb.submit("First", 10),
                "an empty table must still accept a valid first entry");
        assertEquals(1, lb.size());
    }

    /** Case 8: an unwritable path must not crash the submit call. */
    @Test
    public void unwritableFileDoesNotCrash(@TempDir Path dir) throws IOException {
        // Point the "file" at an existing directory, which cannot be written as
        // a regular file; save() must swallow the I/O error quietly.
        Path notAFile = dir.resolve("a-directory");
        Files.createDirectory(notAFile);
        Leaderboard lb = new Leaderboard(notAFile);
        assertTrue(lb.submit("Robust", 999),
                "submit must still accept and rank the entry in memory");
        assertEquals(1, lb.size(), "the in-memory table reflects the entry");
    }

    /* ===== Issue 4: submit outcome reporting ===== */

    /** A valid, qualifying submission reports SAVED and writes the file. */
    @Test
    public void submitScoreReportsSavedAndPersists(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("scores.txt");
        Leaderboard lb = new Leaderboard(file);
        assertEquals(Leaderboard.SubmitResult.SAVED, lb.submitScore("Ada", 100),
                "a qualifying valid entry persisted to disk reports SAVED");
        assertTrue(Files.exists(file), "SAVED must have actually written the file");
        // The written line round-trips through a fresh load with the same score.
        Leaderboard reloaded = new Leaderboard(file);
        assertEquals(1, reloaded.size());
        assertEquals(100, reloaded.getEntries().get(0).getScore());
        assertEquals("Ada", reloaded.getEntries().get(0).getName());
    }

    /** A valid name but too-low score reports NOT_QUALIFIED and changes nothing. */
    @Test
    public void submitScoreReportsNotQualifiedForLowScore(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("scores.txt");
        Leaderboard lb = new Leaderboard(file);
        // Fill the board with ten strong scores so a weak one cannot qualify.
        for (int i = 0; i < Leaderboard.MAX_ENTRIES; i++) {
            lb.submitScore("P" + i, 1000 - i);
        }
        assertEquals(Leaderboard.SubmitResult.NOT_QUALIFIED, lb.submitScore("Weak", 5),
                "a score below every stored entry must report NOT_QUALIFIED");
        assertEquals(Leaderboard.MAX_ENTRIES, lb.size(),
                "a non-qualifying submit must not change the table");
    }

    /** A blank or over-long name reports INVALID_NAME and adds nothing. */
    @Test
    public void submitScoreReportsInvalidName(@TempDir Path dir) {
        Leaderboard lb = new Leaderboard(dir.resolve("scores.txt"));
        assertEquals(Leaderboard.SubmitResult.INVALID_NAME, lb.submitScore("", 100),
                "an empty name must report INVALID_NAME");
        assertEquals(Leaderboard.SubmitResult.INVALID_NAME,
                lb.submitScore("   ", 100), "a whitespace-only name must report INVALID_NAME");
        assertEquals(Leaderboard.SubmitResult.INVALID_NAME,
                lb.submitScore(null, 100), "a null name must report INVALID_NAME");
        assertEquals(Leaderboard.SubmitResult.INVALID_NAME,
                lb.submitScore("x".repeat(Leaderboard.MAX_NAME_LENGTH + 1), 100),
                "an over-long name must report INVALID_NAME");
        assertEquals(Leaderboard.SubmitResult.INVALID_NAME, lb.submitScore("Dee", -1),
                "a negative score must report INVALID_NAME");
        assertEquals(0, lb.size(), "no invalid submit may add an entry");
    }

    /** When the disk write fails, the result is SAVE_FAILED, never SAVED. */
    @Test
    public void submitScoreReportsSaveFailureOnUnwritablePath(@TempDir Path dir)
            throws IOException {
        // A directory cannot be opened as a regular file, so save() returns false
        // and the outcome is a save failure even though the entry ranked in memory.
        Path notAFile = dir.resolve("a-directory");
        Files.createDirectory(notAFile);
        Leaderboard lb = new Leaderboard(notAFile);
        assertEquals(Leaderboard.SubmitResult.SAVE_FAILED, lb.submitScore("Robust", 999),
                "a failed write must report SAVE_FAILED, never SAVED");
        assertEquals(1, lb.size(),
                "SAVE_FAILED still ranks the entry in memory but is not a success");
    }

    /* ===== Issue 5: load-time validation shares submit rules ===== */

    /** Names loaded from the file are validated with the SAME rules as submit. */
    @Test
    public void loadIgnoresNamesThatFailValidation(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("scores.txt");
        String tooLong = "z".repeat(Leaderboard.MAX_NAME_LENGTH + 1);
        String contents = String.join("\n",
                "100 GoodName",   // valid
                "200 " + tooLong, // invalid: exceeds MAX_NAME_LENGTH
                "300    ");        // invalid: whitespace-only name
        Files.writeString(file, contents, StandardCharsets.UTF_8);

        Leaderboard lb = new Leaderboard(file);
        List<Leaderboard.Entry> ranked = lb.getEntries();
        assertEquals(1, ranked.size(),
                "loaded names failing the shared validation must be ignored");
        assertEquals("GoodName", ranked.get(0).getName());
        assertEquals(100, ranked.get(0).getScore());
    }

    /** Loading preserves descending order, first-in-wins ties, and the 10 cap. */
    @Test
    public void loadPreservesOrderTiesAndCap(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("scores.txt");
        // Lines in unsorted file order, two of them tied at 50, twelve total
        // (more than the cap) so the two lowest must be dropped on load.
        String contents = String.join("\n",
                "50 Early",    // first-in file among the 50-tie -> wins the tie
                "300 Top",
                "150 Mid",
                "50 Late",     // tied with Early but listed after it
                "10 A",        // below the cut -> evicted by the ten-cap
                "20 B",        // below the cut -> evicted by the ten-cap
                "999 Overflow",
                "250 Second",
                "200 Third",
                "100 Fourth",
                "80 Fifth",
                "60 Sixth");
        Files.writeString(file, contents, StandardCharsets.UTF_8);

        Leaderboard lb = new Leaderboard(file);
        List<Leaderboard.Entry> ranked = lb.getEntries();
        assertEquals(Leaderboard.MAX_ENTRIES, ranked.size(),
                "loading must never exceed the ten-entry cap");
        // Descending order is preserved across load.
        for (int i = 1; i < ranked.size(); i++) {
            assertTrue(ranked.get(i - 1).getScore() >= ranked.get(i).getScore(),
                    "loaded entries must be ordered best-first");
        }
        assertEquals(999, ranked.get(0).getScore(), "the highest score ranks first");
        // The two evicted (10 and 20) must be gone: the tenth must be 50.
        assertEquals(50, ranked.get(Leaderboard.MAX_ENTRIES - 1).getScore(),
                "the lowest surviving score is the tenth-best");
        // First-in-wins among the 50-tie, in file order: Early before Late.
        int earlyIdx = indexOfName(ranked, "Early");
        int lateIdx = indexOfName(ranked, "Late");
        assertTrue(earlyIdx >= 0 && lateIdx >= 0, "both tied entries must be present");
        assertTrue(earlyIdx < lateIdx,
                "the earlier-listed tied entry must rank above the later one");
        // The evicted low scores are absent.
        assertEquals(-1, indexOfName(ranked, "A"), "a score below the top ten is dropped");
        assertEquals(-1, indexOfName(ranked, "B"), "a score below the top ten is dropped");
    }

    /* Finds the rank position of a name, or -1 if absent. */
    private static int indexOfName(List<Leaderboard.Entry> ranked, String name) {
        for (int i = 0; i < ranked.size(); i++) {
            if (ranked.get(i).getName().equals(name)) {
                return i;
            }
        }
        return -1;
    }
}
