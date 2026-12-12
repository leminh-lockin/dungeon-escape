import javax.swing.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Main class
 * Launches the Dungeon Escape application. It builds the high-level run
 * controller ({@link GameSession}), the persistent {@link Leaderboard} backed by
 * a file next to the program, wraps them in the Swing rendering panel
 * ({@link GamePanel}), and shows everything inside a JFrame. A small key
 * listener forwards typed characters to the panel so the player can enter a
 * name for the leaderboard on the victory screen.
 *
 * @author Le Minh Loc
 * @version December 11, 2026
 */
public class Main {

    /** The file that stores the persistent top-ten leaderboard. */
    private static final Path LEADERBOARD_FILE =
            Paths.get(System.getProperty("user.dir"), "scores.txt");

    /**
     * Program entry point. Creates and shows the GUI on the Swing
     * event-dispatch thread.
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::createGUI);
    }

    /*
     * Sets up the session, the leaderboard, the rendering panel, and the
     * enclosing frame, then makes the window visible.
     */
    private static void createGUI() {
        GameSession session = new GameSession();
        Leaderboard leaderboard = new Leaderboard(LEADERBOARD_FILE);
        GamePanel panel = new GamePanel(session, leaderboard);

        // Forward typed characters to the panel's name-entry handler. Movement
        // and control keys are handled by the panel's key bindings; this listener
        // only feeds printable text (and Enter/Backspace) into the victory name
        // prompt when it is active.
        panel.addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                panel.handleTypedChar(e.getKeyChar(), e.getKeyCode(), false, false);
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    panel.handleTypedChar('\n', e.getKeyCode(), true, false);
                } else if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
                    panel.handleTypedChar('\b', e.getKeyCode(), false, true);
                    e.consume();
                }
            }
        });

        JFrame frame = new JFrame("Dungeon Escape");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(false);
        frame.add(panel);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
