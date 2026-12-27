package com.academicplanner.view;

import com.academicplanner.controller.AppContext;
import com.academicplanner.model.Role;
import com.academicplanner.model.User;
import com.academicplanner.service.ValidationException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Role entry and separate Teacher/Admin Login, Initial Admin Setup,
 * Student Login, and Student Registration views.
 */
public class AuthPanel extends JPanel {

    private static final String CARD_ROLE = "role";
    private static final String CARD_ADMIN_LOGIN = "admin_login";
    private static final String CARD_ADMIN_SETUP = "admin_setup";
    private static final String CARD_STUDENT_LOGIN = "student_login";
    private static final String CARD_STUDENT_REG = "student_reg";

    private final AppContext context;
    private final Consumer<User> onAuthenticated;
    private final CardLayout cards = new CardLayout();
    private final JPanel container = new JPanel(cards);
    private final List<Runnable> clearFormActions = new ArrayList<>();
    private JButton adminRegisterButton;

    public AuthPanel(AppContext context, Consumer<User> onAuthenticated) {
        this.context = context;
        this.onAuthenticated = onAuthenticated;

        setLayout(new GridBagLayout());
        setBackground(Theme.BACKGROUND);

        container.setOpaque(false);
        container.add(buildRoleCard(), CARD_ROLE);
        container.add(buildAdminLoginCard(), CARD_ADMIN_LOGIN);
        container.add(buildAdminSetupCard(), CARD_ADMIN_SETUP);
        container.add(buildStudentLoginCard(), CARD_STUDENT_LOGIN);
        container.add(buildStudentRegCard(), CARD_STUDENT_REG);

        add(container);
        showRoleSelection();
    }

    public void showRoleSelection() {
        for (Runnable clear : clearFormActions) {
            clear.run();
        }
        refreshAdminRegisterButton();
        cards.show(container, CARD_ROLE);
    }

    private void refreshAdminRegisterButton() {
        if (adminRegisterButton != null) {
            boolean allowed = !context.getAuthService().hasAdminAccount();
            adminRegisterButton.setVisible(allowed);
            adminRegisterButton.setEnabled(allowed);
        }
    }

    private JPanel buildRoleCard() {
        JPanel card = sizedCard(640);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel title = Theme.heading("Academic Planner");
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel sub = Theme.subheading("Select a role to sign in.");
        sub.setAlignmentX(LEFT_ALIGNMENT);

        card.add(title);
        card.add(Box.createVerticalStrut(6));
        card.add(sub);
        card.add(Box.createVerticalStrut(18));

        JPanel choices = new JPanel(new java.awt.GridLayout(1, 2, 12, 0));
        choices.setOpaque(false);
        choices.setAlignmentX(LEFT_ALIGNMENT);

        choices.add(roleChoicePanel("Teacher / Admin",
                "Manage modules, timetables, coursework definitions, and exam schedules.",
                true, () -> {
                    refreshAdminRegisterButton();
                    cards.show(container, CARD_ADMIN_LOGIN);
                }));
        choices.add(roleChoicePanel("Student",
                "View timetable and exams, track coursework status, and manage study tasks.",
                false, () -> cards.show(container, CARD_STUDENT_LOGIN)));

        card.add(choices);
        return card;
    }

