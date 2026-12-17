package com.campusbite.util;

/**
 * Array-backed generic LIFO Stack implementation.
 *
 * <p>Demonstrates Module 1 (Stack application, 1D arrays, constructors, {@code this})
 * and Module 5 (Generics / Generic classes). Used in CampusBite for Cart Undo history.
 *
 * @param <T> type of elements stored in the stack
 */
public class GenericStack<T> {

    private final Object[] elements;
    private int top;

    public GenericStack(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Stack capacity must be positive.");
        }
        this.elements = new Object[capacity];
        this.top = -1;
    }

    public void push(T item) {
        if (isFull()) {
            // Shift left by one so the newest undo action is never lost
            for (int i = 0; i < elements.length - 1; i++) {
                elements[i] = elements[i + 1];
            }
            elements[elements.length - 1] = item;
            return;
        }
        elements[++top] = item;
    }

    @SuppressWarnings("unchecked")
    public T pop() {
        if (isEmpty()) {
            throw new IllegalStateException("Stack is empty. Nothing to pop.");
        }
        T value = (T) elements[top];
        elements[top--] = null; // Help garbage collection
        return value;
    }

    @SuppressWarnings("unchecked")
    public T peek() {
        if (isEmpty()) {
            throw new IllegalStateException("Stack is empty.");
        }
        return (T) elements[top];
    }

    public boolean isEmpty() {
        return top == -1;
    }

    public boolean isFull() {
        return top == elements.length - 1;
    }

    public int size() {
        return top + 1;
    }

    public int getCapacity() {
        return elements.length;
    }

    public void clear() {
        for (int i = 0; i <= top; i++) {
            elements[i] = null;
        }
        top = -1;
    }
}
