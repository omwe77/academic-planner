package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.controller.AppListener;
import com.academicplanner.model.Role;
import com.academicplanner.model.User;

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

    public static final String AUTH = "Auth";
    public static final String HOME = "Home";
    public static final String DASHBOARD = "Dashboard";
    public static final String COURSEWORK = "Coursework";
    public static final String MODULES = "Modules";
    public static final String TIMETABLE = "Timetable";
    public static final String EXAMS = "Examinations";
    public static final String STUDY_TASKS = "Study Tasks";
    public static final String REPORTS = "Reports";

    private final AppContext context;

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, Refreshable> screens = new LinkedHashMap<>();
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();

    private final AuthPanel authPanel;
    private final JPanel sidebar;
    private final JPanel topHeader;
    private final JPanel statusBar;
    private final JLabel breadcrumbLabel = new JLabel("Academic Planner / Overview");
    private final JLabel roleBadge = Theme.badge("Role", Theme.PRIMARY_CONTAINER, Theme.PRIMARY_DARK, Theme.BORDER);
    private final javax.swing.JTextField quickSearchField = new javax.swing.JTextField(18);
    private final JLabel userLabel = new JLabel("Not signed in");
    private final JLabel statusLabel = new JLabel("Ready");
    private final JButton undoButton;
    private final JButton redoButton;
    private final DashboardPanel dashboardPanel;
    private final CourseworkPanel courseworkPanel;

    public MainFrame(AppContext context) {
        super("Academic Planner");

        this.context = context;
        this.undoButton = Theme.secondaryButton("Undo");
        this.redoButton = Theme.secondaryButton("Redo");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 740));
        setSize(1340, 840);
        setLocationRelativeTo(null);
        getContentPane().setBackground(Theme.BACKGROUND);

        this.authPanel = new AuthPanel(context, this::onAuthenticated);
        content.add(authPanel, AUTH);

        HomePanel home = new HomePanel(context, this::showDashboard);
        this.dashboardPanel = new DashboardPanel(context, this::showScreen, this::navigateToCourseworkSearch);
        this.courseworkPanel = new CourseworkPanel(context);
        ModulePanel modules = new ModulePanel(context);
        TimetablePanel timetable = new TimetablePanel(context);
        ExamPanel exams = new ExamPanel(context);
        StudyTaskPanel studyTasks = new StudyTaskPanel(context);
        ReportsPanel reports = new ReportsPanel(context);

        addScreen(HOME, home);
        addScreen(DASHBOARD, dashboardPanel);
        addScreen(MODULES, modules);
        addScreen(TIMETABLE, timetable);
        addScreen(COURSEWORK, courseworkPanel);
        addScreen(EXAMS, exams);
        addScreen(STUDY_TASKS, studyTasks);
        addScreen(REPORTS, reports);

        this.sidebar = buildSidebar();
        this.topHeader = buildTopHeader();
        this.statusBar = buildStatusBar();

        JPanel workspace = new JPanel(new BorderLayout());
        workspace.setBackground(Theme.BACKGROUND);
        workspace.add(topHeader, BorderLayout.NORTH);
        workspace.add(content, BorderLayout.CENTER);
        workspace.add(statusBar, BorderLayout.SOUTH);

        setLayout(new BorderLayout());
        add(sidebar, BorderLayout.WEST);
        add(workspace, BorderLayout.CENTER);

        showAuth();
    }

    private void addScreen(String name, Refreshable screen) {
        screens.put(name, screen);
        content.add((java.awt.Component) screen, name);
    }

    private JPanel buildTopHeader() {
        JPanel header = new JPanel(new BorderLayout(16, 0));
        header.setBackground(Theme.SURFACE);
        header.setPreferredSize(new Dimension(0, 56));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(8, 24, 8, 24)));

        breadcrumbLabel.setFont(Theme.bodyBold());
        breadcrumbLabel.setForeground(Theme.TEXT);
        header.add(breadcrumbLabel, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 4));
        right.setOpaque(false);
        quickSearchField.setToolTipText("Quick search coursework (press Enter)");
        quickSearchField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER_STRONG),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        quickSearchField.addActionListener(e -> {
            String q = quickSearchField.getText();
            navigateToCourseworkSearch(q);
        });
        JButton searchBtn = Theme.secondaryButton("Find");
        searchBtn.addActionListener(e -> navigateToCourseworkSearch(quickSearchField.getText()));

        right.add(new JLabel("Quick find:"));
        right.add(quickSearchField);
        right.add(searchBtn);
        right.add(roleBadge);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setBackground(Theme.SURFACE);
        sidebar.setPreferredSize(new Dimension(256, 0));
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.BORDER),
                BorderFactory.createEmptyBorder(20, 14, 16, 14)));

        JPanel brandBox = new JPanel(new BorderLayout(10, 0));
        brandBox.setOpaque(false);
        brandBox.setAlignmentX(LEFT_ALIGNMENT);
        brandBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        JLabel emblem = new JLabel("AP", SwingConstants.CENTER);
        emblem.setOpaque(true);
        emblem.setBackground(Theme.NAVY);
        emblem.setForeground(Color.WHITE);
        emblem.setFont(Theme.caption());
        emblem.setPreferredSize(new Dimension(36, 36));
        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        JLabel brand = new JLabel("Academic Planner");
        brand.setForeground(Theme.TEXT);
        brand.setFont(new Font(Theme.h2().getName(), Font.BOLD, 14));
        JLabel tagline = new JLabel("Coursework & Schedules");
        tagline.setForeground(Theme.MUTED);
        tagline.setFont(Theme.caption());
        brandText.add(brand);
        brandText.add(tagline);
        brandBox.add(emblem, BorderLayout.WEST);
        brandBox.add(brandText, BorderLayout.CENTER);
        sidebar.add(brandBox);
        sidebar.add(Box.createVerticalStrut(20));

        for (String name : screens.keySet()) {
            JButton button = navButton(name);
            button.addActionListener(e -> showScreen(name));
            navButtons.put(name, button);
            sidebar.add(button);
            sidebar.add(Box.createVerticalStrut(4));
        }

        sidebar.add(Box.createVerticalGlue());

        JPanel accountBox = new JPanel();
        accountBox.setBackground(Theme.SURFACE_SUBTLE);
        accountBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));
        accountBox.setLayout(new BoxLayout(accountBox, BoxLayout.Y_AXIS));
        accountBox.setAlignmentX(LEFT_ALIGNMENT);
        accountBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        userLabel.setForeground(Theme.TEXT);
        userLabel.setFont(Theme.caption());
        userLabel.setAlignmentX(LEFT_ALIGNMENT);
        accountBox.add(userLabel);
        accountBox.add(Box.createVerticalStrut(8));

        JButton signOut = Theme.secondaryButton("Sign out");
        signOut.setAlignmentX(LEFT_ALIGNMENT);
        signOut.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        signOut.addActionListener(e -> signOut());
        accountBox.add(signOut);
        sidebar.add(accountBox);
        sidebar.add(Box.createVerticalStrut(10));

        JLabel storage = new JLabel("Storage: ~/.academicplanner/data.csv");
        storage.setForeground(Theme.MUTED);
        storage.setFont(Theme.caption());
        storage.setAlignmentX(LEFT_ALIGNMENT);
        sidebar.add(storage);

        return sidebar;
    }

    private JButton navButton(String name) {
        JButton button = new JButton(name);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFont(Theme.body());
        button.setForeground(Theme.SECONDARY);
        button.setBackground(Theme.SURFACE);
        button.setContentAreaFilled(false);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        button.setFocusPainted(false);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        button.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                if (!button.getBackground().equals(Theme.PRIMARY_CONTAINER)) {
                    button.setBackground(Theme.SURFACE_SUBTLE);
                }
            }

            @Override
            public void mouseExited(java.awt.event.MouseEvent e) {
                if (!button.getBackground().equals(Theme.PRIMARY_CONTAINER)) {
                    button.setBackground(Theme.SURFACE);
                }
            }
        });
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
        undoButton.addActionListener(e -> {
            context.getCourseworkController().undo();
            updateUndoRedoButtons();
        });
        redoButton.addActionListener(e -> {
            context.getCourseworkController().redo();
            updateUndoRedoButtons();
        });
        actions.add(undoButton);
        actions.add(redoButton);
        bar.add(actions, BorderLayout.EAST);

        return bar;
    }

    private void showAuth() {
        sidebar.setVisible(false);
        topHeader.setVisible(false);
        statusBar.setVisible(false);
        authPanel.showRoleSelection();
        cards.show(content, AUTH);
    }

    private void onAuthenticated(User user) {
        boolean isAdmin = user.getRole() == Role.ADMIN;
        userLabel.setText("<html><b>" + user.getDisplayName() + "</b><br>" + user.getRole().getLabel() + "</html>");
        roleBadge.setText(user.getRole().getLabel());
        roleBadge.setBackground(isAdmin ? Theme.PRIMARY_CONTAINER : Theme.SUCCESS_CONTAINER);
        roleBadge.setForeground(isAdmin ? Theme.PRIMARY_DARK : Theme.SUCCESS);
        navButtons.get(MODULES).setVisible(isAdmin);
        navButtons.get(STUDY_TASKS).setVisible(!isAdmin);
        navButtons.get(REPORTS).setText(isAdmin ? "Reports" : "My Progress");
        navButtons.get(TIMETABLE).setText(isAdmin ? "Teaching Timetable" : "My Timetable");
        navButtons.get(COURSEWORK).setText(isAdmin ? "Coursework" : "My Coursework");
        sidebar.setVisible(true);
        topHeader.setVisible(true);
        statusBar.setVisible(true);
        dashboardPanel.clearFilters();
        courseworkPanel.clearFilters();
        context.getUndoManager().clear();
        refreshAll();
        showScreen(DASHBOARD);
        setStatus("Signed in as " + user.getDisplayName() + " (" + user.getRole().getLabel() + ")");
    }

    private void signOut() {
        context.getAuthService().logout();
        context.getUndoManager().clear();
        dashboardPanel.clearFilters();
        courseworkPanel.clearFilters();
        quickSearchField.setText("");
        showAuth();
    }

    /** Switches the visible screen and highlights its navigation button. */
    public void showScreen(String name) {
        cards.show(content, name);
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean active = entry.getKey().equals(name);
            JButton b = entry.getValue();
            b.setBackground(active ? Theme.PRIMARY_CONTAINER : Theme.SURFACE);
            b.setForeground(active ? Theme.PRIMARY_DARK : Theme.SECONDARY);
            b.setFont(active ? Theme.bodyBold() : Theme.body());
            b.setBorder(active
                    ? BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.PRIMARY),
                            BorderFactory.createEmptyBorder(8, 9, 8, 12))
                    : BorderFactory.createEmptyBorder(8, 12, 8, 12));
        }
        String label = navButtons.containsKey(name) ? navButtons.get(name).getText() : name;
        breadcrumbLabel.setText("Academic Planner  /  " + label);
        if (screens.containsKey(name)) {
            screens.get(name).refresh();
        }
    }

    private void navigateToCourseworkSearch(String query) {
        showScreen(COURSEWORK);
        courseworkPanel.searchAndFilter(query);
    }

    private void showDashboard() {
        showScreen(DASHBOARD);
    }

    /** Refreshes every screen and the undo/redo affordances. */
    public void refreshAll() {
        for (Refreshable screen : screens.values()) {
            screen.refresh();
        }
        updateUndoRedoButtons();
    }

    private void updateUndoRedoButtons() {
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
        JOptionPane.showMessageDialog(this, message, "Academic Planner", JOptionPane.ERROR_MESSAGE);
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
