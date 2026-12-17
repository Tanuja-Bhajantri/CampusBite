package com.campusbite;

import com.campusbite.exception.InsufficientStockException;
import com.campusbite.exception.InvalidOrderStateException;
import com.campusbite.model.AdminUser;
import com.campusbite.model.MenuItem;
import com.campusbite.model.Order;
import com.campusbite.model.OrderItem;
import com.campusbite.model.ShoppingCart;
import com.campusbite.model.StudentUser;
import com.campusbite.model.User;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.model.enums.OrderStatus;
import com.campusbite.model.enums.PaymentMethod;
import com.campusbite.model.enums.UserRole;
import com.campusbite.util.CollectionUtils;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests inheritance, dynamic method dispatch, custom collections, Iterator, and Order billing.
 */
class DomainModelAndCollectionsTest {

    @Test
    void testInheritanceAndDynamicMethodDispatch() {
        User student = new StudentUser(1L, "student1", "hash123", "Aarav Patel",
                "CS202501", "CSE", 500.0, true, null);
        User admin = new AdminUser(2L, "admin", "hash999", "Ramesh Rao",
                "STF01", (byte) 2, true, null);

        // Dynamic method dispatch via base User reference
        assertEquals(UserRole.STUDENT, student.getRole());
        assertEquals(UserRole.ADMIN, admin.getRole());
        assertTrue(student.getDashboardTitle().contains("CS202501"));
        assertTrue(admin.getDashboardTitle().contains("Booth #2"));
        assertTrue(student.verifyPassword("hash123"));
        assertFalse(student.verifyPassword("wrong"));
    }

    @Test
    void testMenuItemInHashSetAndTreeSet() {
        MenuItem dosa = new MenuItem(1L, "Masala Dosa", MenuCategory.BREAKFAST, "Crispy dosa",
                60.0, 20, 6, true, true, "veg,south-indian", null);
        MenuItem chai = new MenuItem(2L, "Masala Chai", MenuCategory.BEVERAGES, "Hot tea",
                20.0, 50, 3, true, true, "hot,veg", null);
        MenuItem duplicateDosa = new MenuItem(dosa); // Copy constructor

        Set<MenuItem> hashSet = new HashSet<>();
        hashSet.add(dosa);
        hashSet.add(chai);
        hashSet.add(duplicateDosa);
        assertEquals(2, hashSet.size());

        TreeSet<MenuItem> sortedSet = new TreeSet<>(hashSet);
        assertEquals("Masala Dosa", sortedSet.first().getName()); // BREAKFAST (1) before BEVERAGES (4)
        assertTrue(dosa.matchesQuery("dosa"));
        assertEquals(Character.valueOf('V'), dosa.getVegBadge());
    }

    @Test
    void testShoppingCartCollectionsAndIteratorRemoval() {
        MenuItem dosa = new MenuItem(1L, "Masala Dosa", MenuCategory.BREAKFAST, "Crispy dosa",
                60.0, 10, 6, true, true, "veg", null);
        MenuItem biryani = new MenuItem(2L, "Veg Biryani", MenuCategory.LUNCH, "Spiced rice",
                120.0, 5, 8, true, true, "veg", null);

        ShoppingCart cart = new ShoppingCart();
        cart.addItem(dosa, 2);
        cart.addItem(biryani, 1);

        assertEquals(240.0, cart.calculateSubtotal(), 0.001);
        assertEquals(3, cart.getTotalItemCount());

        // TreeMap category breakdown sorted by MenuCategory enum order
        Map<MenuCategory, Double> breakdown = cart.getCategoryTotals();
        assertEquals(120.0, breakdown.get(MenuCategory.BREAKFAST), 0.001);
        assertEquals(120.0, breakdown.get(MenuCategory.LUNCH), 0.001);

        // Favorites HashSet & LinkedList history
        assertTrue(cart.toggleFavorite(1L));
        assertFalse(cart.toggleFavorite(1L));
        assertFalse(cart.getActionHistory().isEmpty());

        // Stock limit check
        assertThrows(InsufficientStockException.class, () -> cart.addItem(biryani, 10));

        // Iterator-based unavailable item removal
        dosa.setAvailable(false);
        int removed = cart.removeUnavailableItems();
        assertEquals(1, removed);
        assertEquals(1, cart.getItemsAsList().size());

        // Generic CollectionUtils filter
        List<OrderItem> highValue = CollectionUtils.filterList(
                List.of(new OrderItem(2L, "Veg Biryani", 120.0, 1)),
                item -> item.getLineTotal() >= 100.0
        );
        assertEquals(1, highValue.size());
    }

    @Test
    void testOrderBillingReceiptAndQueue() throws InvalidOrderStateException {
        StudentUser student = new StudentUser(1L, "student1", "hash", "Aarav Patel",
                "CS202501", "CSE", 500.0, true, null);
        Order order = new Order(student.getId(), student.getFullName(), PaymentMethod.CAMPUS_WALLET);
        order.setId(101L);
        order.addItem(new OrderItem(1L, "Masala Dosa", 100.0, 2));
        order.recalculateTotals(student.getDiscountRate()); // 5% discount on 200 = 10 -> taxable 190 -> 5% GST 9.50 -> 199.50

        assertEquals(200.0, order.calculateSubtotal(), 0.001);
        assertEquals(10.0, order.getDiscountAmount(), 0.001);
        assertEquals(9.50, order.getTaxAmount(), 0.001);
        assertEquals(199.50, order.calculateGrandTotal(), 0.001);
        assertTrue(order.formatForReceipt().contains("GRAND TOTAL"));

        // Queue<Order> backed by LinkedList
        Queue<Order> kitchenQueue = new LinkedList<>();
        kitchenQueue.offer(order);
        Order next = kitchenQueue.poll();
        assertNotNull(next);

        next.transitionStatus(OrderStatus.PREPARING);
        next.transitionStatus(OrderStatus.READY);
        next.transitionStatus(OrderStatus.COMPLETED);
        assertThrows(InvalidOrderStateException.class, () -> next.transitionStatus(OrderStatus.PREPARING));
    }
}
