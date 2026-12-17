package com.campusbite.thread;

import com.campusbite.dao.OrderDAO;
import com.campusbite.model.Receipt;
import com.campusbite.model.Token;
import com.campusbite.service.ReceiptService;
import com.campusbite.service.TokenService;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Coordinates CampusBite background threads and clean lifecycle shutdown.
 *
 * <p>Demonstrates Module 4: {@link Thread#isAlive()}, {@link Thread#join(long)},
 * thread priorities ({@link Thread#MIN_PRIORITY}, {@link Thread#NORM_PRIORITY},
 * {@link Thread#MAX_PRIORITY}), and inspecting the active thread group.
 */
public class ThreadCoordinator {

    private final KitchenOrderQueue kitchenQueue = new KitchenOrderQueue();
    private KitchenPrepThread kitchenThread;
    private Thread pollerThread;
    private TokenBoardPoller pollerTask;

    public KitchenOrderQueue getKitchenQueue() {
        return kitchenQueue;
    }

    public synchronized void startKitchenPrep(OrderDAO orderDAO, long stepDelayMs) {
        if (kitchenThread != null && kitchenThread.isAlive()) {
            return;
        }
        kitchenThread = new KitchenPrepThread(kitchenQueue, orderDAO, stepDelayMs);
        kitchenThread.setPriority(Thread.NORM_PRIORITY);
        kitchenThread.start();
    }

    public synchronized void stopKitchenPrep() {
        if (kitchenThread != null && kitchenThread.isAlive()) {
            kitchenThread.stopGracefully();
            try {
                kitchenThread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public synchronized boolean isKitchenPrepRunning() {
        return kitchenThread != null && kitchenThread.isAlive();
    }

    public synchronized void startTokenPoller(TokenService tokenService,
                                              Consumer<List<Token>> callback,
                                              long intervalMs) {
        if (pollerThread != null && pollerThread.isAlive()) {
            return;
        }
        pollerTask = new TokenBoardPoller(tokenService, callback, intervalMs);
        pollerThread = new Thread(pollerTask, "TokenBoardPoller");
        pollerThread.setPriority(Thread.MIN_PRIORITY);
        pollerThread.setDaemon(true);
        pollerThread.start();
    }

    public synchronized void stopTokenPoller() {
        if (pollerTask != null) {
            pollerTask.stop();
        }
        if (pollerThread != null && pollerThread.isAlive()) {
            pollerThread.interrupt();
            try {
                pollerThread.join(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Launches a high-priority background receipt writer thread and returns the {@link Thread}
     * so callers can observe {@code isAlive()} or wait via {@code join()}.
     */
    public Thread launchBackgroundReceiptWriter(ReceiptService receiptService, Receipt receipt, File outputDir) {
        BackgroundReceiptWorker worker = new BackgroundReceiptWorker(receiptService, receipt, outputDir);
        Thread t = new Thread(worker, "BackgroundReceipt-" + receipt.getReceiptNumber());
        t.setPriority(Thread.NORM_PRIORITY + 1);
        t.start();
        return t;
    }

    public synchronized void shutdownAll() {
        stopTokenPoller();
        stopKitchenPrep();
        kitchenQueue.clear();
    }

    public List<String> getThreadStatusSnapshot() {
        List<String> info = new ArrayList<>();
        info.add("Current Thread : " + Thread.currentThread().getName()
                + " (priority=" + Thread.currentThread().getPriority() + ")");
        info.add("Kitchen Thread : " + (kitchenThread != null
                ? kitchenThread.getName() + " alive=" + kitchenThread.isAlive()
                  + " priority=" + kitchenThread.getPriority()
                : "Not started"));
        info.add("Token Poller   : " + (pollerThread != null
                ? pollerThread.getName() + " alive=" + pollerThread.isAlive()
                  + " priority=" + pollerThread.getPriority()
                : "Not started"));
        return info;
    }
}
