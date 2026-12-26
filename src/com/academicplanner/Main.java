package com.academicplanner;

import com.academicplanner.controller.AppContext;
import com.academicplanner.view.MainFrame;
import com.academicplanner.view.Theme;
import java.io.IOException;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

// App entry point: apply theme, load saved data, then show the main window.
public final class Main {

    private Main() {
        // utility class
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.install();
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                Theme.install();
            } catch (Exception ignored) {
                // The cross-platform look and feel is an acceptable fallback.
            }

            AppContext context = new AppContext();
            try {
                context.loadAll();
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(null,
                        "Academic Planner could not read your saved data.\n\n" + ex.getMessage()
                        + "\n\nA new empty workspace will be used. Your existing file has not been changed.",
                        "Data could not be loaded", JOptionPane.ERROR_MESSAGE);
            }

            MainFrame frame = new MainFrame(context);
            context.setListener(frame);
            frame.setVisible(true);
        });
    }
}
