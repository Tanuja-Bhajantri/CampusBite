package com.campusbite;

import com.campusbite.config.AppConstants;
import com.campusbite.config.SecurityConstants;
import com.campusbite.exception.CampusBiteException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.exception.InvalidCredentialsException;
import com.campusbite.util.SystemInfoUtil;
import com.formdev.flatlaf.FlatLightLaf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Phase 1 verification test: validates Maven dependencies (FlatLaf, SQLite JDBC, JUnit),
 * configuration constants, JVM info utility, and custom exception hierarchy.
 */
class Phase1SetupTest {

    @Test
    void testConstantsAndPrimitives() {
        assertEquals("CampusBite", AppConstants.APP_NAME);
        assertEquals(0.05, AppConstants.GST_RATE, 0.0001);
        assertEquals("data/campusbite.db", AppConstants.DEFAULT_DB_PATH);
        assertEquals(3, AppConstants.PAYMENT_MODE_LABELS.length);
        assertEquals("CB", SecurityConstants.TOKEN_PREFIX);
    }

    @Test
    void testCustomExceptionHierarchy() {
        InvalidCredentialsException authEx = new InvalidCredentialsException("Bad login");
        assertInstanceOf(CampusBiteException.class, authEx);
        assertEquals("AUTH_001", authEx.getErrorCode());

        InsufficientStockException stockEx = new InsufficientStockException("Masala Dosa", 5, 2);
        assertInstanceOf(RuntimeException.class, stockEx);
        assertEquals("Masala Dosa", stockEx.getItemName());
        assertEquals(5, stockEx.getRequestedQty());
        assertEquals(2, stockEx.getAvailableQty());
    }

    @Test
    void testDependenciesOnClasspath() throws ClassNotFoundException {
        assertNotNull(Class.forName("org.sqlite.JDBC"));
        assertNotNull(FlatLightLaf.class);
        assertTrue(SystemInfoUtil.getJvmSummary().contains("CampusBite"));
        assertFalse(SystemInfoUtil.runGarbageCollectionDemo().isBlank());
    }
}
