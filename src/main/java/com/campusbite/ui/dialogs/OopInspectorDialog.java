package com.campusbite.ui.dialogs;

import com.campusbite.model.AdminUser;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.service.SessionManager;
import com.campusbite.thread.ThreadCoordinator;
import com.campusbite.ui.ThemeManager;
import com.campusbite.util.SystemInfoUtil;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.Map;

/**
 * Interactive OOP Inspector dialog for academic viva and runtime verification.
 *
 * <p>Demonstrates:
 * - JVM and Java bytecode information
 * - Main thread vs Swing Event Dispatch Thread (EDT)
 * - Active thread priorities and {@code isAlive()}
 * - {@code instanceof} checks and safe downcasting ({@code User} -&gt; {@code StudentUser}/{@code AdminUser})
 * - Garbage Collection demonstration ({@link System#gc()})
 * - Uncaught exception handler verification on an isolated test thread
 */
public class OopInspectorDialog extends JDialog {

    private final ThreadCoordinator threadCoordinator;
    private final JTextArea jvmArea = createReadOnlyArea();
    private final JTextArea threadArea = createReadOnlyArea();
    private final JTextArea castArea = createReadOnlyArea();
    private final JTextArea gcArea = createReadOnlyArea();

    public OopInspectorDialog(Frame owner, ThreadCoordinator threadCoordinator) {
        super(owner, "CampusBite OOP & JVM Runtime Inspector", true);
        this.threadCoordinator = threadCoordinator;
        buildUI();
        refreshAllTabs();
    }

    private void buildUI() {
        setSize(820, 560);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout(0, 10));
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        header.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        JLabel title = new JLabel("OOP Concept & JVM Runtime Inspector (Modules 1–5)");
        title.setFont(ThemeManager.FONT_SUBTITLE);
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setBorder(BorderFactory.createEmptyBorder(6, 12, 0, 12));

        // Tab 1: JVM & Bytecode
        tabs.addTab("1. JVM & Bytecode", new JScrollPane(jvmArea));

        // Tab 2: Threads, EDT, Priorities & isAlive()
        JPanel threadTab = new JPanel(new BorderLayout(0, 8));
        threadTab.setOpaque(false);
        threadTab.add(new JScrollPane(threadArea), BorderLayout.CENTER);
        JPanel threadBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        threadBtns.setOpaque(false);
        JButton refreshThreadsBtn = ThemeManager.createSecondaryButton("Refresh Live Threads");
        refreshThreadsBtn.addActionListener(e -> populateThreads());
        JButton uncaughtBtn = ThemeManager.createDangerButton("Test Uncaught Exception Handler");
        uncaughtBtn.addActionListener(e -> triggerSafeUncaughtDemo());
        threadBtns.add(refreshThreadsBtn);
        threadBtns.add(uncaughtBtn);
        threadTab.add(threadBtns, BorderLayout.SOUTH);
        tabs.addTab("2. Threads, EDT & Exceptions", threadTab);

        // Tab 3: instanceof & Downcasting
        JPanel castTab = new JPanel(new BorderLayout(0, 8));
        castTab.setOpaque(false);
        castTab.add(new JScrollPane(castArea), BorderLayout.CENTER);
        JPanel castBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        castBtns.setOpaque(false);
        JButton runCastBtn = ThemeManager.createPrimaryButton("Inspect Current & Sample Polymorphism");
        runCastBtn.addActionListener(e -> populatePolymorphism());
        castBtns.add(runCastBtn);
        castTab.add(castBtns, BorderLayout.SOUTH);
        tabs.addTab("3. instanceof & Downcasting", castTab);

