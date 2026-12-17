package com.campusbite.thread;

import com.campusbite.dao.OrderDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.Order;
import com.campusbite.model.enums.OrderStatus;

/**
 * Background worker extending {@link Thread} that processes placed kitchen orders safely.
 *
 * <p>Demonstrates Module 4: creating a thread by extending {@link Thread},
 * thread naming, thread priority, and graceful shutdown.
 */
public class KitchenPrepThread extends Thread {

    private final KitchenOrderQueue queue;
    private final OrderDAO orderDAO;
    private final long stepDelayMs;
    private volatile boolean running = true;
    private volatile int processedCount = 0;

    public KitchenPrepThread(KitchenOrderQueue queue, OrderDAO orderDAO, long stepDelayMs) {
        super("KitchenPrepThread");
        this.queue = queue;
        this.orderDAO = orderDAO;
        this.stepDelayMs = Math.max(20L, stepDelayMs);
        setPriority(Thread.NORM_PRIORITY);
    }

    @Override
    public void run() {
        while (running && !isInterrupted()) {
            try {
                Order order = queue.takeNext();
                if (order == null || order.getId() == null) {
                    continue;
                }
                processOrder(order.getId());
                processedCount++;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void processOrder(long orderId) throws InterruptedException {
        try {
            orderDAO.updateOrderStatus(orderId, OrderStatus.PREPARING);
            Thread.sleep(stepDelayMs);
            if (running && !isInterrupted()) {
                orderDAO.updateOrderStatus(orderId, OrderStatus.READY);
            }
        } catch (DatabaseOperationException | InvalidOrderStateException ignored) {
            // Order may have already been advanced or cancelled manually by Admin
        }
    }

    public int getProcessedCount() {
        return processedCount;
    }

    public void stopGracefully() {
        running = false;
        interrupt();
    }
}
