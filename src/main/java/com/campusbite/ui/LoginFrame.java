package com.campusbite.ui;

import com.campusbite.config.AppConstants;
import com.campusbite.dao.OrderDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InvalidCredentialsException;
import com.campusbite.model.AdminUser;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.model.enums.UserRole;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.dialogs.OopInspectorDialog;
import com.campusbite.ui.dialogs.RegisterStudentDialog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

/**
 * Login &amp; Registration screen for CampusBite.
 * Demonstrates {@code instanceof} checks and safe downcasting to open either
 * {@link StudentDashboardFrame} or {@link AdminDashboardFrame}.
 */
public class LoginFrame extends JFrame {

    private final AuthenticationService authService;
    private final MenuService menuService;
    private final BillingService billingService;
    private final TokenService tokenService;
    private final ReceiptService receiptService;
    private final ThreadCoordinator threadCoordinator;

    private final JComboBox<UserRole> roleCombo = new JComboBox<>(UserRole.values());
    private final JTextField usernameField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);

    public LoginFrame(UserRole initialRole,
                      AuthenticationService authService,
                      MenuService menuService,
                      BillingService billingService,
                      TokenService tokenService,
                      ReceiptService receiptService,
                      ThreadCoordinator threadCoordinator) {
        this.authService = authService;
        this.menuService = menuService;
        this.billingService = billingService;
        this.tokenService = tokenService;
        this.receiptService = receiptService;
        this.threadCoordinator = threadCoordinator;

        if (initialRole != null) {
            roleCombo.setSelectedItem(initialRole);
        }

        setTitle(AppConstants.APP_NAME + " - Sign In");
        setSize(760, 470);
        setResizable(false);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        buildUI();
    }

    private void buildUI() {
        setLayout(new GridLayout(1, 2));

        // Left Dark Green Brand Panel
        JPanel brandSide = new JPanel();
        brandSide.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        brandSide.setLayout(new BoxLayout(brandSide, BoxLayout.Y_AXIS));
        brandSide.setBorder(BorderFactory.createEmptyBorder(36, 30, 36, 30));

        JLabel title = new JLabel(AppConstants.APP_NAME);
        title.setFont(new Font("Segoe UI", Font.BOLD, 34));
        title.setForeground(Color.WHITE);

        JLabel subtitle = new JLabel("<html>" + AppConstants.APP_SUBTITLE + "</html>");
        subtitle.setFont(ThemeManager.FONT_BODY);
        subtitle.setForeground(ThemeManager.SIDEBAR_MUTED);

        JPanel demoBox = new JPanel();
        demoBox.setLayout(new BoxLayout(demoBox, BoxLayout.Y_AXIS));
        demoBox.setBackground(new Color(0x14, 0x35, 0x27));
        demoBox.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JLabel demoHdr = new JLabel("Demo Accounts");
        demoHdr.setFont(ThemeManager.FONT_BODY_BOLD);
        demoHdr.setForeground(Color.WHITE);
        JLabel sHint = new JLabel("Student : student1 / pass123");
        sHint.setFont(ThemeManager.FONT_SMALL);
        sHint.setForeground(ThemeManager.SIDEBAR_MUTED);
        JLabel aHint = new JLabel("Admin   : admin / admin123");
        aHint.setFont(ThemeManager.FONT_SMALL);
        aHint.setForeground(ThemeManager.SIDEBAR_MUTED);

        JPanel quickBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        quickBtns.setOpaque(false);
        JButton fillStudent = ThemeManager.createSecondaryButton("Fill Student");
        JButton fillAdmin = ThemeManager.createSecondaryButton("Fill Admin");
        fillStudent.addActionListener(e -> {
            roleCombo.setSelectedItem(UserRole.STUDENT);
            usernameField.setText("student1");
            passwordField.setText("pass123");
        });
        fillAdmin.addActionListener(e -> {
            roleCombo.setSelectedItem(UserRole.ADMIN);
            usernameField.setText("admin");
            passwordField.setText("admin123");
        });
        quickBtns.add(fillStudent);
        quickBtns.add(fillAdmin);

        demoBox.add(demoHdr);
        demoBox.add(Box.createVerticalStrut(6));
        demoBox.add(sHint);
        demoBox.add(aHint);
        demoBox.add(Box.createVerticalStrut(6));
        demoBox.add(quickBtns);

        JButton oopBtn = ThemeManager.createSecondaryButton("Open OOP Inspector");
        oopBtn.addActionListener(e -> new OopInspectorDialog(this, threadCoordinator).setVisible(true));

        brandSide.add(title);
        brandSide.add(Box.createVerticalStrut(8));
        brandSide.add(subtitle);
        brandSide.add(Box.createVerticalGlue());
        brandSide.add(demoBox);
        brandSide.add(Box.createVerticalStrut(14));
        brandSide.add(oopBtn);

        // Right Cream Login Panel
        JPanel formSide = new JPanel(new BorderLayout());
        formSide.setBackground(ThemeManager.CREAM_BG);
        formSide.setBorder(BorderFactory.createEmptyBorder(36, 32, 30, 32));

        JPanel formStack = new JPanel();
        formStack.setOpaque(false);
        formStack.setLayout(new BoxLayout(formStack, BoxLayout.Y_AXIS));

        JLabel signInHdr = ThemeManager.createSectionHeader("Welcome Back");
        JLabel signInSub = new JLabel("Sign in to order food or manage canteen tokens");
        signInSub.setFont(ThemeManager.FONT_SMALL);
        signInSub.setForeground(ThemeManager.TEXT_MUTED);

        roleCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        usernameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        passwordField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

        JButton loginBtn = ThemeManager.createPrimaryButton("Sign In");
        loginBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        loginBtn.addActionListener(e -> performLogin());
        passwordField.addActionListener(e -> performLogin());

        JButton registerBtn = ThemeManager.createSecondaryButton("New Student? Register Here");
        registerBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        registerBtn.addActionListener(e -> openRegistration());

        formStack.add(signInHdr);
        formStack.add(Box.createVerticalStrut(4));
        formStack.add(signInSub);
        formStack.add(Box.createVerticalStrut(22));
        formStack.add(createFieldLabel("Portal Role"));
        formStack.add(roleCombo);
        formStack.add(Box.createVerticalStrut(12));
        formStack.add(createFieldLabel("Username"));
        formStack.add(usernameField);
        formStack.add(Box.createVerticalStrut(12));
        formStack.add(createFieldLabel("Password"));
        formStack.add(passwordField);
        formStack.add(Box.createVerticalStrut(22));
        formStack.add(loginBtn);
        formStack.add(Box.createVerticalStrut(10));
        formStack.add(registerBtn);

        formSide.add(formStack, BorderLayout.CENTER);

        add(brandSide);
        add(formSide);
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(ThemeManager.FONT_BODY_BOLD);
        lbl.setForeground(ThemeManager.TEXT_DARK);
        return lbl;
    }

    private void performLogin() {
        UserRole expectedRole = (UserRole) roleCombo.getSelectedItem();
        try {
            User user = authService.login(usernameField.getText(), passwordField.getPassword());
            if (expectedRole != null && user.getRole() != expectedRole) {
                authService.logout();
                JOptionPane.showMessageDialog(this,
                        "Account '" + user.getUsername() + "' belongs to role " + user.getRole()
                                + ". Please switch the Portal Role selector.",
                        "Role Mismatch", JOptionPane.WARNING_MESSAGE);
                return;
            }

            OrderService orderService = new OrderService(new OrderDAO(), receiptService, threadCoordinator);
            Runnable reopenLogin = () -> new LoginFrame(
                    null, authService, menuService, billingService,
                    tokenService, receiptService, threadCoordinator
            ).setVisible(true);

            // Explicit instanceof check & safe downcasting (Module 1 & Module 2)
            if (user instanceof StudentUser student) {
                dispose();
                new StudentDashboardFrame(
                        student, authService, menuService, new CartService(),
                        billingService, orderService, tokenService, receiptService,
                        threadCoordinator, reopenLogin
                ).setVisible(true);
            } else if (user instanceof AdminUser admin) {
                dispose();
                new AdminDashboardFrame(
                        admin, authService, menuService, orderService,
                        tokenService, billingService, receiptService,
                        threadCoordinator, reopenLogin
                ).setVisible(true);
            }
        } catch (InvalidCredentialsException | DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Sign In Failed", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void openRegistration() {
        RegisterStudentDialog dialog = new RegisterStudentDialog(this, authService);
        dialog.setVisible(true);
        StudentUser created = dialog.getRegisteredStudent();
        if (created != null) {
            roleCombo.setSelectedItem(UserRole.STUDENT);
            usernameField.setText(created.getUsername());
            passwordField.setText("");
            passwordField.requestFocusInWindow();
        }
    }
}