        // Tab 4: Garbage Collection
        JPanel gcTab = new JPanel(new BorderLayout(0, 8));
        gcTab.setOpaque(false);
        gcTab.add(new JScrollPane(gcArea), BorderLayout.CENTER);
        JPanel gcBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        gcBtns.setOpaque(false);
        JButton runGcBtn = ThemeManager.createPrimaryButton("Run Heap Allocation + System.gc()");
        runGcBtn.addActionListener(e -> gcArea.setText(SystemInfoUtil.runGarbageCollectionDemo()));
        gcBtns.add(runGcBtn);
        gcTab.add(gcBtns, BorderLayout.SOUTH);
        tabs.addTab("4. Garbage Collection", gcTab);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 8));
        footer.setOpaque(false);
        JButton closeBtn = ThemeManager.createSecondaryButton("Close");
        closeBtn.addActionListener(e -> dispose());
        footer.add(closeBtn);

        add(header, BorderLayout.NORTH);
        add(tabs, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    private void refreshAllTabs() {
        jvmArea.setText(SystemInfoUtil.getJvmSummary());
        populateThreads();
        populatePolymorphism();
        gcArea.setText("Current Heap Snapshot:\n" + SystemInfoUtil.getMemorySnapshot()
                + "\n\nClick the button below to allocate a 4 MB temporary buffer, clear its reference,\n"
                + "and invoke System.gc() to observe garbage collection.");
    }

    private void populateThreads() {
        StringBuilder sb = new StringBuilder();
        sb.append("Is Current Execution on Swing EDT? : ").append(SwingUtilities.isEventDispatchThread()).append('\n');
        sb.append("Current Thread Name                : ").append(Thread.currentThread().getName()).append('\n');
        sb.append("Current Thread Priority            : ").append(Thread.currentThread().getPriority()).append("\n\n");

        if (threadCoordinator != null) {
            sb.append("--- CampusBite Coordinated Threads ---\n");
            for (String line : threadCoordinator.getThreadStatusSnapshot()) {
                sb.append(line).append('\n');
            }
            sb.append('\n');
        }

        sb.append("--- All Active JVM Threads (isAlive & Priority) ---\n");
        for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces().entrySet()) {
            Thread t = entry.getKey();
            sb.append(String.format("%-32s | alive=%-5s | priority=%d | daemon=%s | state=%s%n",
                    t.getName(), t.isAlive(), t.getPriority(), t.isDaemon(), t.getState()));
        }
        threadArea.setText(sb.toString());
    }

    private void populatePolymorphism() {
        StringBuilder sb = new StringBuilder();
        User active = SessionManager.getCurrentUser();
        if (active != null) {
            sb.append("=== Active Logged-In Session Reference (Compile-time type: User) ===\n");
            describeWithDowncast(sb, active);
            sb.append('\n');
        } else {
            sb.append("No active user logged in yet. Demonstrating sample polymorphic references:\n\n");
        }

        User sampleStudent = new StudentUser(10L, "demo_stu", "hash", "Ananya Rao",
                "CS202599", "CSE", 750.0, true, null);
        User sampleAdmin = new AdminUser(20L, "demo_adm", "hash", "Vikram Shetty",
                "STF-05", (byte) 2, true, null);

        describeWithDowncast(sb, sampleStudent);
        sb.append('\n');
        describeWithDowncast(sb, sampleAdmin);
        castArea.setText(sb.toString());
    }

    private void describeWithDowncast(StringBuilder sb, User userRef) {
        sb.append("Compile-time Reference Type : User\n");
        sb.append("Runtime Class (getClass)    : ").append(userRef.getClass().getSimpleName()).append('\n');
        sb.append("Dynamic Dispatch Title      : ").append(userRef.getDashboardTitle()).append('\n');
        sb.append("Max Items Per Order         : ").append(userRef.getMaxItemsPerOrder()).append('\n');

        if (userRef instanceof StudentUser student) {
            sb.append("instanceof StudentUser      : TRUE -> Downcasted safely!\n");
            sb.append("  -> Roll Number            : ").append(student.getRollNumber()).append('\n');
            sb.append("  -> Department             : ").append(student.getDepartment()).append('\n');
            sb.append("  -> Campus Wallet          : ₹").append(String.format("%.2f", student.getWalletBalance())).append('\n');
            sb.append("  -> Student Discount Rate  : ").append((int) (student.getDiscountRate() * 100)).append("%\n");
        } else if (userRef instanceof AdminUser admin) {
            sb.append("instanceof AdminUser        : TRUE -> Downcasted safely!\n");
            sb.append("  -> Staff ID               : ").append(admin.getStaffId()).append('\n');
            sb.append("  -> Counter Booth          : #").append(admin.getCounterBooth()).append('\n');
        }
    }

    private void triggerSafeUncaughtDemo() {
        Thread demoThread = new Thread(() -> {
            throw new RuntimeException("Simulated uncaught worker exception from OOP Inspector");
        }, "UncaughtDemoThread");
        demoThread.start();
    }

    private static JTextArea createReadOnlyArea() {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFont(ThemeManager.FONT_MONO);
        area.setBackground(Color.WHITE);
        area.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        return area;
    }
}
