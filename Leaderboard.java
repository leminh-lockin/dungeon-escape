import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Leaderboard class
 * A small persistent high-score table that keeps the ten best runs by final
 * score, each paired with a player name. The table is stored as one plain-text
 * file whose location is supplied to the constructor, so tests can point it at
 * a throwaway path and never touch the real scores file.
 *
 * <p>Records are written one per line as {@code score<space>name}. Because the
 * score is a nonnegative integer and the parser splits on the first space only,
 * a name may contain further spaces without corrupting the file. On load, blank
 * lines and lines that do not parse to a nonnegative integer score are skipped
 * as malformed, and a missing or unreadable file simply yields an empty table.
 * On save, an unwritable target is swallowed so the game never crashes over its
 * high scores.
 *
 * <p>The ranking rule is descending by score. Ties are resolved stably so that
 * an entry already in the table stays above a newly added entry with the same
 * score (first-in-wins among equals). The table is capped at {@link #MAX_ENTRIES}
 * rows; adding a score that cannot make the cut leaves the table unchanged.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class Leaderboard {

    /** The maximum number of entries the table keeps. */
    public static final int MAX_ENTRIES = 10;

    /** The longest name accepted, inclusive; longer names are rejected. */
    public static final int MAX_NAME_LENGTH = 24;

    /**
     * The outcome of a leaderboard submission, so callers can give feedback
     * that matches what actually happened rather than always claiming success.
     */
    public enum SubmitResult {
        /** The entry was accepted AND successfully written to disk. */
        SAVED,
        /** The name and score were valid but the score is too low for the
         * top-ten board, so nothing was added or saved. */
        NOT_QUALIFIED,
        /** The name (or a negative score) failed validation; nothing changed.
         * The caller may let the player correct the name and try again. */
        INVALID_NAME,
        /** The entry made it into the in-memory table but the write to disk
         * failed (I/O error). A success message must NOT be shown. */
        SAVE_FAILED
    }

    // The file backing this table.
    private final Path file;

    // The current entries, kept sorted best-first.
    private final List<Entry> entries;

    /**
     * A single leaderboard record: a validated name and its final score.
     */
    public static final class Entry {
        private final String name;
        private final int score;

        Entry(String name, int score) {
            this.name = name;
            this.score = score;
        }

        /** @return the player name */
        public String getName() {
            return name;
        }

        /** @return the final score */
        public int getScore() {
            return score;
        }
    }

    /**
     * Creates a leaderboard backed by the given file path and immediately loads
     * any existing records from it.
     * @param file the file to read and write
     */
    public Leaderboard(Path file) {
        this.file = file;
        this.entries = new ArrayList<>();
        load();
    }

    /*
     * Reads the backing file if present, skipping blank and malformed lines so
     * a corrupt file can never crash startup. The re-loaded entries are sorted
     * into the canonical best-first, first-in-wins order regardless of the
     * order they happened to be stored in.
     */
    private void load() {
        if (file == null || !Files.isReadable(file)) {
            return;
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return;
        }
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }
            int split = line.indexOf(' ');
            if (split < 0) {
                continue; // malformed: no score/name separator
            }
            String scoreText = line.substring(0, split).trim();
            String name = line.substring(split + 1).trim();
            int score;
            try {
                score = Integer.parseInt(scoreText);
            } catch (NumberFormatException e) {
                continue; // malformed: non-integer score
            }
            // Apply the SAME name rules used at submit time (non-blank and
            // within the length cap) so a hand-edited/corrupt file cannot
            // smuggle in an invalid record, and skip nonnegative-but-invalid
            // scores exactly like submit does.
            if (score < 0 || !isValidName(name)) {
                continue; // invalid: negative score or fails name validation
            }
            // Reuse the validated insert path so ordering rules are identical
            // whether an entry arrives from a new run or a file reload.
            insertRanked(name, score);
        }
    }

    /**
     * Reports whether the given name is acceptable for the leaderboard: not
     * blank after trimming and no longer than {@link #MAX_NAME_LENGTH}.
     * @param name the proposed player name
     * @return true if the name is valid
     */
    public static boolean isValidName(String name) {
        if (name == null) {
            return false;
        }
        String trimmed = name.trim();
        return !trimmed.isEmpty() && trimmed.length() <= MAX_NAME_LENGTH;
    }

    /**
     * Attempts to record a finished run. The name must be valid and the score
     * nonnegative; otherwise the call is a no-op. A recorded entry is inserted
     * into the ranked table and, if the table changes, persisted to disk.
     * @param name the player's name
     * @param score the run's final (nonnegative) score
     * @return true if the entry was accepted into the table
     */
    public boolean submit(String name, int score) {
        SubmitResult result = submitScore(name, score);
        // "Accepted into the table" is true whether or not the disk write then
        // succeeded; callers that must distinguish persistence should use
        // submitScore directly.
        return result == SubmitResult.SAVED || result == SubmitResult.SAVE_FAILED;
    }

    /**
     * Attempts to record a finished run and reports the precise outcome so the
     * caller can display feedback matching what actually happened. A valid name
     * and nonnegative score are required; otherwise the table is unchanged and
     * the result is {@link SubmitResult#INVALID_NAME}. A qualifying entry that
     * cannot displace any stored entry yields
     * {@link SubmitResult#NOT_QUALIFIED} and nothing is persisted. When the
     * entry is added, the result reflects whether the write to disk succeeded
     * ({@link SubmitResult#SAVED}) or failed ({@link SubmitResult#SAVE_FAILED}).
     * @param name the player's name
     * @param score the run's final (nonnegative) score
     * @return the outcome of the submission attempt
     */
    public SubmitResult submitScore(String name, int score) {
        if (!isValidName(name) || score < 0) {
            return SubmitResult.INVALID_NAME;
        }
        boolean added = insertRanked(name.trim(), score);
        if (!added) {
            return SubmitResult.NOT_QUALIFIED;
        }
        return save() ? SubmitResult.SAVED : SubmitResult.SAVE_FAILED;
    }

    /*
     * Inserts a validated entry so the list stays best-first with first-in-wins
     * ties, then trims the list to the size cap. Returns true when the entry
     * actually made the table (it may be rejected if the table is full and the
     * score is lower than every current entry).
     */
    private boolean insertRanked(String name, int score) {
        // Find the first position whose score is strictly less than the new
        // one; placing here keeps ties ordered so earlier entries win.
        int position = 0;
        while (position < entries.size() && entries.get(position).score >= score) {
            position++;
        }
        boolean full = entries.size() >= MAX_ENTRIES;
        if (full && position >= MAX_ENTRIES) {
            return false; // not good enough to displace any stored entry
        }
        entries.add(position, new Entry(name, score));
        while (entries.size() > MAX_ENTRIES) {
            entries.remove(entries.size() - 1);
        }
        return true;
    }

    /*
     * Writes the current table to the backing file. Returns true only when the
     * write fully succeeded. An unwritable target (I/O error) or a silent write
     * failure is reported as false so callers can avoid claiming success, but it
     * never propagates an exception to crash the game.
     */
    private boolean save() {
        if (file == null) {
            return false;
        }
        try {
            if (file.getParent() != null) {
                Files.createDirectories(file.getParent());
            }
            try (PrintWriter writer = new PrintWriter(
                    Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
                for (Entry entry : entries) {
                    writer.println(entry.score + " " + entry.name);
                }
                // flush/close happens via try-with-resources; checkError
                // reveals any IOException that PrintWriter swallowed.
                writer.flush();
                return !writer.checkError();
            }
        } catch (IOException e) {
            // Do not crash the game over the leaderboard, but report failure.
            return false;
        }
    }

    /**
     * Returns an unmodifiable snapshot of the current ranked entries, best
     * first.
     * @return the leaderboard entries
     */
    public List<Entry> getEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /**
     * Returns the number of entries currently stored.
     * @return the entry count
     */
    public int size() {
        return entries.size();
    }
}
