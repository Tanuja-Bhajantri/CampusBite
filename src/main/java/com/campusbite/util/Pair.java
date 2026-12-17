package com.campusbite.util;

import java.util.Objects;

/**
 * Generic class with two type parameters.
 *
 * <p>Demonstrates Module 5: Generic classes with two type parameters
 * (for example, {@code Pair<Order, Token>} or {@code Pair<MenuCategory, Double>}).
 *
 * @param <K> first value type
 * @param <V> second value type
 */
public class Pair<K, V> {

    private final K first;
    private final V second;

    public Pair(K first, V second) {
        this.first = first;
        this.second = second;
    }

    public K getFirst() {
        return first;
    }

    public V getSecond() {
        return second;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Pair<?, ?> other)) return false;
        return Objects.equals(first, other.first) && Objects.equals(second, other.second);
    }

    @Override
    public int hashCode() {
        return Objects.hash(first, second);
    }

    @Override
    public String toString() {
        return "Pair[" + first + ", " + second + "]";
    }
}
