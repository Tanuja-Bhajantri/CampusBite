package com.campusbite.app;

import com.campusbite.config.AppConstants;
import com.campusbite.dao.OrderDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.UserRole;
import com.campusbite.service.AuthenticationService;
import com.campusbite.service.BillingService;
import com.campusbite.service.MenuService;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.LoginFrame;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.dialogs.OopInspectorDialog;
import com.campusbite.util.SystemInfoUtil;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Main entry point for CampusBite – Smart Campus Canteen &amp; Token Billing System.
 *
 * <p>Supports command-line arguments (Module 1):
 * <ul>
 *   <li>{@code --role=student|admin}</li>
 *   <li>{@code --db=<path>}</li>
 *   <li>{@code --seed-demo}</li>
 *   <li>{@code --oop-demo}</li>
 * </ul>
 * Also installs a global uncaught exception handler (Module 3) and coordinates
 * clean Swing EDT startup &amp; shutdown (Module 4).
 */
public class CampusBiteApp {

    public static final class CliOptions {
        private UserRole initialRole;
        private String dbPath = AppConstants.DEFAULT_DB_PATH;
        private boolean seedDemo;
        private boolean oopDemo;

        public UserRole getInitialRole() {
            return initialRole;
        }

        public String getDbPath() {
            return dbPath;
        }

        public boolean isSeedDemo() {
            return seedDemo;
        }

        public boolean isOopDemo() {
            return oopDemo;
        }
    }

    public static void main(String[] args) {
        installUncaughtExceptionHandler();

        CliOptions options = parseArgs(args);
        ThreadCoordinator threadCoordinator = new ThreadCoordinator();

        try {
            DatabaseManager.getInstance().initialize(options.getDbPath());
            if (options.isSeedDemo()) {
                seedDemoOrderIfEmpty(threadCoordinator);
            }
        } catch (DatabaseOperationException e) {
            logErrorToDisk("Startup DB initialization failed", e);
            if (!GraphicsEnvironment.isHeadless()) {
                JOptionPane.showMessageDialog(null, e.getMessage(),
                        "Database Startup Error", JOptionPane.ERROR_MESSAGE);
            }
            return;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            threadCoordinator.shutdownAll();
            DatabaseManager.getInstance().closeQuietly();
        }, "CampusBite-ShutdownHook"));

        if (options.isOopDemo()) {
            System.out.println(SystemInfoUtil.getJvmSummary());
        }

        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("CampusBite initialized in headless environment.");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            ThemeManager.applyGlobalTheme();
            LoginFrame loginFrame = new LoginFrame(
                    options.getInitialRole(),
                    new AuthenticationService(),
                    new MenuService(),
                    new BillingService(),
                    new TokenService(),
                    new ReceiptService(),
                    threadCoordinator
            );
            loginFrame.setVisible(true);

            if (options.isOopDemo()) {
                new OopInspectorDialog(loginFrame, threadCoordinator).setVisible(true);
            }
        });
    }

    public static CliOptions parseArgs(String[] args) {
        CliOptions options = new CliOptions();
        if (args == null) {
            return options;
        }
        for (String arg : args) {
            if (arg == null) {
                continue;
            }
            String trimmed = arg.trim();
            if (trimmed.startsWith("--role=")) {
                String roleVal = trimmed.substring("--role=".length()).trim().toUpperCase();
                if ("STUDENT".equals(roleVal) || "ADMIN".equals(roleVal)) {
                    options.initialRole = UserRole.valueOf(roleVal);
                }
            } else if (trimmed.startsWith("--db=")) {
                String path = trimmed.substring("--db=".length()).trim();
                if (!path.isEmpty()) {
                    options.dbPath = path;
                }
            } else if ("--seed-demo".equalsIgnoreCase(trimmed)) {
                options.seedDemo = true;
            } else if ("--oop-demo".equalsIgnoreCase(trimmed)) {
                options.oopDemo = true;
            }
        }
        return options;
    }

    public static void installUncaughtExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            logErrorToDisk("Uncaught exception on thread [" + thread.getName() + "]", throwable);
            if (!GraphicsEnvironment.isHeadless()) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                        null,
                        "An unexpected error occurred on thread '" + thread.getName() + "':\n"
                                + throwable.getMessage() + "\nDetails logged to logs/error.log.",
                        "Recovered Uncaught Exception",
                        JOptionPane.WARNING_MESSAGE
                ));
            }
        });
    }

    public static synchronized void logErrorToDisk(String context, Throwable throwable) {
        try {
            File logsDir = new File(AppConstants.LOGS_DIR);
            if (!logsDir.exists()) {
                logsDir.mkdirs();
            }
            File logFile = new File(logsDir, "error.log");
            StringWriter sw = new StringWriter();
            throwable.printStackTrace(new PrintWriter(sw));
            String entry = "[" + LocalDateTime.now() + "] " + context + "\n" + sw + "\n";

            try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(logFile, true))) {
                bos.write(entry.getBytes(StandardCharsets.UTF_8));
                bos.flush();
            }
        } catch (IOException ignored) {
            System.err.println("Could not write to logs/error.log: " + throwable.getMessage());
        }
    }

    private static void seedDemoOrderIfEmpty(ThreadCoordinator coordinator) {
        try {
            OrderService orderService = new OrderService(new OrderDAO(), new ReceiptService(), coordinator);
            if (!orderService.getAllOrders().isEmpty()) {
                return;
            }
            User stu = new com.campusbite.dao.UserDAO().findByUsername("student1").orElse(null);
            List<MenuItem> items = new MenuService().getAllMenuItems();
            if (stu instanceof StudentUser student && items.size() >= 2) {
                ShoppingCart cart = new ShoppingCart();
                cart.addItem(items.get(0), 1);
                cart.addItem(items.get(1), 1);
                orderService.placeOrder(student, cart, PaymentMethod.UPI, true,
                        new File(AppConstants.RECEIPTS_DIR), true);
            }
        } catch (Exception ignored) {
            // Best-effort demo seed
        }
    }
}