    private JPanel roleChoicePanel(String heading, String description, boolean primary, Runnable action) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Theme.SURFACE_SUBTLE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.BORDER),
                BorderFactory.createEmptyBorder(14, 14, 14, 14)));
        JLabel h = new JLabel(heading);
        h.setFont(Theme.h2());
        h.setForeground(Theme.TEXT);
        JLabel d = new JLabel("<html><body style='width:205px'>" + description + "</body></html>");
        d.setFont(Theme.body());
        d.setForeground(Theme.SECONDARY);
        JButton btn = primary ? Theme.primaryButton("Teacher / Admin Sign In")
                : Theme.secondaryButton("Student Sign In");
        btn.addActionListener(e -> action.run());
        p.add(h, BorderLayout.NORTH);
        p.add(d, BorderLayout.CENTER);
        p.add(btn, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildAdminLoginCard() {
        JPanel card = sizedCard(440);
        card.setLayout(new BorderLayout(0, 12));

        JPanel head = header("Teacher / Admin Sign In",
                "Manage modules, teaching timetables, coursework, and examinations.");
        card.add(head, BorderLayout.NORTH);

        JTextField userField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);
        JLabel error = errorLabel();

        JPanel form = formGrid(
                new String[]{"Username", "Password"},
                new javax.swing.JComponent[]{userField, passField},
                error);
        card.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton back = Theme.secondaryButton("Back");
        back.addActionListener(e -> {
            error.setText(" ");
            showRoleSelection();
        });
        JButton register = Theme.secondaryButton("Register");
        this.adminRegisterButton = register;
        refreshAdminRegisterButton();
        register.addActionListener(e -> {
            error.setText(" ");
            if (context.getAuthService().hasAdminAccount()) {
                refreshAdminRegisterButton();
                error.setText("An administrator account is already configured.");
                return;
            }
            cards.show(container, CARD_ADMIN_SETUP);
        });
        JButton signIn = Theme.primaryButton("Sign in");
        java.awt.event.ActionListener doLogin = e -> {
            try {
                User user = context.getAuthService().login(
                        userField.getText(), passField.getPassword(), Role.ADMIN);
                passField.setText("");
                error.setText(" ");
                onAuthenticated.accept(user);
            } catch (ValidationException ex) {
                error.setText(ex.getMessage());
            }
        };
        signIn.addActionListener(doLogin);
        passField.addActionListener(doLogin);
        clearFormActions.add(() -> {
            userField.setText("");
            passField.setText("");
            error.setText(" ");
        });
        actions.add(back);
        actions.add(register);
        actions.add(signIn);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildAdminSetupCard() {
        JPanel card = sizedCard(460);
        card.setLayout(new BorderLayout(0, 12));

        card.add(header("Initial Teacher / Admin Setup",
                "Create the first Teacher / Admin account. Registration closes once an admin exists."),
                BorderLayout.NORTH);

        JTextField userField = new JTextField(20);
        JTextField nameField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);
        JLabel error = errorLabel();

        card.add(formGrid(
                new String[]{"Username", "Full name", "Password (min 6)", "Confirm password"},
                new javax.swing.JComponent[]{userField, nameField, passField, confirmField},
                error), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton back = Theme.secondaryButton("Back to sign in");
        back.addActionListener(e -> {
            error.setText(" ");
            refreshAdminRegisterButton();
            cards.show(container, CARD_ADMIN_LOGIN);
        });
        JButton create = Theme.primaryButton("Create admin account");
        java.awt.event.ActionListener doSetup = e -> {
            try {
                User admin = context.getAuthService().setupInitialAdmin(
                        userField.getText(), nameField.getText(),
                        passField.getPassword(), confirmField.getPassword(),
                        context::saveAll);
                passField.setText("");
                confirmField.setText("");
                error.setText(" ");
                refreshAdminRegisterButton();
                onAuthenticated.accept(admin);
            } catch (ValidationException ex) {
                refreshAdminRegisterButton();
                error.setText(ex.getMessage());
            }
        };
        create.addActionListener(doSetup);
        confirmField.addActionListener(doSetup);
        clearFormActions.add(() -> {
            userField.setText("");
            nameField.setText("");
            passField.setText("");
            confirmField.setText("");
            error.setText(" ");
        });
        actions.add(back);
        actions.add(create);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildStudentLoginCard() {
        JPanel card = sizedCard(440);
        card.setLayout(new BorderLayout(0, 12));

        card.add(header("Student Sign In",
                "View your timetable, examinations, coursework deadlines, and study tasks."),
                BorderLayout.NORTH);

        JTextField userField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);
        JLabel error = errorLabel();

        card.add(formGrid(
                new String[]{"Student ID / Username", "Password"},
                new javax.swing.JComponent[]{userField, passField},
                error), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton back = Theme.secondaryButton("Back");
        back.addActionListener(e -> {
            error.setText(" ");
            showRoleSelection();
        });
        JButton register = Theme.secondaryButton("Register");
        register.addActionListener(e -> {
            error.setText(" ");
            cards.show(container, CARD_STUDENT_REG);
        });
        JButton signIn = Theme.primaryButton("Sign in");
        java.awt.event.ActionListener doStudentLogin = e -> {
            try {
                User user = context.getAuthService().login(
                        userField.getText(), passField.getPassword(), Role.STUDENT);
                passField.setText("");
                error.setText(" ");
                onAuthenticated.accept(user);
            } catch (ValidationException ex) {
                error.setText(ex.getMessage());
            }
        };
        signIn.addActionListener(doStudentLogin);
        passField.addActionListener(doStudentLogin);
        clearFormActions.add(() -> {
            userField.setText("");
            passField.setText("");
            error.setText(" ");
        });
        actions.add(back);
        actions.add(register);
        actions.add(signIn);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildStudentRegCard() {
        JPanel card = sizedCard(460);
        card.setLayout(new BorderLayout(0, 12));

        card.add(header("Student Registration",
                "Create a student account to track your coursework and study tasks."),
                BorderLayout.NORTH);

        JTextField userField = new JTextField(20);
        JTextField nameField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);
        JLabel error = errorLabel();

        card.add(formGrid(
                new String[]{"Student ID / Username", "Full name", "Password (min 6)", "Confirm password"},
                new javax.swing.JComponent[]{userField, nameField, passField, confirmField},
                error), BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton back = Theme.secondaryButton("Back to sign in");
        back.addActionListener(e -> {
            error.setText(" ");
            cards.show(container, CARD_STUDENT_LOGIN);
        });
        JButton create = Theme.primaryButton("Create account");
        java.awt.event.ActionListener doRegister = e -> {
            try {
                User student = context.getAuthService().registerStudent(
                        userField.getText(), nameField.getText(),
                        passField.getPassword(), confirmField.getPassword(),
                        context::saveAll);
                passField.setText("");
                confirmField.setText("");
                error.setText(" ");
                onAuthenticated.accept(student);
            } catch (ValidationException ex) {
                error.setText(ex.getMessage());
            }
        };
        create.addActionListener(doRegister);
        confirmField.addActionListener(doRegister);
        clearFormActions.add(() -> {
            userField.setText("");
            nameField.setText("");
            passField.setText("");
            confirmField.setText("");
            error.setText(" ");
        });
        actions.add(back);
        actions.add(create);
        card.add(actions, BorderLayout.SOUTH);
        return card;
    }

    private static JPanel sizedCard(int width) {
        JPanel card = Theme.card();
        card.setPreferredSize(new Dimension(width, 340));
        return card;
    }

    private static JPanel header(String titleText, String subtitleText) {
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        JLabel title = Theme.heading(titleText);
        title.setAlignmentX(LEFT_ALIGNMENT);
        JLabel sub = new JLabel("<html><body style='width:380px'>" + subtitleText + "</body></html>");
        sub.setFont(Theme.body());
        sub.setForeground(Theme.SECONDARY);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        head.add(title);
        head.add(Box.createVerticalStrut(4));
        head.add(sub);
        return head;
    }

    private static JLabel errorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(Theme.caption());
        label.setForeground(Theme.ERROR);
        return label;
    }

    private static JPanel formGrid(String[] labels, javax.swing.JComponent[] fields, JLabel error) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 8, 10);
        gbc.anchor = GridBagConstraints.WEST;
        for (int i = 0; i < labels.length; i++) {
            gbc.gridx = 0;
            gbc.gridy = i;
            gbc.weightx = 0;
            gbc.fill = GridBagConstraints.NONE;
            JLabel l = new JLabel(labels[i]);
            l.setFont(Theme.bodyBold());
            panel.add(l, gbc);

            gbc.gridx = 1;
            gbc.weightx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            panel.add(fields[i], gbc);
        }
        gbc.gridx = 0;
        gbc.gridy = labels.length;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(4, 0, 0, 0);
        panel.add(error, gbc);
        return panel;
    }
}
