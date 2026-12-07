package com.campusflow;

import com.campusflow.controller.AppContext;
import com.campusflow.view.MainFrame;
import com.campusflow.view.Theme;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.io.IOException;

/**
 * CampusFlow entry point.
 *
 * <p>Start-up order matters: the theme is installed first, then persisted data is
 * loaded, and only then is the window shown so the dashboard never flashes empty.</p>
 */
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
                context.getPersistenceService().loadInto(
                        context.getModuleRepository(),
                        context.getCourseworkRepository(),
                        context.getStudyTaskRepository());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(null,
                        "CampusFlow could not read your saved data.\n\n" + ex.getMessage()
                                + "\n\nA new empty workspace will be used. Your existing file has not been changed.",
                        "Data could not be loaded", JOptionPane.ERROR_MESSAGE);
            }

            MainFrame frame = new MainFrame(context);
            context.setListener(frame);
            frame.setVisible(true);
        });
    }
}
