package com.campusbite.interfaces;

/**
 * Search contract for filterable entities such as {@code MenuItem}.
 *
 * <p>Demonstrates Module 2 interface with {@code static} utility method.
 */
public interface Searchable {

    boolean matchesQuery(String query);

    static String normalizeQuery(String query) {
        return query == null ? "" : query.trim().toLowerCase();
    }
}
