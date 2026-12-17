package com.campusbite.service;

import com.campusbite.config.AppConstants;
import com.campusbite.dao.ReceiptDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.Order;
import com.campusbite.model.Receipt;
import com.campusbite.model.Token;
import com.campusbite.util.StringValidator;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * Handles receipt creation, database lookup, and local disk File I/O.
 *
 * <p>Demonstrates Module 4 I/O streams: {@link FileInputStream}, {@link FileOutputStream},
 * {@link BufferedInputStream}, and {@link BufferedOutputStream}, alongside Module 3
 * {@code try}/{@code catch}/{@code finally} and {@link ReceiptIOException}.
 */
public class ReceiptService {

    private final ReceiptDAO receiptDAO;

    public ReceiptService() {
        this(new ReceiptDAO());
    }

    public ReceiptService(ReceiptDAO receiptDAO) {
        this.receiptDAO = receiptDAO;
    }

    public String buildReceiptText(Order order, Token token) {
        StringBuilder sb = new StringBuilder();
        sb.append(order.formatForReceipt());
        if (token != null) {
            sb.append("Token Code: ").append(token.getTokenCode()).append('\n');
            sb.append("Status    : ").append(token.getStatus().getDescription()).append('\n');
        }
        sb.append("Thank you for dining at CampusBite!\n");
        return sb.toString();
    }

    /**
     * Writes raw receipt bytes using {@link FileOutputStream} directly.
     */
    public File writeRawReceipt(File targetFile, String content) throws ReceiptIOException {
        ensureParentDir(targetFile);
        FileOutputStream fos = null;
        try {
            fos = new FileOutputStream(targetFile);
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            fos.write(bytes);
            fos.flush();
            return targetFile;
        } catch (IOException e) {
            throw new ReceiptIOException("Failed writing receipt file: " + targetFile.getPath(), e);
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    /**
     * Reads raw receipt bytes using {@link FileInputStream} and {@code new String(byte[], Charset)}.
     */
    public String readRawReceipt(File sourceFile) throws ReceiptIOException {
        if (sourceFile == null || !sourceFile.exists()) {
            throw new ReceiptIOException("Receipt file not found: " + sourceFile, null);
        }
        try (FileInputStream fis = new FileInputStream(sourceFile);
             ByteArrayOutputStream buffer = new ByteArrayOutputStream()) {
            byte[] chunk = new byte[1024];
            int bytesRead;
            while ((bytesRead = fis.read(chunk)) != -1) {
                buffer.write(chunk, 0, bytesRead);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ReceiptIOException("Failed reading receipt file: " + sourceFile.getPath(), e);
        }
    }

    /**
     * Saves a {@link Receipt} to disk using {@link BufferedOutputStream} wrapping {@link FileOutputStream}.
     */
    public File saveReceiptBuffered(Receipt receipt, File directory) throws ReceiptIOException {
        if (receipt == null) {
            throw new IllegalArgumentException("Receipt cannot be null.");
        }
        File dir = directory != null ? directory : new File(AppConstants.RECEIPTS_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new ReceiptIOException("Could not create receipts directory: " + dir.getPath(), null);
        }
        String fileName = StringValidator.sanitizeFilename(receipt.getReceiptNumber());
        File outputFile = new File(dir, fileName);

        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outputFile))) {
            bos.write(receipt.formatForReceipt().getBytes(StandardCharsets.UTF_8));
            bos.flush();
            receipt.setFilePath(outputFile.getPath());
            return outputFile;
        } catch (IOException e) {
            throw new ReceiptIOException("Buffered receipt write failed: " + outputFile.getPath(), e);
        }
    }

    /**
     * Reads a receipt file using {@link BufferedInputStream} wrapping {@link FileInputStream}.
     */
    public String readReceiptBuffered(File sourceFile) throws ReceiptIOException {
        if (sourceFile == null || !sourceFile.exists()) {
            throw new ReceiptIOException("Receipt file does not exist: " + sourceFile, null);
        }
        try (BufferedInputStream bis = new BufferedInputStream(new FileInputStream(sourceFile));
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int count;
            while ((count = bis.read(buffer)) != -1) {
                out.write(buffer, 0, count);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ReceiptIOException("Buffered receipt read failed: " + sourceFile.getPath(), e);
        }
    }

    /**
     * Exports order billing summary to CSV using {@link BufferedOutputStream} + {@link FileOutputStream}.
     */
    public File exportSalesCsvBuffered(List<Order> orders, File targetCsv) throws ReceiptIOException {
        ensureParentDir(targetCsv);
        StringBuilder csv = new StringBuilder();
        csv.append("OrderId,Student,Subtotal,Discount,Tax,GrandTotal,PaymentMethod,Status,PlacedAt\n");
        if (orders != null) {
            for (Order o : orders) {
                csv.append(o.getId()).append(',')
                   .append('"').append(safeCsv(o.getStudentName())).append('"').append(',')
                   .append(o.getSubtotal()).append(',')
                   .append(o.getDiscountAmount()).append(',')
                   .append(o.getTaxAmount()).append(',')
                   .append(o.getGrandTotal()).append(',')
                   .append(o.getPaymentMethod().name()).append(',')
                   .append(o.getStatus().name()).append(',')
                   .append('"').append(safeCsv(o.getCreatedAt())).append('"').append('\n');
            }
        }

        try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(targetCsv))) {
            bos.write(csv.toString().getBytes(StandardCharsets.UTF_8));
            bos.flush();
            return targetCsv;
        } catch (IOException e) {
            throw new ReceiptIOException("Failed exporting sales CSV: " + targetCsv.getPath(), e);
        }
    }

    public Optional<Receipt> findByOrderId(long orderId) throws DatabaseOperationException {
        return receiptDAO.findByOrderId(orderId);
    }

    public List<Receipt> findAllReceipts() throws DatabaseOperationException {
        return receiptDAO.findAll();
    }

    public boolean updateReceiptFilePath(Receipt receipt) throws DatabaseOperationException {
        return receiptDAO.update(receipt);
    }

    private void ensureParentDir(File file) {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }

    private String safeCsv(String value) {
        return value == null ? "" : value.replace("\"", "\"\"");
    }
}
