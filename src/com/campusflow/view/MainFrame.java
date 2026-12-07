package com.campusflow.view;

import com.campusflow.controller.AppContext;
import com.campusflow.controller.AppListener;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The single application window.
 *
 * <p>Uses a {@link CardLayout} so navigation never opens extra windows; each screen
 * is a card. The sidebar makes the current screen obvious and the status bar
 * reports every successful operation, which doubles as visible feedback for the
 * viva demonstration.</p>
 */
public class MainFrame extends JFrame implements AppListener {

    public static final String HOME = "Home";
    public static final String DASHBOARD = "Dashboard";
    public static final String COURSEWORK = "Coursework";
    public static final String MODULES = "Modules";
    public static final String STUDY_TASKS = "Study Tasks";

    private final AppContext context;

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, Refreshable> screens = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    private final JLabel statusLabel = new JLabel("Ready");
    private final JButton undoButton;
    private final JButton redoButton;

    public MainFrame(AppContext context) {
        super("CampusFlow - Academic Organiser");

        this.context = context;
        this.undoButton = Theme.secondaryButton("Undo");
        this.redoButton = Theme.secondaryButton("Redo");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1040, 700));
        setSize(1180, 760);
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.BACKGROUND);

        HomePanel home = new HomePanel(context.getDashboardController(),
                context.getCourseworkRepository(), this::showDashboard);
        DashboardPanel dashboard = new DashboardPanel(context, this::showCoursework);
        CourseworkPanel coursework = new CourseworkPanel(context);
        ModulePanel modules = new ModulePanel(context);
        StudyTaskPanel studyTasks = new StudyTaskPanel(context);

        addScreen(HOME, home);
        addScreen(DASHBOARD, dashboard);
        addScreen(COURSEWORK, coursework);
        addScreen(MODULES, modules);
        addScreen(STUDY_TASKS, studyTasks);

        setLayout(new BorderLayout());
        add(buildSidebar(), BorderLayout.WEST);
        add(content, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        showScreen(HOME);
        refreshAll();
    }

    private void addScreen(String name, Refreshable screen) {
        screens.put(name, screen);
        content.add((java.awt.Component) screen, name);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setBackground(new Color(0x0B, 0x14, 0x2A));
        sidebar.setPreferredSize(new Dimension(220, 0));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createEmptyBorder(24, 18, 18, 18));

        JLabel brand = new JLabel("CampusFlow");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font(Theme.h1().getName(), Font.BOLD, 22));
        brand.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(brand);

        JLabel tagline = new JLabel("Academic organiser");
        tagline.setForeground(new Color(0x94, 0xA3, 0xB8));
        tagline.setFont(Theme.caption());
        tagline.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(tagline);
        sidebar.add(Box.createVerticalStrut(26));

        for (String name : screens.keySet()) {
            JButton button = navButton(name);
            button.addActionListener(e -> showScreen(name));
            navButtons.put(name, button);
            sidebar.add(button);
            sidebar.add(Box.createVerticalStrut(4));
        }

        sidebar.add(Box.createVerticalGlue());

        JLabel storage = new JLabel("<html><body style='width:150px'>Data saved to<br>"
                + "<b>~/.campusflow</b></body></html>");
        storage.setForeground(new Color(0x94, 0xA3, 0xB8));
        storage.setFont(Theme.caption());
        storage.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(storage);

        return sidebar;
    }

    private JButton navButton(String name) {
        JButton button = new JButton(name);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFont(Theme.body());
        button.setForeground(new Color(0xCB, 0xD5, 0xE1));
        button.setBackground(new Color(0x0B, 0x14, 0x2A));
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        return button;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(6, 16, 6, 12)));

        statusLabel.setFont(Theme.caption());
        statusLabel.setForeground(Theme.SECONDARY);
        bar.add(statusLabel, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        undoButton.addActionListener(e -> context.getCourseworkController().undo());
        redoButton.addActionListener(e -> context.getCourseworkController().redo());
        actions.add(undoButton);
        actions.add(redoButton);
        bar.add(actions, BorderLayout.EAST);

        return bar;
    }

    /** Switches the visible screen and highlights its navigation button. */
    public void showScreen(String name) {
        cards.show(content, name);
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(name);
            entry.getValue().setBackground(active ? Theme.PRIMARY : new Color(0x0B, 0x14, 0x2A));
            entry.getValue().setForeground(active ? Color.WHITE : new Color(0xCB, 0xD5, 0xE1));
            entry.getValue().setFont(active ? Theme.bodyBold() : Theme.body());
        }
        if (screens.containsKey(name)) {
            screens.get(name).refresh();
        }
    }

    private void showDashboard() {
        showScreen(DASHBOARD);
    }

    private void showCoursework() {
        showScreen(COURSEWORK);
    }

    /** Refreshes every screen and the undo/redo affordances. */
    public void refreshAll() {
        for (Refreshable screen : screens.values()) {
            screen.refresh();
        }
        undoButton.setEnabled(context.getUndoManager().canUndo());
        redoButton.setEnabled(context.getUndoManager().canRedo());
        String undo = context.getUndoManager().peekUndoDescription();
        undoButton.setToolTipText(undo == null ? "Nothing to undo" : "Undo: " + undo);
        String redo = context.getUndoManager().peekRedoDescription();
        redoButton.setToolTipText(redo == null ? "Nothing to redo" : "Redo: " + redo);
        // The arrow glyphs are avoided because some Windows fonts lack them.
    }

    public void setStatus(String message) {
        statusLabel.setText(message);
    }

    @Override
    public void dataChanged(String message) {
        refreshAll();
        setStatus(message);
    }

    @Override
    public void error(String message) {
        setStatus(message);
        JOptionPane.showMessageDialog(this, message, "CampusFlow", JOptionPane.ERROR_MESSAGE);
    }

    /** Small helper used by panels that need a scrollable, padded content area. */
    static JScrollPane scroll(JPanel panel) {
        JScrollPane pane = new JScrollPane(panel);
        pane.setBorder(null);
        pane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pane.getVerticalScrollBar().setUnitIncrement(16);
        return pane;
    }

    /** Wraps a metric label pair in a card. */
    static JPanel metricCard(String label, String value, Color accent) {
        JPanel card = Theme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(Theme.metric());
        valueLabel.setForeground(accent);
        JLabel caption = new JLabel(label);
        caption.setFont(Theme.caption());
        caption.setForeground(Theme.SECONDARY);
        card.add(valueLabel);
        card.add(Box.createVerticalStrut(2));
        card.add(caption);
        return card;
    }

    /** Three-column row used by the dashboard KPI cards. */
    static JPanel metricRow(JPanel... cards) {
        JPanel row = new JPanel(new GridLayout(1, cards.length, 12, 0));
        row.setOpaque(false);
        for (JPanel card : cards) {
            row.add(card);
        }
        return row;
    }
}
