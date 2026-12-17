package com.campusbite.model;

import com.campusbite.model.enums.TokenStatus;
import com.campusbite.util.StringValidator;

import java.util.Objects;

/**
 * Pickup queue token generated automatically for each placed order.
 */
public class Token extends BaseEntity {

    private long orderId;
    private String tokenCode;
    private String tokenDate;
    private int sequenceNo;
    private TokenStatus status;
    private String issuedAt;
    private String readyAt;
    private String collectedAt;

    public Token() {
        super();
        this.status = TokenStatus.WAITING;
        this.issuedAt = this.createdAt;
    }

    public Token(long orderId, String tokenCode, String tokenDate, int sequenceNo) {
        this();
        this.orderId = orderId;
        this.tokenCode = tokenCode;
        this.tokenDate = tokenDate;
        this.sequenceNo = sequenceNo;
    }

    @Override
    public void validate() {
        if (!StringValidator.isValidTokenCode(tokenCode)) {
            throw new IllegalArgumentException("Invalid token code format: " + tokenCode);
        }
        if (sequenceNo <= 0) {
            throw new IllegalArgumentException("Token sequence must be positive.");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Token other)) return false;
        return Objects.equals(tokenCode, other.tokenCode);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tokenCode);
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public String getTokenCode() {
        return tokenCode;
    }

    public void setTokenCode(String tokenCode) {
        this.tokenCode = tokenCode;
    }

    public String getTokenDate() {
        return tokenDate;
    }

    public void setTokenDate(String tokenDate) {
        this.tokenDate = tokenDate;
    }

    public int getSequenceNo() {
        return sequenceNo;
    }

    public void setSequenceNo(int sequenceNo) {
        this.sequenceNo = sequenceNo;
    }

    public TokenStatus getStatus() {
        return status;
    }

    public void setStatus(TokenStatus status) {
        this.status = status;
    }

    public String getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(String issuedAt) {
        this.issuedAt = issuedAt;
    }

    public String getReadyAt() {
        return readyAt;
    }

    public void setReadyAt(String readyAt) {
        this.readyAt = readyAt;
    }

    public String getCollectedAt() {
        return collectedAt;
    }

    public void setCollectedAt(String collectedAt) {
        this.collectedAt = collectedAt;
    }

    @Override
    public String toString() {
        return tokenCode + " [" + status.getDescription() + "]";
    }
}
