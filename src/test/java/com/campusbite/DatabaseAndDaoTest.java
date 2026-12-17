package com.campusbite;

import com.campusbite.dao.MenuDAO;
import com.campusbite.dao.UserDAO;
import com.campusbite.db.DatabaseManager;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.DuplicateMenuItemException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.util.PasswordUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests SQLite schema seeding, UserDAO/MenuDAO CRUD, custom exceptions,
 * and data persistence across database close &amp; reopen (simulated app restart).
 */
class DatabaseAndDaoTest {

    @TempDir
    Path tempDir;

    private String dbPath;
    private UserDAO userDAO;
    private MenuDAO menuDAO;

    @BeforeEach
    void setUp() throws DatabaseOperationException {
        dbPath = tempDir.resolve("test_campusbite.db").toString();
        DatabaseManager.getInstance().initialize(dbPath);
        userDAO = new UserDAO();
        menuDAO = new MenuDAO();
    }

    @AfterEach
    void tearDown() {
        DatabaseManager.getInstance().closeQuietly();
    }

    @Test
    void testInitialSeededUsersAndMenuItemsExist() throws DatabaseOperationException {
        List<User> users = userDAO.findAll();
        List<MenuItem> items = menuDAO.findAll();

        assertEquals(3, users.size());
        assertEquals(26, items.size());

        // Verify idempotent seeding: re-initializing does not duplicate any items
        DatabaseManager.getInstance().closeQuietly();
        DatabaseManager.getInstance().initialize(dbPath);
        assertEquals(26, menuDAO.findAll().size());

        Optional<User> student = userDAO.findByUsername("student1");
        assertTrue(student.isPresent());
        assertTrue(student.get().verifyPassword(PasswordUtil.hash("pass123")));
    }

    @Test
    void testUserCrudOperations() throws DatabaseOperationException {
        StudentUser newStudent = new StudentUser(null, "meera22", PasswordUtil.hash("pass123"),
                "Meera Nair", "IT202509", "IT", 400.0, true, null);
        User saved = userDAO.save(newStudent);
        assertNotNull(saved.getId());

        Optional<User> loaded = userDAO.findById(saved.getId());
        assertTrue(loaded.isPresent());
        assertEquals("Meera Nair", loaded.get().getFullName());

        assertTrue(userDAO.updateWalletBalance(saved.getId(), 550.0));
        StudentUser updated = (StudentUser) userDAO.findById(saved.getId()).orElseThrow();
        assertEquals(550.0, updated.getWalletBalance(), 0.001);

        assertTrue(userDAO.deleteById(saved.getId()));
        assertTrue(userDAO.findById(saved.getId()).isEmpty());
    }

    @Test
    void testMenuCrudDuplicateAndPersistenceAcrossRestart()
            throws DatabaseOperationException, DuplicateMenuItemException {
        MenuItem burger = new MenuItem(null, "Campus Veg Burger", MenuCategory.SNACKS,
                "Grilled herb patty burger", 75.0, 15, 5, true, true, "VEG,POPULAR", null);
        MenuItem created = menuDAO.createItem(burger);
        assertNotNull(created.getId());

        // Duplicate item name triggers custom DuplicateMenuItemException
        MenuItem dup = new MenuItem(null, "Campus Veg Burger", MenuCategory.SNACKS,
                "Duplicate", 80.0, 5, 5, true, true, "VEG", null);
        assertThrows(DuplicateMenuItemException.class, () -> menuDAO.createItem(dup));

        created.setPrice(79.0);
        created.setStockQty(20);
        assertTrue(menuDAO.update(created));

        assertFalse(menuDAO.searchByKeyword("Burger").isEmpty());
        assertFalse(menuDAO.findByCategory(MenuCategory.SNACKS).isEmpty());

        // Simulate application restart: close DB connection and reopen the same SQLite file
        DatabaseManager.getInstance().closeQuietly();
        DatabaseManager.getInstance().initialize(dbPath);

        MenuItem reloaded = menuDAO.findById(created.getId()).orElseThrow();
        assertEquals("Campus Veg Burger", reloaded.getName());
        assertEquals(79.0, reloaded.getPrice(), 0.001);
        assertEquals(20, reloaded.getStockQty());

        assertTrue(menuDAO.deleteById(created.getId()));
    }
}
