package com.campusbite.interfaces;

/**
 * Generic contract for entities that carry a typed unique identifier.
 *
 * @param <ID> identifier type (e.g., Integer, Long)
 */
public interface Identifiable<ID> {
    ID getId();
}
