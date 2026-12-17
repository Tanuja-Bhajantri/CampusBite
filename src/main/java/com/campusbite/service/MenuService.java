package com.campusbite.service;

import com.campusbite.dao.MenuDAO;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.DuplicateMenuItemException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Business service for menu management, in-memory {@link HashMap} lookup cache,
 * {@link TreeSet} tag/category discovery, and overloaded search queries.
 */
public class MenuService {

    private final MenuDAO menuDAO;
    private final Map<Long, MenuItem> menuCache = new HashMap<>();

    public MenuService() {
        this(new MenuDAO());
    }

    public MenuService(MenuDAO menuDAO) {
        this.menuDAO = menuDAO;
    }

    public List<MenuItem> getAllMenuItems() throws DatabaseOperationException {
        List<MenuItem> items = menuDAO.findAll();
        refreshCache(items);
        return items;
    }

    public Map<Long, MenuItem> getMenuLookupCache() throws DatabaseOperationException {
        if (menuCache.isEmpty()) {
            getAllMenuItems();
        }
        return new HashMap<>(menuCache);
    }

    /**
     * Overloaded search 1: keyword search.
     */
    public List<MenuItem> searchMenu(String keyword) throws DatabaseOperationException {
        return searchMenu(keyword, null, false);
    }

    /**
     * Overloaded search 2: category filter.
     */
    public List<MenuItem> searchMenu(MenuCategory category) throws DatabaseOperationException {
        return searchMenu("", category, false);
    }

    /**
     * Overloaded search 3: combined keyword, category, and veg-only filter.
     */
    public List<MenuItem> searchMenu(String keyword, MenuCategory category, boolean vegOnly)
            throws DatabaseOperationException {
        List<MenuItem> all = getAllMenuItems();
        return CollectionUtils.filterList(all, item -> {
            boolean matchesKeyword = item.matchesQuery(keyword);
            boolean matchesCat = (category == null) || item.getCategory() == category;
            boolean matchesVeg = !vegOnly || item.isVeg();
            return matchesKeyword && matchesCat && matchesVeg;
        });
    }

    public List<MenuItem> sortByPriceAscending(List<MenuItem> items) {
        List<MenuItem> copy = new ArrayList<>(items);
        copy.sort(Comparator.comparingDouble(MenuItem::getPrice));
        return copy;
    }

    public List<MenuItem> sortNaturally(List<MenuItem> items) {
        List<MenuItem> copy = new ArrayList<>(items);
        Collections.sort(copy);
        return copy;
    }

    public Set<String> getAllUniqueDietaryTags() throws DatabaseOperationException {
        Set<String> sortedTags = new TreeSet<>();
        for (MenuItem item : getAllMenuItems()) {
            sortedTags.addAll(item.getDietaryTags());
        }
        return sortedTags;
    }

    public List<MenuItem> getLowStockItems(int threshold) throws DatabaseOperationException {
        return CollectionUtils.filterList(getAllMenuItems(), item -> item.getStockQty() <= threshold);
    }

    public MenuItem addMenuItem(MenuItem item) throws DatabaseOperationException, DuplicateMenuItemException {
        MenuItem saved = menuDAO.createItem(item);
        menuCache.put(saved.getId(), saved);
        return saved;
    }

    public boolean updateMenuItem(MenuItem item) throws DatabaseOperationException {
        boolean ok = menuDAO.update(item);
        if (ok && item.getId() != null) {
            menuCache.put(item.getId(), item);
        }
        return ok;
    }

    public boolean restockItem(long itemId, int addedQty) throws DatabaseOperationException {
        if (addedQty <= 0) {
            throw new IllegalArgumentException("Restock quantity must be positive.");
        }
        boolean ok = menuDAO.adjustStock(itemId, addedQty);
        if (ok) {
            getAllMenuItems();
        }
        return ok;
    }

    public boolean deleteMenuItem(long itemId) throws DatabaseOperationException {
        boolean ok = menuDAO.deleteById(itemId);
        if (ok) {
            menuCache.remove(itemId);
        }
        return ok;
    }

    private void refreshCache(List<MenuItem> items) {
        menuCache.clear();
        for (MenuItem item : items) {
            if (item.getId() != null) {
                menuCache.put(item.getId(), item);
            }
        }
    }
}
