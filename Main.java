import javax.swing.*;

/**
 * Main class
 * Launches the dungeon application. It builds the game-logic model
 * (Dungeon), wraps it in the Swing rendering panel (GamePanel), and shows
 * everything inside a JFrame.
 *
 * @author Le Minh Loc
 * @version December 6, 2026
 */
public class Main {

    /**
     * Program entry point. Creates and shows the GUI on the Swing
     * event-dispatch thread.
     * @param args command-line arguments (unused)
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::createGUI);
    }

    /*
     * Sets up the model, the rendering panel, and the enclosing frame, then
     * makes the window visible.
     */
    private static void createGUI() {
        Dungeon dungeon = new Dungeon();

        JFrame frame = new JFrame("Dungeon");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setResizable(false);
        frame.add(new GamePanel(dungeon));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}
