package com.campusbite.thread;

import com.campusbite.model.Order;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;

/**
 * Thread-safe FIFO kitchen order queue backed by {@link LinkedList}.
 *
 * <p>Demonstrates Module 4 synchronization ({@code synchronized}, {@code wait()}, {@code notifyAll()})
 * and Module 5 {@link Queue} / {@link LinkedList}.
 */
public class KitchenOrderQueue {

    private final Queue<Order> queue = new LinkedList<>();

    public synchronized void enqueue(Order order) {
        if (order == null) {
            return;
        }
        queue.offer(order);
        notifyAll();
    }

    public synchronized Order takeNext() throws InterruptedException {
        while (queue.isEmpty()) {
            wait();
        }
        return queue.poll();
    }

    public synchronized Order pollNow() {
        return queue.poll();
    }

    public synchronized int size() {
        return queue.size();
    }

    public synchronized List<Order> snapshot() {
        return new ArrayList<>(queue);
    }

    public synchronized void clear() {
        queue.clear();
        notifyAll();
    }
}
