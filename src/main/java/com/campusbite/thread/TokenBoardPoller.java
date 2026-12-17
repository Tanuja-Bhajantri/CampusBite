package com.campusbite.thread;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.model.Token;
import com.campusbite.service.TokenService;

import java.util.List;
import java.util.function.Consumer;

/**
 * Low-priority background {@link Runnable} that polls active pickup tokens for the Live Token Board.
 */
public class TokenBoardPoller implements Runnable {

    private final TokenService tokenService;
    private final Consumer<List<Token>> onTokensFetched;
    private final long intervalMs;
    private volatile boolean running = true;

    public TokenBoardPoller(TokenService tokenService, Consumer<List<Token>> onTokensFetched, long intervalMs) {
        this.tokenService = tokenService;
        this.onTokensFetched = onTokensFetched;
        this.intervalMs = intervalMs > 0 ? intervalMs : AppConstants.POLL_INTERVAL_MS;
    }

    @Override
    public void run() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                List<Token> active = tokenService.getActiveTokens();
                if (onTokensFetched != null) {
                    onTokensFetched.accept(active);
                }
                Thread.sleep(intervalMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (DatabaseOperationException ignored) {
                // Keep polling quietly on transient DB busy states
            }
        }
    }

    public void stop() {
        running = false;
    }
}
