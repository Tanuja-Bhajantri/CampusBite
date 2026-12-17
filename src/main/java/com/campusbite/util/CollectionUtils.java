package com.campusbite.util;

import com.campusbite.model.BaseEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Generic collection helpers demonstrating Module 5 Generics, bounded type parameters,
 * {@link ArrayList}, and explicit {@link Iterator} traversal/removal.
 */
public final class CollectionUtils {

    private CollectionUtils() {
    }

    /**
     * Generic filter method returning a new {@link ArrayList} of matching elements.
     */
    public static <T> List<T> filterList(Collection<T> source, Predicate<T> predicate) {
        List<T> result = new ArrayList<>();
        if (source == null || predicate == null) {
            return result;
        }
        for (T item : source) {
            if (predicate.test(item)) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * Bounded generic method restricting {@code T} to {@link BaseEntity} subclasses.
     */
    public static <T extends BaseEntity> T findById(Collection<T> entities, long targetId) {
        if (entities == null) {
            return null;
        }
        for (T entity : entities) {
            if (entity.getId() != null && entity.getId() == targetId) {
                return entity;
            }
        }
        return null;
    }

    /**
     * Safely removes items matching a predicate using an explicit {@link Iterator}.
     */
    public static <T> int removeIfWithIterator(Collection<T> collection, Predicate<T> predicate) {
        if (collection == null || predicate == null) {
            return 0;
        }
        int removed = 0;
        Iterator<T> iterator = collection.iterator();
        while (iterator.hasNext()) {
            T current = iterator.next();
            if (predicate.test(current)) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }
}
