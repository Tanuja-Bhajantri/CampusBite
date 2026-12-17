package com.campusbite.ui.panels;

import com.campusbite.config.AppConstants;
import com.campusbite.exception.DatabaseOperationException;
import com.campusbite.exception.InsufficientStockException;
import com.campusbite.model.MenuItem;
import com.campusbite.model.enums.MenuCategory;
import com.campusbite.service.BillingService;
import com.campusbite.service.CartService;
import com.campusbite.service.MenuService;
import com.campusbite.ui.ThemeManager;
import com.campusbite.ui.components.FoodItemCard;
import com.campusbite.ui.components.WrapPanel;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Student Food Menu screen with live keyword search, category filter, veg-only filter,
 * sorting, and responsive {@link FoodItemCard} grid.
 */
public class MenuBrowserPanel extends JPanel {

    private final MenuService menuService;
    private final CartService cartService;
    private final BillingService billingService = new BillingService();
    private final Runnable onCartUpdated;

    private final JTextField searchField = new JTextField(14);
    private final JComboBox<String> categoryCombo = new JComboBox<>();
    private final JCheckBox vegOnlyCheck = new JCheckBox("Veg Only");
    private final JComboBox<String> sortCombo = new JComboBox<>(new String[]{"Category & Name", "Price: Low to High"});
    private final WrapPanel cardsGrid = new WrapPanel(14, 14);
    private final Map<Long, FoodItemCard> cardByItemId = new HashMap<>();
    private final JLabel liveCartSummaryLbl = new JLabel();

    public MenuBrowserPanel(MenuService menuService, CartService cartService, Runnable onCartUpdated) {
        this.menuService = menuService;
        this.cartService = cartService;
        this.onCartUpdated = onCartUpdated;
        buildUI();
        refreshMenu();
    }

    private void buildUI() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        // Responsive wrapping filter toolbar card (prevents Reset button cropping on resize)
        WrapPanel filterBar = new WrapPanel(10, 8);
        filterBar.setOpaque(true);
        filterBar.setBackground(ThemeManager.CARD_BG);
        filterBar.setBorder(ThemeManager.createCardBorder());

        categoryCombo.addItem("All Categories");
        for (MenuCategory cat : MenuCategory.values()) {
            categoryCombo.addItem(cat.name());
        }

        vegOnlyCheck.setOpaque(false);
        vegOnlyCheck.setFont(ThemeManager.FONT_BODY_BOLD);

        JButton searchBtn = ThemeManager.createPrimaryButton("Search");
        JButton resetBtn = ThemeManager.createSecondaryButton("Reset");
        Insets btnMargin = new Insets(6, 16, 6, 16);
        searchBtn.setMargin(btnMargin);
        resetBtn.setMargin(btnMargin);
        searchBtn.setMinimumSize(searchBtn.getPreferredSize());
        resetBtn.setMinimumSize(resetBtn.getPreferredSize());

