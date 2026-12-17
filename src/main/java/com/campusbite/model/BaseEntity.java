package com.campusbite.model;

import com.campusbite.interfaces.Identifiable;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Abstract base class for all persistent domain entities in CampusBite.
 *
 * <p>Demonstrates Module 2 concepts: abstract classes, {@code protected} member access
 * across packages/subclasses, and single/multilevel inheritance roots.
 */
public abstract class BaseEntity implements Identifiable<Long> {

    protected static final DateTimeFormatter TIMESTAMP_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    protected Long id;
    protected String createdAt;

    protected BaseEntity() {
        this.createdAt = LocalDateTime.now().format(TIMESTAMP_FMT);
    }

    protected BaseEntity(Long id, String createdAt) {
        this.id = id;
        this.createdAt = (createdAt != null && !createdAt.isBlank())
                ? createdAt
                : LocalDateTime.now().format(TIMESTAMP_FMT);
    }

    @Override
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Validates entity invariants before persistence or business operations.
     */
    public abstract void validate();
}
