package com.campusbite.ui.components;

import com.campusbite.config.AppConstants;
import com.campusbite.interfaces.Payable;
import com.campusbite.model.MenuItem;
import com.campusbite.ui.ThemeManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Attractive food item card for the Student Menu Browser with live {@code - / qty / +}
 * controls and immediate item subtotal feedback.
 */
public class FoodItemCard extends JPanel {

    private final MenuItem item;
    private int currentQty;
    private final JLabel qtyLabel;
    private final JLabel cardSubtotalLbl;
    private final JLabel availabilityBadge;
    private final JButton minusBtn;
    private final JButton plusBtn;

    public FoodItemCard(MenuItem item, boolean isFavorite,
                        BiConsumer<MenuItem, Integer> onAddToCart,
                        Consumer<MenuItem> onToggleFavorite) {
        this(item, isFavorite, 0, onAddToCart, onToggleFavorite);
    }

    public FoodItemCard(MenuItem item, boolean isFavorite, int initialCartQty,
                        BiConsumer<MenuItem, Integer> onQuantityChanged,
                        Consumer<MenuItem> onToggleFavorite) {
        this.item = item;
        this.currentQty = Math.max(0, initialCartQty);

        setLayout(new BorderLayout(0, 8));
        setBackground(ThemeManager.CARD_BG);
        setBorder(ThemeManager.createCardBorder());
        setPreferredSize(new Dimension(275, 240));

        // Top row: Category pill + Veg/Non-Veg badge + Favorite button
        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);

        JLabel catPill = new JLabel(item.getCategory().getDisplayName().toUpperCase());
        catPill.setOpaque(true);
        catPill.setBackground(ThemeManager.SOFT_ORANGE_BG);
        catPill.setForeground(ThemeManager.PRIMARY_ORANGE);
        catPill.setFont(ThemeManager.FONT_SMALL);
        catPill.setBorder(BorderFactory.createEmptyBorder(2, 8, 2, 8));

        JPanel rightTop = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rightTop.setOpaque(false);

        boolean orderable = item.isOrderable();
        availabilityBadge = new JLabel(orderable ? "Available" : "Sold Out");
        availabilityBadge.setOpaque(true);
        availabilityBadge.setBackground(orderable ? new Color(0xDC, 0xFC, 0xE7) : new Color(0xFE, 0xE2, 0xE2));
        availabilityBadge.setForeground(orderable ? ThemeManager.VEG_GREEN : ThemeManager.NON_VEG_RED);
        availabilityBadge.setFont(ThemeManager.FONT_SMALL);
        availabilityBadge.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JLabel vegBadge = new JLabel(item.isVeg() ? "VEG" : "NON-VEG");
        vegBadge.setOpaque(true);
        vegBadge.setBackground(item.isVeg() ? new Color(0xDC, 0xFC, 0xE7) : new Color(0xFE, 0xE2, 0xE2));
        vegBadge.setForeground(item.isVeg() ? ThemeManager.VEG_GREEN : ThemeManager.NON_VEG_RED);
        vegBadge.setFont(ThemeManager.FONT_SMALL);
        vegBadge.setBorder(BorderFactory.createEmptyBorder(2, 6, 2, 6));

        JButton favBtn = new JButton(isFavorite ? "★" : "☆");
        favBtn.setFont(ThemeManager.FONT_BODY_BOLD);
        favBtn.setForeground(isFavorite ? ThemeManager.PRIMARY_ORANGE : ThemeManager.TEXT_MUTED);
        favBtn.setBorderPainted(false);
        favBtn.setContentAreaFilled(false);
        favBtn.setFocusPainted(false);
        favBtn.setToolTipText("Toggle favorite");
        favBtn.addActionListener(e -> onToggleFavorite.accept(item));

        rightTop.add(availabilityBadge);
        rightTop.add(vegBadge);
        rightTop.add(favBtn);
        topRow.add(catPill, BorderLayout.WEST);
        topRow.add(rightTop, BorderLayout.EAST);

        // Center: Name, description, tags, stock & prep time
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        JLabel nameLbl = new JLabel(item.getName());
        nameLbl.setFont(ThemeManager.FONT_SUBTITLE);
        nameLbl.setForeground(ThemeManager.TEXT_DARK);

        String descText = item.getDescription() != null ? item.getDescription() : "";
        JLabel descLbl = new JLabel("<html><body style='width:215px'>" + descText + "</body></html>");
        descLbl.setFont(ThemeManager.FONT_SMALL);
        descLbl.setForeground(ThemeManager.TEXT_MUTED);

