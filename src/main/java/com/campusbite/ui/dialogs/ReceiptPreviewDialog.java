package com.campusbite.ui.dialogs;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.Receipt;
import com.campusbite.service.ReceiptService;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.File;

/**
 * Thermal receipt preview modal supporting buffered receipt file export &amp; reload.
 */
public class ReceiptPreviewDialog extends JDialog {

    private final Receipt receipt;
    private final ReceiptService receiptService;
    private final JTextArea textArea = new JTextArea();

    public ReceiptPreviewDialog(Frame owner, Receipt receipt, ReceiptService receiptService) {
        super(owner, "Receipt - " + receipt.getReceiptNumber(), true);
        this.receipt = receipt;
        this.receiptService = receiptService;
        buildUI();
    }

    private void buildUI() {
        setSize(490, 620);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout(0, 10));
        getContentPane().setBackground(ThemeManager.CREAM_BG);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(ThemeManager.SIDEBAR_DARK_GREEN);
        top.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel title = new JLabel("Billing Receipt (" + receipt.getReceiptNumber() + ")");
        title.setFont(ThemeManager.FONT_SUBTITLE);
        title.setForeground(Color.WHITE);
        top.add(title, BorderLayout.WEST);

        textArea.setEditable(false);
        textArea.setFont(ThemeManager.FONT_MONO);
        textArea.setText(receipt.formatForReceipt());
        textArea.setBackground(Color.WHITE);
        textArea.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        JScrollPane scroll = new JScrollPane(textArea);
        scroll.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        footer.setOpaque(false);

        JButton saveBtn = ThemeManager.createPrimaryButton("Save Receipt (.txt)");
        JButton openBtn = ThemeManager.createSecondaryButton("Load From Disk");
        JButton closeBtn = ThemeManager.createSecondaryButton("Close");

        saveBtn.addActionListener(e -> saveReceiptToDisk());
        openBtn.addActionListener(e -> loadReceiptFromDisk());
        closeBtn.addActionListener(e -> dispose());

        footer.add(openBtn);
        footer.add(saveBtn);
        footer.add(closeBtn);

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);
    }

    private void saveReceiptToDisk() {
        try {
            File dir = new File(AppConstants.RECEIPTS_DIR);
            File saved = receiptService.saveReceiptBuffered(receipt, dir);
            receiptService.updateReceiptFilePath(receipt);
            JOptionPane.showMessageDialog(this,
                    "Receipt saved using BufferedOutputStream to:\n" + saved.getAbsolutePath(),
                    "Receipt Saved", JOptionPane.INFORMATION_MESSAGE);
        } catch (ReceiptIOException | DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadReceiptFromDisk() {
        JFileChooser chooser = new JFileChooser(new File(AppConstants.RECEIPTS_DIR));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                String content = receiptService.readReceiptBuffered(chooser.getSelectedFile());
                textArea.setText(content);
            } catch (ReceiptIOException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(),
                        "Read Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
