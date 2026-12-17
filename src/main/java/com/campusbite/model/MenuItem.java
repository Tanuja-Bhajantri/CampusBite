package com.campusbite.model;

import com.campusbite.config.AppConstants;
import com.campusbite.interfaces.Searchable;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.util.StringValidator;

import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Represents a food or beverage item on the campus canteen menu.
 *
 * <p>Demonstrates constructors (default, parameterized, copy), {@code this} chaining,
 * {@link Boolean} and {@link Character} wrapper classes, {@link TreeSet} dietary tags,
 * {@link Comparable} sorting, and {@code equals}/{@code hashCode} for collection storage.
 */
public class MenuItem extends BaseEntity implements Searchable, Comparable<MenuItem> {

    private String name;
    private MenuCategory category;
    private String description;
    private double price;
    private int stockQty;
    private int prepMinutes;
    private boolean veg;
    private Boolean available;
    private Character vegBadge;
    private Set<String> dietaryTags;

    public MenuItem() {
        super();
        this.category = MenuCategory.SNACKS;
        this.prepMinutes = AppConstants.DEFAULT_PREP_MINUTES;
        this.veg = true;
        this.available = Boolean.TRUE;
        this.vegBadge = Character.valueOf(AppConstants.VEG_BADGE);
        this.dietaryTags = new TreeSet<>();
    }

    public MenuItem(Long id, String name, MenuCategory category, String description,
                    double price, int stockQty, int prepMinutes, boolean veg,
                    boolean available, String rawTags, String createdAt) {
        super(id, createdAt);
        this.name = name;
        this.category = category;
        this.description = description;
        this.price = price;
        this.stockQty = stockQty;
        this.prepMinutes = prepMinutes;
        setVeg(veg);
        this.available = Boolean.valueOf(available);
        this.dietaryTags = StringValidator.parseDietaryTags(rawTags);
    }

    /**
     * Copy constructor (Module 1: constructors &amp; objects as parameters).
     */
    public MenuItem(MenuItem other) {
        this(other.id, other.name, other.category, other.description,
                other.price, other.stockQty, other.prepMinutes, other.veg,
                Boolean.TRUE.equals(other.available), String.join(",", other.dietaryTags), other.createdAt);
    }

    public boolean isOrderable() {
        // Demonstrates Boolean.logicalAnd wrapper helper
        return Boolean.logicalAnd(Boolean.TRUE.equals(available), stockQty > 0);
    }

    @Override
    public boolean matchesQuery(String query) {
        String q = Searchable.normalizeQuery(query);
        if (q.isEmpty()) {
            return true;
        }
        return (name != null && name.toLowerCase().contains(q))
                || (description != null && description.toLowerCase().contains(q))
                || (category != null && category.getDisplayName().toLowerCase().contains(q));
    }

    @Override
    public void validate() {
        if (!StringValidator.isNotBlank(name)) {
            throw new IllegalArgumentException("Menu item name is required.");
        }
        if (price <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero.");
        }
        if (stockQty < 0) {
            throw new IllegalArgumentException("Stock quantity cannot be negative.");
        }
    }

    @Override
    public int compareTo(MenuItem other) {
        int catCompare = Integer.compare(
                this.category != null ? this.category.getSortOrder() : 99,
                other.category != null ? other.category.getSortOrder() : 99
        );
        if (catCompare != 0) {
            return catCompare;
        }
        return String.valueOf(this.name).compareToIgnoreCase(String.valueOf(other.name));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MenuItem other)) return false;
        if (this.id != null && other.id != null) {
            return Objects.equals(this.id, other.id);
        }
        return Objects.equals(this.name, other.name);
    }

    @Override
    public int hashCode() {
        return id != null ? Objects.hash(id) : Objects.hash(name);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public MenuCategory getCategory() {
        return category;
    }

    public void setCategory(MenuCategory category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public int getStockQty() {
        return stockQty;
    }

    public void setStockQty(int stockQty) {
        this.stockQty = stockQty;
    }

    public int getPrepMinutes() {
        return prepMinutes;
    }

    public void setPrepMinutes(int prepMinutes) {
        this.prepMinutes = prepMinutes;
    }

    public boolean isVeg() {
        return veg;
    }

    public void setVeg(boolean veg) {
        this.veg = veg;
        this.vegBadge = Character.valueOf(veg ? AppConstants.VEG_BADGE : AppConstants.NON_VEG_BADGE);
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available != null ? available : Boolean.FALSE;
    }

    public Character getVegBadge() {
        return vegBadge;
    }

    public Set<String> getDietaryTags() {
        return dietaryTags;
    }

    public void setDietaryTags(Set<String> dietaryTags) {
        this.dietaryTags = dietaryTags != null ? new TreeSet<>(dietaryTags) : new TreeSet<>();
    }

    public String getDietaryTagsCsv() {
        return String.join(",", dietaryTags);
    }

    @Override
    public String toString() {
        return String.format("%s [%c] - %c%.2f", name, vegBadge, AppConstants.CURRENCY_SYMBOL, price);
    }
}