        JLabel metaLbl = new JLabel(orderable
                ? String.format("Prep: ~%d min  |  Stock: %d", item.getPrepMinutes(), item.getStockQty())
                : String.format("Prep: ~%d min  |  Sold Out (Stock: %d)", item.getPrepMinutes(), item.getStockQty()));
        metaLbl.setFont(ThemeManager.FONT_SMALL);
        metaLbl.setForeground(!orderable || item.getStockQty() <= 5
                ? ThemeManager.NON_VEG_RED : ThemeManager.SIDEBAR_ACTIVE_GREEN);

        cardSubtotalLbl = new JLabel();
        cardSubtotalLbl.setFont(ThemeManager.FONT_SMALL);

        center.add(nameLbl);
        center.add(Box.createVerticalStrut(4));
        center.add(descLbl);
        center.add(Box.createVerticalGlue());
        center.add(Box.createVerticalStrut(6));
        center.add(metaLbl);
        center.add(Box.createVerticalStrut(2));
        center.add(cardSubtotalLbl);

        // Bottom: Price + Quantity (- / qty / +) stepper
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.CARD_BORDER),
                BorderFactory.createEmptyBorder(8, 0, 0, 0)
        ));

        JLabel priceLbl = new JLabel(String.format("%c%.2f", AppConstants.CURRENCY_SYMBOL, item.getPrice()));
        priceLbl.setFont(ThemeManager.FONT_SUBTITLE);
        priceLbl.setForeground(ThemeManager.SIDEBAR_DARK_GREEN);

        JPanel actionGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        actionGroup.setOpaque(false);

        minusBtn = ThemeManager.createSecondaryButton("-");
        minusBtn.setPreferredSize(new Dimension(36, 30));
        minusBtn.setToolTipText("Decrease quantity");

        qtyLabel = new JLabel("0", SwingConstants.CENTER);
        qtyLabel.setFont(ThemeManager.FONT_BODY_BOLD);
        qtyLabel.setForeground(ThemeManager.TEXT_DARK);
        qtyLabel.setPreferredSize(new Dimension(28, 30));

        plusBtn = ThemeManager.createPrimaryButton(orderable ? "+" : "Sold Out");
        plusBtn.setPreferredSize(new Dimension(orderable ? 40 : 78, 30));
        plusBtn.setToolTipText(orderable ? "Increase quantity" : "Currently Sold Out");

        minusBtn.addActionListener(e -> changeQuantity(-1, onQuantityChanged));
        plusBtn.addActionListener(e -> changeQuantity(1, onQuantityChanged));

        actionGroup.add(minusBtn);
        actionGroup.add(qtyLabel);
        actionGroup.add(plusBtn);

        bottom.add(priceLbl, BorderLayout.WEST);
        bottom.add(actionGroup, BorderLayout.EAST);

        add(topRow, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        syncQuantity(this.currentQty);
    }

    private void changeQuantity(int delta, BiConsumer<MenuItem, Integer> onQuantityChanged) {
        int targetQty = currentQty + delta;
        if (targetQty < 0) {
            return;
        }
        if (delta > 0 && (!item.isOrderable() || targetQty > item.getStockQty())) {
            return;
        }
        if (onQuantityChanged != null) {
            onQuantityChanged.accept(item, targetQty);
        } else {
            syncQuantity(targetQty);
        }
    }

    public void syncQuantity(int quantity) {
        this.currentQty = Math.max(0, quantity);
        qtyLabel.setText(String.valueOf(this.currentQty));
        double itemSubtotal = Payable.roundCurrency(item.getPrice() * this.currentQty);
        if (this.currentQty > 0) {
            cardSubtotalLbl.setText(String.format("In cart: %d  |  Subtotal: %c%.2f",
                    this.currentQty, AppConstants.CURRENCY_SYMBOL, itemSubtotal));
            cardSubtotalLbl.setForeground(ThemeManager.PRIMARY_ORANGE);
        } else {
            cardSubtotalLbl.setText("In cart: 0  |  Subtotal: ₹0.00");
            cardSubtotalLbl.setForeground(ThemeManager.TEXT_MUTED);
        }
        minusBtn.setEnabled(this.currentQty > 0);
        plusBtn.setEnabled(item.isOrderable() && this.currentQty < item.getStockQty());
    }

    public void clickPlus() {
        plusBtn.doClick();
    }

    public void clickMinus() {
        minusBtn.doClick();
    }

    public int getDisplayedQuantity() {
        return currentQty;
    }

    public String getDisplayedSubtotalText() {
        return cardSubtotalLbl.getText();
    }

    public String getAvailabilityBadgeText() {
        return availabilityBadge.getText();
    }

    public boolean isPlusEnabled() {
        return plusBtn.isEnabled();
    }
}
