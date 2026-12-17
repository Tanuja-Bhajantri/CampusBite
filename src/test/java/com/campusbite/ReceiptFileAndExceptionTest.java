package com.campusbite;

import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.EmptyCartException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.Receipt;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.service.OrderService;
import com.campusbite.service.ReceiptService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests FileInputStream, FileOutputStream, BufferedInputStream, BufferedOutputStream,
 * and exception handling paths (custom exceptions, multiple catch, nested try, finally).
 */
class ReceiptFileAndExceptionTest {

    @TempDir
    Path tempDir;

    private ReceiptService receiptService;

    @BeforeEach
    void setUp() throws Exception {
        DatabaseManager.getInstance().initialize(tempDir.resolve("io_test.db").toString());
        receiptService = new ReceiptService();
    }

    @AfterEach
    void tearDown() {
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testRawAndBufferedStreamsAndCsvExport() throws ReceiptIOException {
        // Raw FileOutputStream / FileInputStream
        File rawFile = tempDir.resolve("raw_receipt.txt").toFile();
        receiptService.writeRawReceipt(rawFile, "CAMPUSBITE RAW RECEIPT\nToken: CB-20261215-001");
        String rawRead = receiptService.readRawReceipt(rawFile);
        assertTrue(rawRead.contains("CB-20261215-001"));

        // BufferedOutputStream / BufferedInputStream
        Order order = new Order(1L, "Aarav Patel", PaymentMethod.UPI);
        order.setId(42L);
        order.addItem(new OrderItem(1L, "Masala Dosa", 60.0, 2));

        Receipt receipt = new Receipt(42L, "RCPT-20261215-042", order.formatForReceipt(), null);
        File saved = receiptService.saveReceiptBuffered(receipt, tempDir.resolve("receipts").toFile());
        assertTrue(saved.exists());

        String bufferedRead = receiptService.readReceiptBuffered(saved);
        assertTrue(bufferedRead.contains("GRAND TOTAL"));

        // CSV Export using BufferedOutputStream
        File csvFile = tempDir.resolve("exports/sales.csv").toFile();
        receiptService.exportSalesCsvBuffered(List.of(order), csvFile);
        assertTrue(csvFile.exists());
        String csvContent = receiptService.readReceiptBuffered(csvFile);
        assertTrue(csvContent.contains("OrderId,Student,Subtotal"));
        assertTrue(csvContent.contains("Aarav Patel"));
    }

    @Test
    void testCustomExceptionsAndMissingFiles() {
        assertThrows(ReceiptIOException.class,
                () -> receiptService.readRawReceipt(tempDir.resolve("missing.txt").toFile()));
        assertThrows(ReceiptIOException.class,
                () -> receiptService.readReceiptBuffered(tempDir.resolve("missing_buf.txt").toFile()));

        OrderService orderService = new OrderService();
        StudentUser student = new StudentUser(1L, "student1", "hash", "Aarav",
                "CS202501", "CSE", 500.0, true, null);
        assertThrows(EmptyCartException.class,
                () -> orderService.placeOrder(student, new ShoppingCart(), PaymentMethod.UPI, false));
        assertThrows(ReceiptIOException.class,
                () -> orderService.exportAndVerifyReceipt(99999L, tempDir.toFile()));
    }
}
