package com.campusbite.model;

import com.campusbite.interfaces.Printable;
import com.campusbite.util.StringValidator;

/**
 * Persisted receipt record linking an {@link Order} and {@link Token} to a saved receipt file.
 */
public class Receipt extends BaseEntity implements Printable {

    private long orderId;
    private String receiptNumber;
    private String receiptText;
    private String filePath;
    private String generatedAt;

    public Receipt() {
        super();
        this.generatedAt = this.createdAt;
    }

    public Receipt(long orderId, String receiptNumber, String receiptText, String filePath) {
        this();
        this.orderId = orderId;
        this.receiptNumber = receiptNumber;
        this.receiptText = receiptText;
        this.filePath = filePath;
    }

    @Override
    public String formatForReceipt() {
        if (StringValidator.isNotBlank(receiptText)) {
            return receiptText;
        }
        return getHeaderBanner() + "\nReceipt No: " + receiptNumber + "\nOrder ID: " + orderId;
    }

    @Override
    public void validate() {
        if (!StringValidator.isNotBlank(receiptNumber)) {
            throw new IllegalArgumentException("Receipt number is required.");
        }
        if (!StringValidator.isNotBlank(receiptText)) {
            throw new IllegalArgumentException("Receipt text cannot be blank.");
        }
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public void setReceiptNumber(String receiptNumber) {
        this.receiptNumber = receiptNumber;
    }

    public String getReceiptText() {
        return receiptText;
    }

    public void setReceiptText(String receiptText) {
        this.receiptText = receiptText;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(String generatedAt) {
        this.generatedAt = generatedAt;
    }
}
