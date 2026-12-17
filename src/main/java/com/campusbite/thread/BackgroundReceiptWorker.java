package com.campusbite.thread;

import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.ReceiptIOException;
import com.campusbite.model.Receipt;
import com.campusbite.service.ReceiptService;

import java.io.File;

/**
 * Runnable task that writes a receipt to disk in the background using buffered byte streams
 * and updates the stored file path in SQLite.
 */
public class BackgroundReceiptWorker implements Runnable {

    private final ReceiptService receiptService;
    private final Receipt receipt;
    private final File outputDirectory;
    private volatile File writtenFile;
    private volatile Exception error;

    public BackgroundReceiptWorker(ReceiptService receiptService, Receipt receipt, File outputDirectory) {
        this.receiptService = receiptService;
        this.receipt = receipt;
        this.outputDirectory = outputDirectory;
    }

    @Override
    public void run() {
        try {
            File file = receiptService.saveReceiptBuffered(receipt, outputDirectory);
            receiptService.updateReceiptFilePath(receipt);
            this.writtenFile = file;
        } catch (ReceiptIOException | DatabaseOperationException e) {
            this.error = e;
        }
    }

    public File getWrittenFile() {
        return writtenFile;
    }

    public Exception getError() {
        return error;
    }
}
