package com.campusbite.ui.dialogs;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InvalidCredentialsException;
import com.campusbite.model.StudentUser;
import com.campusbite.service.AuthenticationService;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Modal dialog allowing new students to register an account persisted to SQLite.
 */
public class RegisterStudentDialog extends JDialog {

    private final AuthenticationService authService;
    private StudentUser registeredStudent;

    private final JTextField usernameField = new JTextField(20);
    private final JPasswordField passwordField = new JPasswordField(20);
    private final JTextField fullNameField = new JTextField(20);
    private final JTextField rollField = new JTextField(20);
    private final JTextField deptField = new JTextField(20);

    public RegisterStudentDialog(Frame owner, AuthenticationService authService) {
        super(owner, "Register New Student", true);
        this.authService = authService;
        buildUI();
    }

    private void buildUI() {
        setSize(450, 390);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout(0, 12));
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        JLabel title = new JLabel("Student Account Registration");
        title.setFont(ThemeManager.FONT_SUBTITLE);
        title.setForeground(java.awt.Color.WHITE);
        header.add(title, BorderLayout.WEST);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(form, gbc, 0, "Full Name:", fullNameField);
        addRow(form, gbc, 1, "Roll Number (e.g. CS202512):", rollField);
        addRow(form, gbc, 2, "Department:", deptField);
        addRow(form, gbc, 3, "Username (min 4 chars):", usernameField);
        addRow(form, gbc, 4, "Password (letters + digits):", passwordField);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));

        JButton registerBtn = ThemeManager.createPrimaryButton("Create Account");
        JButton cancelBtn = ThemeManager.createSecondaryButton("Cancel");

        registerBtn.addActionListener(e -> handleRegister());
        cancelBtn.addActionListener(e -> dispose());

        actions.add(cancelBtn);
        actions.add(registerBtn);

        add(header, BorderLayout.NORTH);
        add(form, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.35;
        JLabel lbl = new JLabel(label);
        lbl.setFont(ThemeManager.FONT_BODY_BOLD);
        panel.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.65;
        panel.add(field, gbc);
    }

    private void handleRegister() {
        try {
            registeredStudent = authService.registerStudent(
                    usernameField.getText(),
                    passwordField.getPassword(),
                    fullNameField.getText(),
                    rollField.getText(),
                    deptField.getText()
            );
            JOptionPane.showMessageDialog(this,
                    "Registration successful! Welcome, " + registeredStudent.getFullName()
                            + ".\nStarting Campus Wallet balance: ₹500.00",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (InvalidCredentialsException | DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Registration Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    public StudentUser getRegisteredStudent() {
        return registeredStudent;
    }
}
