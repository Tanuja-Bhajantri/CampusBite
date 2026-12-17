package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.Order;
import com.campusbite.model.Receipt;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.WrapPanel;
import com.campusbite.ui.dialogs.ReceiptPreviewDialog;
import com.campusbite.ui.model.GenericTableModel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Admin Billing &amp; Reports panel supporting receipt inspection and CSV export via buffered streams.
 */
public class AdminReportsPanel extends JPanel {

    private final OrderService orderService;
    private final ReceiptService receiptService;

    private final GenericTableModel<Receipt> receiptModel;
    private final JTable receiptTable;

    public AdminReportsPanel(OrderService orderService, ReceiptService receiptService) {
        this.orderService = orderService;
        this.receiptService = receiptService;

        this.receiptModel = new GenericTableModel<>(
                new String[]{"Receipt #", "Order #", "Generated At", "Saved File Path"},
                (r, col) -> switch (col) {
                    case 0 -> r.getReceiptNumber();
                    case 1 -> r.getOrderId();
                    case 2 -> r.getGeneratedAt();
                    case 3 -> r.getFilePath() != null ? r.getFilePath() : "(Stored in DB)";
                    default -> "";
                }
        );
        this.receiptTable = new JTable(receiptModel);
        buildUI();
        refreshReports();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel top = ThemeManager.createCardPanel();
        top.setLayout(new BorderLayout(0, 10));

        JLabel headingLabel = ThemeManager.createSectionHeader("Billing Receipts & Sales Export");
        JPanel headingRow = new JPanel(new BorderLayout());
        headingRow.setOpaque(false);
        headingRow.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeManager.CARD_BORDER),
                BorderFactory.createEmptyBorder(0, 0, 8, 0)
        ));
        headingRow.add(headingLabel, BorderLayout.WEST);

        WrapPanel actions = new WrapPanel(10, 8);
        actions.setOpaque(false);

        JButton refreshBtn = ThemeManager.createSecondaryButton("Refresh");
        JButton openFileBtn = ThemeManager.createSecondaryButton("Read File (BufferedInputStream)");
        JButton viewBtn = ThemeManager.createPrimaryButton("Preview Selected Receipt");
        JButton csvBtn = ThemeManager.createPrimaryButton("Export Sales CSV");

        Insets btnMargin = new Insets(7, 14, 7, 14);
        for (JButton btn : new JButton[]{refreshBtn, openFileBtn, viewBtn, csvBtn}) {
            btn.setMargin(btnMargin);
            btn.setMinimumSize(btn.getPreferredSize());
        }

        refreshBtn.addActionListener(e -> refreshReports());
        openFileBtn.addActionListener(e -> openDiskReceiptFile());
        viewBtn.addActionListener(e -> previewSelectedReceipt());
        csvBtn.addActionListener(e -> exportDailyCsv());

        actions.add(refreshBtn);
        actions.add(openFileBtn);
        actions.add(viewBtn);
        actions.add(csvBtn);

        top.add(headingRow, BorderLayout.NORTH);
        top.add(actions, BorderLayout.CENTER);

        receiptTable.setFillsViewportHeight(true);
        receiptTable.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        JPanel tableCard = ThemeManager.createCardPanel();
        tableCard.setLayout(new BorderLayout());
        JScrollPane tableScroll = new JScrollPane(receiptTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(ThemeManager.CARD_BORDER, 1));
        tableCard.add(tableScroll, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);
        add(tableCard, BorderLayout.CENTER);

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                actions.revalidate();
                top.revalidate();
            }
        });
    }

    public void refreshReports() {
        try {
            receiptModel.setRows(receiptService.findAllReceipts());
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Reports Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void previewSelectedReceipt() {
        Receipt selected = receiptModel.getRowAt(receiptTable.getSelectedRow());
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "Select a receipt row first.");
            return;
        }
        JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(this);
        new ReceiptPreviewDialog(owner, selected, receiptService).setVisible(true);
    }

    private void exportDailyCsv() {
        try {
            List<Order> orders = orderService.getAllOrders();
            String fileName = "daily_sales_" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + ".csv";
            File csvFile = new File(AppConstants.EXPORTS_DIR, fileName);
            receiptService.exportSalesCsvBuffered(orders, csvFile);
            JOptionPane.showMessageDialog(this,
                    "Exported " + orders.size() + " order(s) using BufferedOutputStream to:\n"
                            + csvFile.getAbsolutePath(),
                    "CSV Exported", JOptionPane.INFORMATION_MESSAGE);
        } catch (DatabaseOperationException | ReceiptIOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void openDiskReceiptFile() {
        JFileChooser chooser = new JFileChooser(new File(AppConstants.RECEIPTS_DIR));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                String content = receiptService.readReceiptBuffered(chooser.getSelectedFile());
                Receipt preview = new Receipt(0L, chooser.getSelectedFile().getName(), content,
                        chooser.getSelectedFile().getPath());
                JFrame owner = (JFrame) SwingUtilities.getWindowAncestor(this);
                new ReceiptPreviewDialog(owner, preview, receiptService).setVisible(true);
            } catch (ReceiptIOException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Read Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