        searchBtn.addActionListener(e -> refreshMenu());
        searchField.addActionListener(e -> refreshMenu());
        categoryCombo.addActionListener(e -> refreshMenu());
        vegOnlyCheck.addActionListener(e -> refreshMenu());
        sortCombo.addActionListener(e -> refreshMenu());
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            categoryCombo.setSelectedIndex(0);
            vegOnlyCheck.setSelected(false);
            sortCombo.setSelectedIndex(0);
            refreshMenu();
        });

        filterBar.add(new JLabel("Search:"));
        filterBar.add(searchField);
        filterBar.add(new JLabel("Category:"));
        filterBar.add(categoryCombo);
        filterBar.add(vegOnlyCheck);
        filterBar.add(new JLabel("Sort:"));
        filterBar.add(sortCombo);
        filterBar.add(searchBtn);
        filterBar.add(resetBtn);

        JScrollPane scrollPane = new JScrollPane(cardsGrid);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(ThemeManager.CREAM_BG);
        scrollPane.getVerticalScrollBar().setUnitIncrement(18);

        JPanel summaryBar = ThemeManager.createCardPanel();
        summaryBar.setLayout(new BorderLayout());
        liveCartSummaryLbl.setFont(ThemeManager.FONT_BODY_BOLD);
        liveCartSummaryLbl.setForeground(ThemeManager.SIDEBAR_DARK_GREEN);
        summaryBar.add(liveCartSummaryLbl, BorderLayout.WEST);

        add(filterBar, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(summaryBar, BorderLayout.SOUTH);
        updateLiveCartSummary();

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                filterBar.revalidate();
            }
        });
    }

    public void refreshMenu() {
        try {
            String keyword = searchField.getText();
            String selectedCat = (String) categoryCombo.getSelectedItem();
            MenuCategory category = (selectedCat != null && !"All Categories".equals(selectedCat))
                    ? MenuCategory.valueOf(selectedCat)
                    : null;
            boolean vegOnly = vegOnlyCheck.isSelected();

            List<MenuItem> items = menuService.searchMenu(keyword, category, vegOnly);
            if (sortCombo.getSelectedIndex() == 1) {
                items = menuService.sortByPriceAscending(items);
            } else {
                items = menuService.sortNaturally(items);
            }

            Set<Long> favorites = cartService.getCart().getFavoriteMenuIds();
            cardsGrid.removeAll();
            cardByItemId.clear();
            if (items.isEmpty()) {
                JLabel emptyLbl = new JLabel("No menu items match your filter.");
                emptyLbl.setFont(ThemeManager.FONT_SUBTITLE);
                emptyLbl.setForeground(ThemeManager.TEXT_MUTED);
                cardsGrid.add(emptyLbl);
            } else {
                for (MenuItem item : items) {
                    int inCartQty = item.getId() != null ? cartService.getItemQuantity(item.getId()) : 0;
                    FoodItemCard card = new FoodItemCard(
                            item,
                            favorites.contains(item.getId()),
                            inCartQty,
                            this::handleSetQuantity,
                            this::handleToggleFavorite
                    );
                    if (item.getId() != null) {
                        cardByItemId.put(item.getId(), card);
                    }
                    cardsGrid.add(card);
                }
            }
            updateLiveCartSummary();
            cardsGrid.revalidate();
            cardsGrid.repaint();
        } catch (DatabaseOperationException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Menu Load Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleSetQuantity(MenuItem item, int targetQty) {
        try {
            cartService.setItemQuantity(item, targetQty);
            if (item.getId() != null) {
                FoodItemCard card = cardByItemId.get(item.getId());
                if (card != null) {
                    card.syncQuantity(cartService.getItemQuantity(item.getId()));
                }
            }
            updateLiveCartSummary();
            onCartUpdated.run();
        } catch (InsufficientStockException | IllegalArgumentException ex) {
            if (item.getId() != null) {
                FoodItemCard card = cardByItemId.get(item.getId());
                if (card != null) {
                    card.syncQuantity(cartService.getItemQuantity(item.getId()));
                }
            }
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                    "Cart Notice", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void updateLiveCartSummary() {
        int count = cartService.getCart().getTotalItemCount();
        double subtotal = cartService.getCart().calculateSubtotal();
        double estTotal = billingService.calculateTotal(subtotal);
        liveCartSummaryLbl.setText(String.format(
                "Cart: %d item(s)   |   Subtotal: %c%.2f   |   Est. Total (incl. 5%% GST): %c%.2f",
                count, AppConstants.CURRENCY_SYMBOL, subtotal, AppConstants.CURRENCY_SYMBOL, estTotal));
    }

    public FoodItemCard getCardForItem(long itemId) {
        return cardByItemId.get(itemId);
    }

    public String getLiveSummaryText() {
        return liveCartSummaryLbl.getText();
    }

    private void handleToggleFavorite(MenuItem item) {
        if (item.getId() != null) {
            cartService.getCart().toggleFavorite(item.getId());
            refreshMenu();
        }
    }
}
