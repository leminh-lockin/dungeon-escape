import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * GamePanel class
 * The Swing drawing surface and input controller for a full multi-floor run.
 * It renders the current {@link GameSession} (which owns the active
 * {@link Dungeon} floor, the cumulative score, and the run state) and forwards
 * the player's keystrokes to it. All game rules live in the model; this class
 * only reads state, paints it with Java2D, and reacts to input.
 *
 * <p>Rendering is state-machine driven: the title screen, an active floor (with
 * a score/health/floor/key HUD), and the distinct victory and defeat end
 * screens are each painted according to {@link GameSession#getState()}. An
 * independent {@link Timer} only requests repaints so the player and the slime
 * show a looping, appearance-changing animation; the timer never advances game
 * turns, which happen solely in response to movement keys.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
class GamePanel extends JPanel {

    /** Pixel size of a single square tile. */
    public static final int TILE_SIZE = 48;

    /** Pixel height of the heads-up display drawn above the dungeon grid. */
    public static final int HUD_HEIGHT = 40;

    // The high-level run controller this panel renders and drives. It is
    // replaced (not mutated to the title state) when the player presses Esc,
    // because GameSession only enters the title state before its first run.
    private GameSession session;

    // The persistent high-score table, shared with the end-of-run name entry.
    private final Leaderboard leaderboard;

    // The current animation frame, advanced by the repaint timer only. It is
    // used to vary the player's and slime's appearance every few frames so the
    // sprites visibly animate without touching game logic.
    private int frame = 0;

    // The player's in-progress name entry on an end screen (eligible runs).
    private StringBuilder nameBuffer = new StringBuilder();

    // True once a finished run's score has been handled by a submit (saved,
    // non-qualifying, or a failed save). It gates re-submission so pressing
    // Enter again cannot add a second entry or re-save. A rejected INVALID_NAME
    // does NOT set this, so the player can fix the name and try again.
    private boolean scoreRecorded = false;

    // The outcome message shown after a submit attempt (null until one occurs).
    private String submitFeedback = null;

    // True when submitFeedback reports a failure and should render as an error.
    private boolean submitFeedbackIsError = false;

    // Colors used across the board and HUD.
    private static final Color FLOOR_COLOR = Color.decode("#3a3a4d");
    private static final Color FLOOR_COLOR_ALT = Color.decode("#42425a");
    private static final Color WALL_COLOR = Color.decode("#8a5a2b");
    private static final Color WALL_EDGE_COLOR = Color.decode("#5e3d1c");
    private static final Color PLAYER_COLOR = Color.decode("#ffd23f");
    private static final Color PLAYER_EDGE_COLOR = Color.decode("#a9781a");
    private static final Color PLAYER_FACE_COLOR = Color.decode("#3a2a00");
    private static final Color COIN_COLOR = Color.decode("#f5b400");
    private static final Color COIN_EDGE_COLOR = Color.decode("#7a5200");
    private static final Color KEY_COLOR = Color.decode("#d4af37");
    private static final Color KEY_EDGE_COLOR = Color.decode("#6e5410");
    private static final Color EXIT_LOCKED_COLOR = Color.decode("#7a2e2e");
    private static final Color EXIT_LOCKED_EDGE = Color.decode("#2a0f0f");
    private static final Color EXIT_UNLOCKED_COLOR = Color.decode("#2ecc71");
    private static final Color EXIT_UNLOCKED_EDGE = Color.decode("#146b3a");
    private static final Color GRID_COLOR = Color.decode("#26262f");
    private static final Color HUD_BG_COLOR = Color.decode("#15151c");
    private static final Color HUD_TEXT_COLOR = Color.decode("#ffd23f");
    private static final Color KEY_HELD_COLOR = Color.decode("#2ecc71");
    private static final Color OVERLAY_BG = new Color(0, 0, 0, 220);
    private static final Color TITLE_TEXT_COLOR = Color.decode("#ffd23f");
    private static final Color SUBTLE_TEXT_COLOR = Color.decode("#c8c8d8");
    private static final Color SLIME_COLOR = Color.decode("#3ddc5a");
    private static final Color SLIME_DARK_COLOR = Color.decode("#2fae46");
    private static final Color SLIME_EDGE_COLOR = Color.decode("#1f7a33");
    private static final Color SLIME_EYE_COLOR = Color.decode("#10231a");
    private static final Color GHOST_COLOR = Color.decode("#dceffb");
    private static final Color GHOST_EDGE_COLOR = Color.decode("#7fb4d6");
    private static final Color GHOST_EYE_COLOR = Color.decode("#1b3a52");
    private static final Color HEART_FULL_COLOR = Color.decode("#ff4d5e");
    private static final Color HEART_EMPTY_COLOR = Color.decode("#3a2530");
    private static final Color HEART_EDGE_COLOR = Color.decode("#7a1f2a");
    private static final Color SHIELD_COLOR = Color.decode("#36c5ff");
    private static final Color DEFEAT_TEXT_COLOR = Color.decode("#ff5566");
    private static final Color VICTORY_TEXT_COLOR = Color.decode("#2ecc71");
    private static final Color CURSOR_COLOR = Color.decode("#ffffff");

    /** Milliseconds between animation repaints. */
    private static final int ANIMATION_DELAY_MS = 140;

    /** How many animation ticks a single sprite frame lasts. */
    private static final int TICKS_PER_FRAME = 2;

    /**
     * Creates a panel that renders the given session and records scores into
     * the given leaderboard.
     * @param model the run session to draw and drive
     * @param board the persistent leaderboard for finished runs
     */
    public GamePanel(GameSession model, Leaderboard board) {
        this.session = model;
        this.leaderboard = board;
        setFocusable(true);
        setBackground(GRID_COLOR);
        setPreferredSize(new Dimension(
                Dungeon.COLS * TILE_SIZE,
                HUD_HEIGHT + Dungeon.ROWS * TILE_SIZE));
        setupKeyBindings();

        // The animation timer only repaints; it never advances turns.
        Timer timer = new Timer(ANIMATION_DELAY_MS, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                frame++;
                repaint();
            }
        });
        timer.start();
    }

    /*
     * Registers Swing key bindings for movement (WASD + arrows), run control
     * (Enter to start, R to restart, Esc to the title, N to skip a floor), and
     * name entry on an end screen.
     */
    private void setupKeyBindings() {
        InputMap im = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();

        bindMove(im, am, "UP", KeyEvent.VK_UP, -1, 0);
        bindMove(im, am, "DOWN", KeyEvent.VK_DOWN, 1, 0);
        bindMove(im, am, "LEFT", KeyEvent.VK_LEFT, 0, -1);
        bindMove(im, am, "RIGHT", KeyEvent.VK_RIGHT, 0, 1);
        bindMove(im, am, "UP_W", KeyEvent.VK_W, -1, 0);
        bindMove(im, am, "DOWN_S", KeyEvent.VK_S, 1, 0);
        bindMove(im, am, "LEFT_A", KeyEvent.VK_A, 0, -1);
        bindMove(im, am, "RIGHT_D", KeyEvent.VK_D, 0, 1);

        bindAction(im, am, "START", KeyEvent.VK_ENTER, new Runnable() {
            @Override
            public void run() {
                if (session.getState() == GameSession.STATE_TITLE) {
                    session.startNewRun();
                    resetEndScreenState();
                }
            }
        });
        bindAction(im, am, "RESTART", KeyEvent.VK_R, new Runnable() {
            @Override
            public void run() {
                // Restart on R/r at an end screen, EXCEPT while the player is
                // typing their leaderboard name: during name entry the key
                // belongs to the name buffer (see handleTypedChar), not to
                // run-control, so it must not also restart the game.
                if (shouldRestart()) {
                    session.startNewRun();
                    resetEndScreenState();
                }
            }
        });
        bindAction(im, am, "TITLE", KeyEvent.VK_ESCAPE, new Runnable() {
            @Override
            public void run() {
                // From any non-title state, return to the title screen by
                // installing a fresh session (which begins in the title state).
                session = new GameSession();
                resetEndScreenState();
            }
        });
        bindAction(im, am, "SKIP", KeyEvent.VK_N, new Runnable() {
            @Override
            public void run() {
                if (session.getState() == GameSession.STATE_PLAYING) {
                    session.skipFloor();
                }
            }
        });
    }

    /*
     * Clears the transient end-screen name entry state.
     */
    private void resetEndScreenState() {
        nameBuffer = new StringBuilder();
        scoreRecorded = false;
        submitFeedback = null;
        submitFeedbackIsError = false;
    }

    // Exposes the in-progress name buffer for tests that verify key routing.
    String nameBufferForTesting() {
        return nameBuffer.toString();
    }

    /*
     * True while the player is typing their leaderboard name on the victory
     * end screen: the run is won, the score is eligible for the leaderboard,
     * and it has not yet been recorded. During this window printable keys
     * (including R/r) must go to the name buffer rather than to run controls.
     */
    boolean isInNameEntry() {
        return session.getState() == GameSession.STATE_VICTORY
                && session.isEligibleForLeaderboard()
                && !scoreRecorded;
    }

    /*
     * Whether an R/r key press should start a new run: at a finished end
     * screen (victory or defeat) but never while the name-entry prompt is
     * active, so that typing an "R" into a name does not restart the game.
     */
    boolean shouldRestart() {
        return !isInNameEntry()
                && (session.getState() == GameSession.STATE_VICTORY
                        || session.getState() == GameSession.STATE_DEFEAT);
    }

    /*
     * Binds a single key to an action that attempts the given move and repaints
     * only when the move succeeds. Movement is ignored unless the session is
     * actively playing (GameSession.move enforces this), so the title and end
     * screens cannot advance the game.
     */
    private void bindMove(InputMap im, ActionMap am, String action,
                          int key, int dRow, int dCol) {
        im.put(KeyStroke.getKeyStroke(key, 0), action);
        am.put(action, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleMovementKey(dRow, dCol);
            }
        });
    }

    /*
     * Shared handler for any directional key: on an end screen it does nothing
     * to the run, while during play it forwards the move and, if that move ends
     * the run, prompts for a name.
     */
    private void handleMovementKey(int dRow, int dCol) {
        if (session.getState() != GameSession.STATE_PLAYING) {
            return;
        }
        session.move(dRow, dCol);
        repaint();
    }

    /*
     * Binds a single key to an arbitrary runnable action and repaints after it.
     */
    private void bindAction(InputMap im, ActionMap am, String action,
                            int key, final Runnable body) {
        im.put(KeyStroke.getKeyStroke(key, 0), action);
        am.put(action, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                body.run();
                repaint();
            }
        });
    }

    /**
     * Paints the current screen: the title, an active floor, or an end screen.
     * @param g the graphics context
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(
                RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        switch (session.getState()) {
            case GameSession.STATE_TITLE:
                drawTitleScreen(g2);
                break;
            case GameSession.STATE_PLAYING:
                drawFloor(g2);
                break;
            case GameSession.STATE_VICTORY:
                drawFloor(g2);
                drawEndScreen(g2, true);
                break;
            case GameSession.STATE_DEFEAT:
                drawFloor(g2);
                drawEndScreen(g2, false);
                break;
            default:
                break;
        }
    }

    /*
     * Paints the title screen: game name, goal, controls, a start prompt, and
     * the current top-ten leaderboard.
     */
    private void drawTitleScreen(Graphics2D g2) {
        int w = getWidth();
        int h = getHeight();
        g2.setColor(GRID_COLOR);
        g2.fillRect(0, 0, w, h);

        g2.setColor(TITLE_TEXT_COLOR);
        g2.setFont(getFont().deriveFont(Font.BOLD, 40f));
        String title = "DUNGEON ESCAPE";
        drawCentered(g2, title, w / 2, 80);

        g2.setColor(SUBTLE_TEXT_COLOR);
        g2.setFont(getFont().deriveFont(Font.PLAIN, 16f));
        drawCentered(g2, "Grab the key, dodge the monsters, and reach the exit.",
                w / 2, 120);
        drawCentered(g2, "Clear all three floors to escape the dungeon.",
                w / 2, 144);

        g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
        g2.setColor(HUD_TEXT_COLOR);
        drawCentered(g2, "Controls", w / 2, 190);
        g2.setFont(getFont().deriveFont(Font.PLAIN, 14f));
        g2.setColor(SUBTLE_TEXT_COLOR);
        drawCentered(g2, "Move: Arrow keys or WASD", w / 2, 214);
        drawCentered(g2, "Start: Enter    Restart: R    Title: Esc", w / 2, 236);
        drawCentered(g2, "Grader skip floor: N (skips are not scored)", w / 2, 258);

        // Blinking start prompt using the animation frame.
        if ((frame / TICKS_PER_FRAME) % 2 == 0) {
            g2.setFont(getFont().deriveFont(Font.BOLD, 20f));
            g2.setColor(TITLE_TEXT_COLOR);
            drawCentered(g2, "Press ENTER to start", w / 2, 300);
        }

        drawLeaderboard(g2, w / 2, 340, "Top Ten Scores");
    }

    /*
     * Paints the ranked leaderboard (or a placeholder when empty), centered
     * horizontally at the given y baseline.
     */
    private void drawLeaderboard(Graphics2D g2, int centerX, int startY,
                                 String header) {
        g2.setFont(getFont().deriveFont(Font.BOLD, 16f));
        g2.setColor(TITLE_TEXT_COLOR);
        drawCentered(g2, header, centerX, startY);

        g2.setFont(getFont().deriveFont(Font.PLAIN, 13f));
        List<Leaderboard.Entry> entries = leaderboard.getEntries();
        int rowY = startY + 24;
        if (entries.isEmpty()) {
            g2.setColor(SUBTLE_TEXT_COLOR);
            drawCentered(g2, "No scores yet", centerX, rowY);
            return;
        }
        int rank = 1;
        for (Leaderboard.Entry entry : entries) {
            String line = rank + ". " + entry.getName() + "  -  " + entry.getScore();
            g2.setColor(rank <= 3 ? TITLE_TEXT_COLOR : SUBTLE_TEXT_COLOR);
            drawCentered(g2, line, centerX, rowY);
            rowY += 20;
            rank++;
        }
    }

    /*
     * Paints the active floor: HUD, tiles, exit, coins, key, enemies, and the
     * player.
     */
    private void drawFloor(Graphics2D g2) {
        Dungeon dungeon = session.getDungeon();
        drawHud(g2, dungeon);

        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                drawTile(g2, row, col, dungeon.tileAt(row, col));
            }
        }
        drawExit(g2, dungeon.getExitRow(), dungeon.getExitCol(), dungeon.hasKey());
        for (int row = 0; row < dungeon.getRows(); row++) {
            for (int col = 0; col < dungeon.getCols(); col++) {
                if (dungeon.hasCoin(row, col)) {
                    drawCoin(g2, row, col);
                }
            }
        }
        if (dungeon.isKeyPresent()) {
            drawKey(g2, dungeon.getKeyRow(), dungeon.getKeyCol());
        }
        drawSlime(g2, dungeon.getSlime());
        drawGhost(g2, dungeon.getGhost());
        drawPlayer(g2, dungeon.getPlayerRow(), dungeon.getPlayerCol(),
                dungeon.isProtected());
    }

    /*
     * Draws a single tile. Walls are rendered as a raised brick-like block and
     * floors as a subtly checkered flagstone, so the two read clearly and are
     * recognizable rather than flat placeholder squares.
     */
    private void drawTile(Graphics2D g2, int row, int col, TileType type) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;

        if (type == TileType.WALL) {
            g2.setColor(WALL_COLOR);
            g2.fillRect(x, y, TILE_SIZE, TILE_SIZE);
            // Brick courses: two offset horizontal mortar lines and staggered
            // vertical seams give a stone-block texture.
            g2.setColor(WALL_EDGE_COLOR);
            g2.drawLine(x, y + TILE_SIZE / 3, x + TILE_SIZE, y + TILE_SIZE / 3);
            g2.drawLine(x, y + 2 * TILE_SIZE / 3, x + TILE_SIZE, y + 2 * TILE_SIZE / 3);
            g2.drawLine(x + TILE_SIZE / 2, y, x + TILE_SIZE / 2, y + TILE_SIZE / 3);
            g2.drawLine(x + TILE_SIZE / 4, y + TILE_SIZE / 3,
                    x + TILE_SIZE / 4, y + 2 * TILE_SIZE / 3);
            g2.drawLine(x + 3 * TILE_SIZE / 4, y + TILE_SIZE / 3,
                    x + 3 * TILE_SIZE / 4, y + 2 * TILE_SIZE / 3);
            g2.drawLine(x + TILE_SIZE / 2, y + 2 * TILE_SIZE / 3,
                    x + TILE_SIZE / 2, y + TILE_SIZE);
        } else {
            // Alternating floor shade produces a large checkerboard.
            g2.setColor(((row + col) % 2 == 0) ? FLOOR_COLOR : FLOOR_COLOR_ALT);
            g2.fillRect(x, y, TILE_SIZE, TILE_SIZE);
            g2.setColor(GRID_COLOR);
            g2.drawRect(x, y, TILE_SIZE, TILE_SIZE);
        }
    }

    /*
     * Draws the player as a recognizable round adventurer with a face. The
     * sprite animates: it gently bobs vertically and blinks on some frames, and
     * a small shield glimmers around it while the damage shield is active.
     */
    private void drawPlayer(Graphics2D g2, int row, int col, boolean shielded) {
        int x = col * TILE_SIZE;
        int baseY = HUD_HEIGHT + row * TILE_SIZE;
        int margin = TILE_SIZE / 6;
        int size = TILE_SIZE - 2 * margin;

        // Bobbing offset: the whole sprite shifts a few pixels on a loop.
        int bob = ((frame / TICKS_PER_FRAME) % 4);
        int bobOffset = (bob == 0) ? 0 : (bob == 1 ? -2 : (bob == 2 ? -3 : -2));
        int y = baseY + margin + bobOffset;

        // Body.
        g2.setColor(PLAYER_COLOR);
        g2.fillOval(x + margin, y, size, size);
        g2.setColor(PLAYER_EDGE_COLOR);
        g2.drawOval(x + margin, y, size, size);

        // Eyes blink closed on every fourth frame block.
        boolean blink = ((frame / TICKS_PER_FRAME) % 8) == 7;
        g2.setColor(PLAYER_FACE_COLOR);
        int eyeR = size / 8;
        int eyeY = y + size / 3;
        if (blink) {
            g2.fillRect(x + margin + size / 4 - eyeR, eyeY, eyeR * 2, 2);
            g2.fillRect(x + margin + 3 * size / 4 - eyeR, eyeY, eyeR * 2, 2);
        } else {
            g2.fillOval(x + margin + size / 4 - eyeR, eyeY, eyeR * 2, eyeR * 2);
            g2.fillOval(x + margin + 3 * size / 4 - eyeR, eyeY, eyeR * 2, eyeR * 2);
        }
        // A small smiling mouth.
        g2.drawArc(x + margin + size / 3, y + size / 2, size / 3, size / 4,
                200, 140);

        // Shield glimmer when protected.
        if (shielded) {
            g2.setColor(SHIELD_COLOR);
            int ringPad = ((frame / TICKS_PER_FRAME) % 2 == 0) ? 2 : 4;
            g2.drawOval(x + margin - ringPad, y - ringPad,
                    size + 2 * ringPad, size + 2 * ringPad);
        }
    }

    /*
     * Draws the patrolling slime as a recognizable dome-bodied creature with two
     * eyes that look toward its facing direction. The sprite animates by
     * squashing and stretching: its body height and the eye positions change
     * across frames so it appears to pulse as it slides along.
     */
    private void drawSlime(Graphics2D g2, Slime slime) {
        int x = slime.getCol() * TILE_SIZE;
        int y = HUD_HEIGHT + slime.getRow() * TILE_SIZE;
        int margin = TILE_SIZE / 6;
        int bodyX = x + margin;
        int bodyW = TILE_SIZE - 2 * margin;

        // Squash/stretch pulse driven by the animation frame.
        int phase = (frame / TICKS_PER_FRAME) % 4; // 0..3
        int bodyH = (phase == 0 || phase == 2) ? TILE_SIZE / 2
                : (phase == 1 ? TILE_SIZE / 2 + 3 : TILE_SIZE / 2 - 3);
        int bodyY = y + TILE_SIZE - margin - bodyH;

        // Body (darker underside for a little depth).
        g2.setColor(SLIME_COLOR);
        g2.fillRoundRect(bodyX, bodyY, bodyW, bodyH, 16, 16);
        g2.setColor(SLIME_DARK_COLOR);
        g2.fillRoundRect(bodyX, bodyY + bodyH - bodyH / 3, bodyW,
                bodyH / 3, 14, 14);
        g2.setColor(SLIME_EDGE_COLOR);
        g2.drawRoundRect(bodyX, bodyY, bodyW, bodyH, 16, 16);

        // Eyes, nudged toward the facing direction.
        int eyeR = TILE_SIZE / 14;
        int eyeY = bodyY + bodyH / 3 - eyeR;
        int look = (slime.getDirection() == Slime.DIR_LEFT) ? -TILE_SIZE / 12
                : TILE_SIZE / 12;
        int leftEyeX = bodyX + bodyW / 3 - eyeR + look;
        int rightEyeX = bodyX + 2 * bodyW / 3 - eyeR + look;
        g2.setColor(SLIME_EYE_COLOR);
        g2.fillOval(leftEyeX, eyeY, eyeR * 2, eyeR * 2);
        g2.fillOval(rightEyeX, eyeY, eyeR * 2, eyeR * 2);
    }

    /*
     * Draws the chasing ghost as a pale specter with a scalloped skirt and two
     * dark eyes. The skirt bumps and the body gently rise and fall across
     * frames, so the ghost appears to float.
     */
    private void drawGhost(Graphics2D g2, Ghost ghost) {
        int x = ghost.getCol() * TILE_SIZE;
        int baseY = HUD_HEIGHT + ghost.getRow() * TILE_SIZE;
        int margin = TILE_SIZE / 6;
        int bodyX = x + margin;
        int bodyW = TILE_SIZE - 2 * margin;

        int floatOffset = ((frame / TICKS_PER_FRAME) % 4);
        int lift = (floatOffset == 0) ? 0 : (floatOffset == 1 ? -2 : (floatOffset == 2 ? -3 : -2));
        int topY = baseY + margin + lift;
        int bottomY = baseY + TILE_SIZE - margin + lift;
        int domeH = bodyW;

        g2.setColor(GHOST_COLOR);
        g2.fillArc(bodyX, topY, bodyW, domeH, 0, 180);
        g2.fillRect(bodyX, topY + domeH / 2, bodyW, bottomY - (topY + domeH / 2));

        // Scalloped skirt: three downward bumps, animated in height.
        int waveW = bodyW / 3;
        int waveLift = ((frame / TICKS_PER_FRAME) % 2 == 0) ? 0 : 2;
        for (int i = 0; i < 3; i++) {
            int wx = bodyX + i * waveW;
            g2.fillArc(wx, bottomY - waveW + waveLift, waveW, waveW, 180, 180);
        }

        g2.setColor(GHOST_EDGE_COLOR);
        g2.drawArc(bodyX, topY, bodyW, domeH, 0, 180);

        // Two dark eyes centered in the upper body.
        int eyeR = TILE_SIZE / 14;
        int eyeY = topY + domeH / 2;
        int leftEyeX = bodyX + bodyW / 3 - eyeR;
        int rightEyeX = bodyX + 2 * bodyW / 3 - eyeR;
        g2.setColor(GHOST_EYE_COLOR);
        g2.fillOval(leftEyeX, eyeY, eyeR * 2, eyeR * 2);
        g2.fillOval(rightEyeX, eyeY, eyeR * 2, eyeR * 2);
    }

    /*
     * Draws a coin as a small gold diamond with a lighter center highlight.
     */
    private void drawCoin(Graphics2D g2, int row, int col) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int cx = x + TILE_SIZE / 2;
        int cy = y + TILE_SIZE / 2;
        int r = TILE_SIZE / 5;

        int[] xs = { cx, cx + r, cx, cx - r };
        int[] ys = { cy - r, cy, cy + r, cy };

        g2.setColor(COIN_COLOR);
        g2.fillPolygon(xs, ys, 4);
        g2.setColor(COIN_EDGE_COLOR);
        g2.drawPolygon(xs, ys, 4);

        // Inner highlight diamond.
        int ri = r / 2;
        int[] ix = { cx, cx + ri, cx, cx - ri };
        int[] iy = { cy - ri, cy, cy + ri, cy };
        g2.setColor(Color.decode("#ffe28a"));
        g2.fillPolygon(ix, iy, 4);
    }

    /*
     * Draws the exit tile. A locked exit is a dark red door with a keyhole; an
     * unlocked exit is a green doorway with a dark open arch, so the two states
     * are clearly distinguishable.
     */
    private void drawExit(Graphics2D g2, int row, int col, boolean unlocked) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int pad = TILE_SIZE / 6;

        Color face = unlocked ? EXIT_UNLOCKED_COLOR : EXIT_LOCKED_COLOR;
        Color edge = unlocked ? EXIT_UNLOCKED_EDGE : EXIT_LOCKED_EDGE;

        g2.setColor(face);
        g2.fillRoundRect(x + pad, y + pad, TILE_SIZE - 2 * pad,
                TILE_SIZE - 2 * pad, 10, 10);
        g2.setColor(edge);
        g2.drawRoundRect(x + pad, y + pad, TILE_SIZE - 2 * pad,
                TILE_SIZE - 2 * pad, 10, 10);

        int cx = x + TILE_SIZE / 2;
        if (unlocked) {
            int dw = TILE_SIZE / 3;
            int dh = TILE_SIZE - 2 * pad;
            g2.setColor(edge);
            g2.fillRoundRect(cx - dw / 2, y + pad, dw, dh, 12, 12);
        } else {
            int kr = TILE_SIZE / 10;
            g2.setColor(edge);
            g2.fillOval(cx - kr, y + TILE_SIZE / 2 - kr * 2, kr * 2, kr * 2);
            g2.fillRect(cx - kr / 2, y + TILE_SIZE / 2 - kr, kr, TILE_SIZE / 4);
        }
    }

    /*
     * Draws the collectible key as a gold key: a round ringed bow, a shaft, and
     * two teeth, clearly distinct from the coin diamond.
     */
    private void drawKey(Graphics2D g2, int row, int col) {
        int x = col * TILE_SIZE;
        int y = HUD_HEIGHT + row * TILE_SIZE;
        int s = TILE_SIZE;

        int bowR = s / 5;
        int bowCx = x + s / 4;
        int bowCy = y + s / 2;

        int shaftY = bowCy;
        int shaftLeft = bowCx + bowR - 2;
        int shaftRight = x + 3 * s / 4;

        g2.setColor(KEY_COLOR);
        g2.fillRect(shaftLeft, shaftY - 2, shaftRight - shaftLeft, 4);
        g2.fillRect(shaftRight - 2, shaftY, 3, s / 6);
        g2.fillRect(shaftRight - s / 6, shaftY, 3, s / 8);

        g2.fillOval(bowCx - bowR, bowCy - bowR, bowR * 2, bowR * 2);
        g2.setColor(FLOOR_COLOR);
        int hole = bowR / 2;
        g2.fillOval(bowCx - hole, bowCy - hole, hole * 2, hole * 2);
        g2.setColor(KEY_EDGE_COLOR);
        g2.drawOval(bowCx - bowR, bowCy - bowR, bowR * 2, bowR * 2);
    }

    /*
     * Draws the heads-up HUD band: score, floor, health hearts, a protection
     * indicator, and key status.
     */
    private void drawHud(Graphics2D g2, Dungeon dungeon) {
        g2.setColor(HUD_BG_COLOR);
        g2.fillRect(0, 0, getWidth(), HUD_HEIGHT);

        g2.setFont(getFont().deriveFont(Font.BOLD, 18f));
        FontMetrics fm = g2.getFontMetrics();
        int textY = (HUD_HEIGHT + fm.getAscent() - fm.getDescent()) / 2;

        // Score, on the left.
        g2.setColor(HUD_TEXT_COLOR);
        String scoreText = "Score: " + session.getScore();
        g2.drawString(scoreText, 12, textY);

        // Floor number, next to the score.
        int floorX = 12 + fm.stringWidth(scoreText) + 16;
        String floorText = "Floor " + session.getFloorNumber() + "/" + Dungeon.TOTAL_FLOORS;
        g2.setColor(SUBTLE_TEXT_COLOR);
        g2.drawString(floorText, floorX, textY);

        // Health hearts, to the right of the floor label.
        int heartSize = 18;
        int heartGap = 6;
        int heartX = floorX + fm.stringWidth(floorText) + 20;
        int heartY = (HUD_HEIGHT - heartSize) / 2;
        for (int i = 0; i < Dungeon.MAX_HEALTH; i++) {
            boolean filled = i < dungeon.getHealth();
            drawHeart(g2, heartX, heartY, heartSize, filled);
            heartX += heartSize + heartGap;
        }

        // Temporary damage-protection indicator, only while shielded.
        if (dungeon.isProtected()) {
            g2.setColor(SHIELD_COLOR);
            g2.drawString("PROTECTED", heartX + 14, textY);
        }

        // Key possession, on the right.
        String keyText = dungeon.hasKey() ? "Key: Yes" : "Key: No";
        g2.setColor(dungeon.hasKey() ? KEY_HELD_COLOR : HUD_TEXT_COLOR);
        g2.drawString(keyText, getWidth() - fm.stringWidth(keyText) - 12, textY);
    }

    /*
     * Draws a single small heart. A filled heart uses the bright health color;
     * an empty heart uses a dark color to read as a lost point.
     */
    private void drawHeart(Graphics2D g2, int x, int y, int size, boolean filled) {
        int half = size / 2;
        g2.setColor(filled ? HEART_FULL_COLOR : HEART_EMPTY_COLOR);
        g2.fillOval(x, y, half, half);
        g2.fillOval(x + half, y, half, half);
        int[] xs = { x, x + size, x + half };
        int[] ys = { y + half, y + half, y + size };
        g2.fillPolygon(xs, ys, 3);

        g2.setColor(HEART_EDGE_COLOR);
        g2.drawOval(x, y, half, half);
        g2.drawOval(x + half, y, half, half);
        g2.drawPolygon(xs, ys, 3);
    }

    /*
     * Draws the victory or defeat end screen over the dimmed final floor, and
     * handles the leaderboard name-entry prompt for eligible runs.
     */
    private void drawEndScreen(Graphics2D g2, boolean victory) {
        int w = getWidth();
        int h = getHeight();
        g2.setColor(OVERLAY_BG);
        g2.fillRect(0, 0, w, h);

        g2.setFont(getFont().deriveFont(Font.BOLD, 34f));
        g2.setColor(victory ? VICTORY_TEXT_COLOR : DEFEAT_TEXT_COLOR);
        String headline = victory ? "YOU ESCAPED!" : "GAME OVER";
        drawCentered(g2, headline, w / 2, 90);

        g2.setFont(getFont().deriveFont(Font.BOLD, 20f));
        g2.setColor(HUD_TEXT_COLOR);
        drawCentered(g2, "Final Score: " + session.getScore(), w / 2, 130);

        boolean eligible = session.isEligibleForLeaderboard();

        if (victory && eligible && !scoreRecorded) {
            // Prompt for a name and show the live text buffer. If a previous
            // Enter was rejected for an invalid name, show that feedback in
            // place of the (still editable) buffer so the player can correct it.
            g2.setFont(getFont().deriveFont(Font.PLAIN, 16f));
            g2.setColor(SUBTLE_TEXT_COLOR);
            drawCentered(g2, "Type your name, then press ENTER to save:",
                    w / 2, 175);
            if (submitFeedback != null) {
                g2.setFont(getFont().deriveFont(Font.PLAIN, 15f));
                g2.setColor(submitFeedbackIsError ? DEFEAT_TEXT_COLOR : KEY_HELD_COLOR);
                drawCentered(g2, submitFeedback, w / 2, 205);
            } else {
                g2.setColor(CURSOR_COLOR);
                String shown = nameBuffer.toString();
                // Blinking cursor appended while typing.
                if ((frame / TICKS_PER_FRAME) % 2 == 0) {
                    shown = shown + "_";
                }
                drawCentered(g2, shown, w / 2, 205);
            }
        } else if (eligible && scoreRecorded) {
            g2.setFont(getFont().deriveFont(Font.PLAIN, 15f));
            g2.setColor(submitFeedbackIsError ? DEFEAT_TEXT_COLOR : KEY_HELD_COLOR);
            drawCentered(g2, submitFeedback, w / 2, 175);
        } else if (!eligible) {
            g2.setFont(getFont().deriveFont(Font.PLAIN, 15f));
            g2.setColor(DEFEAT_TEXT_COLOR);
            drawCentered(g2, "Skipped floors: not eligible for the leaderboard.",
                    w / 2, 175);
        }

        // The leaderboard, unless we are actively mid-name-entry (keep focus).
        if (!(victory && eligible && !scoreRecorded)) {
            drawLeaderboard(g2, w / 2, 240, "Top Ten Scores");
        }

        g2.setFont(getFont().deriveFont(Font.BOLD, 15f));
        g2.setColor(SUBTLE_TEXT_COLOR);
        // While the player is typing their leaderboard name, the R key is routed
        // to the name buffer (see handleTypedChar), so it must not be advertised
        // as a restart control. Show only the keys that are live during name
        // entry (ENTER submits the name; Esc returns to the title). Otherwise,
        // restore the normal restart prompt.
        if (victory && eligible && !scoreRecorded) {
            drawCentered(g2, "Press ENTER to save your name or Esc for the title",
                    w / 2, h - 24);
        } else {
            drawCentered(g2, "Press R to play again or Esc for the title",
                    w / 2, h - 24);
        }
    }

    /*
     * Draws a string horizontally centered at (centerX, baseline).
     */
    private void drawCentered(Graphics2D g2, String text, int centerX, int baseline) {
        FontMetrics fm = g2.getFontMetrics();
        int x = centerX - fm.stringWidth(text) / 2;
        g2.drawString(text, x, baseline);
    }

    /**
     * Feeds a typed character into the name-entry buffer on an end screen.
     * This is called by the enclosing frame's key listener because Swing key
     * bindings for arbitrary characters are awkward; it returns whether the
     * panel consumed the event.
     * @param keyChar the typed character
     * @param keyCode the {@link KeyEvent} code (for Backspace/Enter handling)
     * @param enter true when the Enter key was pressed
     * @param backspace true when the Backspace key was pressed
     * @return true if the event was handled by name entry
     */
    boolean handleTypedChar(char keyChar, int keyCode, boolean enter, boolean backspace) {
        boolean entering = isInNameEntry();
        if (!entering) {
            return false;
        }
        if (backspace) {
            if (nameBuffer.length() > 0) {
                nameBuffer.deleteCharAt(nameBuffer.length() - 1);
            }
            submitFeedback = null; // resume editing after a rejected name
        } else if (enter) {
            // isInNameEntry() already guarantees a submit has not been recorded
            // for this run, so this path runs at most once per run (except for
            // an INVALID_NAME retry) and can never add a duplicate entry.
            submitAttempt(leaderboard.submitScore(nameBuffer.toString(),
                    session.getScore()));
        } else if (Character.isISOControl(keyChar)) {
            return true; // ignore other control characters, but keep focus here
        } else if (nameBuffer.length() < Leaderboard.MAX_NAME_LENGTH) {
            nameBuffer.append(keyChar);
            submitFeedback = null; // resume editing after a rejected name
        }
        repaint();
        return true;
    }

    /*
     * Maps a Leaderboard.SubmitResult to the feedback shown on the end screen
     * and updates the one-shot gate. Every outcome except INVALID_NAME is
     * treated as "handled for this run" (scoreRecorded = true) so a second
     * Enter cannot re-save or add a duplicate entry; INVALID_NAME leaves the
     * player in name entry so they can correct the name and retry.
     */
    private void submitAttempt(Leaderboard.SubmitResult result) {
        switch (result) {
            case SAVED:
                submitFeedback = "Score saved to the leaderboard!";
                submitFeedbackIsError = false;
                scoreRecorded = true;
                break;
            case NOT_QUALIFIED:
                submitFeedback = "Good run, but that score didn't make the top ten.";
                submitFeedbackIsError = false;
                scoreRecorded = true;
                break;
            case SAVE_FAILED:
                // Persistence failed: never show a success message here.
                submitFeedback = "Could not save your score (file error).";
                submitFeedbackIsError = true;
                scoreRecorded = true;
                break;
            case INVALID_NAME:
            default:
                // Distinct invalid-name message; stay in name entry for a retry.
                submitFeedback = "Invalid name: enter 1-"
                        + Leaderboard.MAX_NAME_LENGTH + " non-blank characters.";
                submitFeedbackIsError = true;
                break;
        }
    }

    // Exposes the post-submit feedback text for tests.
    String submitFeedbackForTesting() {
        return submitFeedback;
    }

    // Exposes whether the current feedback represents a failure, for tests.
    boolean submitFeedbackIsErrorForTesting() {
        return submitFeedbackIsError;
    }
}
