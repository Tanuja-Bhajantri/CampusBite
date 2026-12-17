package com.campusbite.service;

import com.campusbite.dao.TokenDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Token;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Service for automatic token generation coordination and live token board queries.
 *
 * <p>Declared {@code final} (Module 2: {@code final} with inheritance) and uses
 * {@code synchronized} methods for thread-safe token numbering.
 */
public final class TokenService {

    private final TokenDAO tokenDAO;
    private int memorySequenceCounter = 0;

    public TokenService() {
        this(new TokenDAO());
    }

    public TokenService(TokenDAO tokenDAO) {
        this.tokenDAO = tokenDAO;
    }

    /**
     * Thread-safe synchronized sequence helper demonstrating concurrency protection
     * when multiple checkout threads request token codes simultaneously.
     */
    public synchronized String generateThreadSafeTokenCode() {
        memorySequenceCounter++;
        return TokenDAO.formatTokenCode(LocalDate.now(), memorySequenceCounter);
    }

    public Optional<Token> getTokenForOrder(long orderId) throws DatabaseOperationException {
        return tokenDAO.findByOrderId(orderId);
    }

    public Optional<Token> findByCode(String tokenCode) throws DatabaseOperationException {
        return tokenDAO.findByTokenCode(tokenCode);
    }

    public List<Token> getActiveTokens() throws DatabaseOperationException {
        return tokenDAO.findActiveTokens();
    }

    public List<Token> getAllTokens() throws DatabaseOperationException {
        return tokenDAO.findAll();
    }
}
