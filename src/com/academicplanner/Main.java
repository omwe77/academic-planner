package com.academicplanner;

import com.academicplanner.controller.AppContext;
import com.academicplanner.service.PersistenceService;
import com.academicplanner.view.MainFrame;
import com.academicplanner.view.Theme;
import java.io.IOException;
import java.nio.file.Path;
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

            PersistenceService.MigrationResult migration = PersistenceService.migrateLegacyIfNeeded(
                    PersistenceService.defaultLegacyDataFile(),
                    PersistenceService.defaultDataFile());
            if (migration.status == PersistenceService.MigrationStatus.LEGACY_CORRUPT) {
                String backupNote = createSafeBackupNote(migration.legacyFile);
                JOptionPane.showMessageDialog(null,
                        "Academic Planner found an old data file that could not be migrated.\n\n"
                                + migration.message + backupNote
                                + "\n\nThe application will exit safely without overwriting any file.",
                        "Data recovery required", JOptionPane.ERROR_MESSAGE);
                return;
            }
            if (migration.status == PersistenceService.MigrationStatus.CONFLICT_BOTH_EXIST) {
                JOptionPane.showMessageDialog(null,
                        migration.message + "\n\nAcademic Planner will open the current file:\n"
                                + migration.targetFile,
                        "Multiple data files detected", JOptionPane.WARNING_MESSAGE);
            }

            AppContext context = new AppContext();
            try {
                context.loadAll();
            } catch (IOException ex) {
                String backupNote = createSafeBackupNote(context.getPersistenceService().getDataFile());
                JOptionPane.showMessageDialog(null,
                        "Academic Planner could not read your saved data.\n\n" + ex.getMessage()
                                + backupNote
                                + "\n\nNo changes will be saved and the original file was preserved.\n"
                                + "Fix or move the file above before restarting Academic Planner.",
                        "Data recovery required", JOptionPane.ERROR_MESSAGE);
                return;
            }

            MainFrame frame = new MainFrame(context);
            context.setListener(frame);
            frame.setVisible(true);
        });
    }

    private static String createSafeBackupNote(Path file) {
        try {
            Path backup = PersistenceService.backupCorruptFile(file);
            return backup == null ? "" : "\n\nRecovery copy saved to:\n" + backup;
        } catch (IOException backupEx) {
            return "\n\nCould not create recovery copy: " + backupEx.getMessage();
        }
    }
}
