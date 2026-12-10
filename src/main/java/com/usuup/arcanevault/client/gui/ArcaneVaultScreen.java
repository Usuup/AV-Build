package com.usuup.arcanevault.client.gui;

import com.usuup.arcanevault.gui.ArcaneVaultDemoData;
import com.usuup.arcanevault.gui.ArcaneVaultDemoData.Category;
import com.usuup.arcanevault.gui.ArcaneVaultDemoData.Entry;
import com.usuup.arcanevault.gui.ArcaneVaultDemoData.MainTab;
import com.usuup.arcanevault.gui.ArcaneVaultDemoData.UnlockProgress;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Responsive floating progression catalogue. All displayed content comes from immutable demo data.
 */
public final class ArcaneVaultScreen extends Screen {
    private static final int PANEL = 0xFF2B2925;
    private static final int PANEL_ALT = 0xFF38342E;
    private static final int PANEL_DARK = 0xFF1A1815;
    private static final int PANEL_HIGHLIGHT = 0xFF665B4B;
    private static final int TEXT = 0xFFF1E8D8;
    private static final int MUTED = 0xFFB9AD9A;
    private static final int BAR_BG = 0xFF4A4339;
    private static final int EDGE = 0xFF100E0B;
    private static final int LOCKED = 0xFFE47777;
    private static final int UNLOCKED = 0xFF9FC18E;

    private final Screen parent;
    private MainTab activeTab = MainTab.SKILL;
    private Category activeCategory = Category.OFFENSIVE;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private boolean compactLayout;
    private boolean wideLayout;
    private int previewX;
    private int previewY;
    private int previewWidth;
    private int previewHeight;
    private int contentX;
    private int contentWidth;
    private int tabsY;
    private int categoriesY;
    private int categoryButtonHeight;
    private int[] categoryX = new int[Category.values().length];
    private int[] categoryY = new int[Category.values().length];
    private int[] categoryWidth = new int[Category.values().length];
    private int cardsY;
    private int cardWidth;
    private int cardHeight;
    private int closeY;
    private int selectedEntryIndex;
    private long animationStartedAt;
    private long pulseStartedAt;
    private int pulseX;
    private int pulseY;
    private int pulseWidth;
    private int pulseHeight;
    private long lockedFeedbackStartedAt;
    private int lockedFeedbackIndex = -1;

    public ArcaneVaultScreen(Screen parent) {
        super(Component.literal("Talent"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        animationStartedAt = System.currentTimeMillis();
        pulseStartedAt = 0L;
        lockedFeedbackStartedAt = 0L;
        lockedFeedbackIndex = -1;
        clearWidgets();

        // Keep the catalogue deliberately compact; dimensions follow the usable viewport.
        panelWidth = Math.max(1, Math.min(560, width - 24));
        panelHeight = Math.max(1, Math.min(380, height - 24));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        wideLayout = panelWidth >= 540 && panelHeight >= 336;
        compactLayout = !wideLayout;

        contentX = compactLayout ? panelX + 14 : panelX + 104;
        contentWidth = Math.max(1, compactLayout ? panelWidth - 28 : 236);
        tabsY = panelY + 51;
        closeY = panelY + panelHeight - 27;
        selectedEntryIndex = Math.max(0, Math.min(2, selectedEntryIndex));

        if (wideLayout) {
            // Wide layout becomes a three-part RPG catalogue: disciplines, talent cards, and a live detail preview.
            categoriesY = panelY + 100;
            categoryButtonHeight = 25;
            int spacing = 28;
            for (int i = 0; i < Category.values().length; i++) {
                categoryX[i] = panelX + 12;
                categoryY[i] = categoriesY + i * spacing;
                categoryWidth[i] = 88;
            }
            cardsY = panelY + 151;
            cardWidth = Math.max(1, (contentWidth - 8) / 2);
            cardHeight = Math.max(1, Math.min(86, (panelHeight - 207) / 2));
            previewX = contentX + contentWidth + 10;
            previewY = panelY + 87;
            previewWidth = Math.max(1, panelX + panelWidth - 16 - previewX);
            previewHeight = Math.max(1, panelHeight - 126);
        } else {
            // In compact mode categories move below the three Talent cards.
            boolean singleRowCategories = panelHeight < 270;
            categoriesY = closeY - (singleRowCategories ? 22 : 43);
            categoryButtonHeight = 18;
            int gap = 4;
            int columns = singleRowCategories ? Category.values().length : 4;
            int slotWidth = Math.max(1, (contentWidth - gap * (columns - 1)) / columns);
            for (int i = 0; i < Category.values().length; i++) {
                int column = singleRowCategories ? i : i % 4;
                int row = singleRowCategories ? 0 : i / 4;
                categoryX[i] = contentX + column * (slotWidth + gap);
                categoryY[i] = categoriesY + row * 22;
                categoryWidth[i] = slotWidth;
            }
            cardsY = panelY + 116;
            cardWidth = Math.max(1, (contentWidth - 16) / 3);
            cardHeight = Math.max(1, Math.min(148, categoriesY - cardsY - 8));
            previewX = 0;
            previewY = 0;
            previewWidth = 0;
            previewHeight = 0;
        }

        int tabGap = 6;
        int tabWidth = Math.max(1, (contentWidth - tabGap * 2) / 3);
        for (int i = 0; i < MainTab.values().length; i++) {
            MainTab tab = MainTab.values()[i];
            int x = contentX + i * (tabWidth + tabGap);
            addRenderableWidget(new ArcaneVaultHitbox(x, tabsY, tabWidth, 26,
                    Component.literal(tab.label()), () -> {
                if (!inputReady()) {
                    return;
                }
                ArcaneVaultUiFeedback.playClick();
                activeTab = tab;
                selectedEntryIndex = 0;
                pulse(x, tabsY, tabWidth, 26);
            }));
        }

        for (int i = 0; i < Category.values().length; i++) {
            final int categoryIndex = i;
            Category category = Category.values()[i];
            addRenderableWidget(new ArcaneVaultHitbox(categoryX[i], categoryY[i],
                    categoryWidth[i], categoryButtonHeight, Component.literal(category.label()), () -> {
                if (!inputReady()) {
                    return;
                }
                ArcaneVaultUiFeedback.playClick();
                activeCategory = category;
                selectedEntryIndex = 0;
                pulse(categoryX[categoryIndex], categoryY[categoryIndex],
                        categoryWidth[categoryIndex], categoryButtonHeight);
            }));
        }

        for (int i = 0; i < 3; i++) {
            final int entryIndex = i;
            int x = wideLayout ? contentX + (i == 2 ? (contentWidth - cardWidth) / 2 : i * (cardWidth + 8)) : contentX + i * (cardWidth + 8);
            int y = wideLayout ? cardsY + (i / 2) * (cardHeight + 8) : cardsY;
            addRenderableWidget(new ArcaneVaultHitbox(x, y, cardWidth, cardHeight,
                    Component.literal("Talent card " + (i + 1)), () -> {
                if (wideLayout) {
                    selectEntry(entryIndex);
                } else {
                    openEntry(entryIndex);
                }
            }));
        }

        if (wideLayout) {
            addRenderableWidget(new ArcaneVaultHitbox(previewX + 12, previewY + previewHeight - 25,
                    Math.max(1, previewWidth - 24), 18, Component.literal("View details"),
                    this::openSelectedEntry));
        }

        addRenderableWidget(new ArcaneVaultHitbox(panelX + panelWidth - 78, closeY, 66, 18,
                Component.literal("Close"), () -> {
            if (inputReady()) {
                ArcaneVaultUiFeedback.playClick();
                onClose();
            }
        }));
    }

    private boolean inputReady() {
        return System.currentTimeMillis() - animationStartedAt >= 180L;
    }

    private void openEntry(int index) {
        if (!inputReady()) {
            return;
        }
        List<Entry> entries = ArcaneVaultDemoData.entriesFor(activeTab, activeCategory);
        if (index < 0 || index >= entries.size()) {
            return;
        }

        Entry entry = entries.get(index);
        if (!entry.unlocked()) {
            rejectLocked(index);
            return;
        }
        ArcaneVaultUiFeedback.playOpen();
        minecraft.gui.setScreen(new ArcaneVaultDetailScreen(this, entry));
    }

    private void selectEntry(int index) {
        if (!inputReady()) {
            return;
        }
        List<Entry> entries = ArcaneVaultDemoData.entriesFor(activeTab, activeCategory);
        if (index < 0 || index >= entries.size()) {
            return;
        }
        Entry entry = entries.get(index);
        if (!entry.unlocked()) {
            rejectLocked(index);
            return;
        }
        ArcaneVaultUiFeedback.playClick();
        selectedEntryIndex = index;
        pulse(previewX + 2, previewY + 2, previewWidth - 4, previewHeight - 4);
    }

    private void openSelectedEntry() {
        if (!inputReady()) {
            return;
        }
        List<Entry> entries = ArcaneVaultDemoData.entriesFor(activeTab, activeCategory);
        if (selectedEntryIndex < 0 || selectedEntryIndex >= entries.size()) {
            return;
        }
        Entry entry = entries.get(selectedEntryIndex);
        if (entry.unlocked()) {
            ArcaneVaultUiFeedback.playOpen();
            minecraft.gui.setScreen(new ArcaneVaultDetailScreen(this, entry));
        }
    }

    private void rejectLocked(int index) {
        lockedFeedbackIndex = index;
        lockedFeedbackStartedAt = System.currentTimeMillis();
        ArcaneVaultUiFeedback.playLocked();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x99000000);
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.0F, animationOffset());

        // Layered warm stone/bronze frame, inspired by vanilla container bevels.
        graphics.fill(panelX + 4, panelY + 5, panelX + panelWidth + 4, panelY + panelHeight + 5, 0xAA000000);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, EDGE);
        graphics.fill(panelX + 1, panelY + 1, panelX + panelWidth - 1, panelY + panelHeight - 1, PANEL);
        graphics.fill(panelX + 3, panelY + 3, panelX + panelWidth - 3, panelY + 5,
                withAlpha(activeTab.accentColor(), 0x88));
        graphics.fill(panelX + 3, panelY + 6, panelX + panelWidth - 3, panelY + panelHeight - 4, PANEL_ALT);
        graphics.outline(panelX + 2, panelY + 2, panelWidth - 4, panelHeight - 4, PANEL_HIGHLIGHT);
        graphics.fill(panelX + 9, panelY + 9, panelX + panelWidth - 9, panelY + 35, PANEL_DARK);
        graphics.fill(panelX + 10, panelY + 10, panelX + panelWidth - 10, panelY + 11, 0xFF756957);
        graphics.fill(panelX + 10, panelY + 40,
                panelX + panelWidth - 10, panelY + 41, 0xFF625747);
        graphics.fill(panelX + 10, panelY + panelHeight - 7,
                panelX + panelWidth - 10, panelY + panelHeight - 6, EDGE);

        // Fine inset lines and corner marks make the panel read like an arcane instrument, not a flat menu.
        graphics.fill(panelX + 7, panelY + 7, panelX + 9, panelY + 18, activeTab.accentColor());
        graphics.fill(panelX + panelWidth - 9, panelY + 7, panelX + panelWidth - 7, panelY + 18,
                activeTab.accentColor());
        graphics.fill(panelX + 7, panelY + panelHeight - 18, panelX + 9, panelY + panelHeight - 7,
                activeTab.accentColor());
        graphics.fill(panelX + panelWidth - 9, panelY + panelHeight - 18,
                panelX + panelWidth - 7, panelY + panelHeight - 7, activeTab.accentColor());

        if (wideLayout) {
            graphics.fill(panelX + 102, panelY + 82, panelX + 103, panelY + panelHeight - 34, 0xFF625747);
            graphics.fill(previewX + 3, previewY + 4, previewX + previewWidth + 3,
                    previewY + previewHeight + 4, 0xAA000000);
            graphics.fill(previewX, previewY, previewX + previewWidth, previewY + previewHeight, PANEL_DARK);
            graphics.fill(previewX + 1, previewY + 1, previewX + previewWidth - 1,
                    previewY + 3, activeTab.accentColor());
            graphics.outline(previewX + 1, previewY + 1, previewWidth - 2,
                    previewHeight - 2, PANEL_HIGHLIGHT);
        }

        int tabGap = 6;
        int tabWidth = Math.max(1, (contentWidth - tabGap * 2) / 3);
        for (int i = 0; i < MainTab.values().length; i++) {
            MainTab tab = MainTab.values()[i];
            int x = contentX + i * (tabWidth + tabGap);
            boolean selected = activeTab == tab;
            boolean hovered = inside(mouseX, mouseY, x, tabsY + animationOffsetInt(), tabWidth, 26);
            int fill = selected ? withAlpha(tab.accentColor(), hovered ? 0x70 : 0x55)
                    : (hovered ? 0xFF49433B : PANEL_DARK);
            graphics.fill(x + 2, tabsY + 3, x + tabWidth + 2, tabsY + 27, 0x99000000);
            graphics.fill(x, tabsY, x + tabWidth, tabsY + (selected ? 25 : 23), fill);
            graphics.outline(x, tabsY, tabWidth, selected ? 25 : 23,
                    selected ? tab.accentColor() : 0xFF62594D);
            graphics.fill(x + 3, tabsY + 2, x + tabWidth - 3, tabsY + 3,
                    selected ? 0xFFE4D0AE : 0xFF746A5C);
            if (selected) {
                graphics.fill(x + 5, tabsY + 22, x + tabWidth - 5, tabsY + 25, tab.accentColor());
            }
        }

        for (int i = 0; i < Category.values().length; i++) {
            Category category = Category.values()[i];
            int x = categoryX[i];
            int y = categoryY[i];
            int w = categoryWidth[i];
            boolean selected = category == activeCategory;
            boolean hovered = inside(mouseX, mouseY, x, y + animationOffsetInt(), w, categoryButtonHeight);
            graphics.fill(x + 2, y + 2, x + w + 2, y + categoryButtonHeight + 2, 0x99000000);
            graphics.fill(x, y, x + w, y + categoryButtonHeight,
                    selected ? withAlpha(category.accentColor(), 0x72)
                            : (hovered ? 0xFF51483D : PANEL_DARK));
            graphics.outline(x, y, w, categoryButtonHeight,
                    selected ? category.accentColor() : 0xFF5D554A);
            graphics.fill(x + 2, y + 1, x + w - 2, y + 2,
                    selected ? 0xFFE7D6B9 : 0xFF756B5D);
            if (selected) {
                graphics.fill(x + 2, y + 3, x + 4, y + categoryButtonHeight - 3, category.accentColor());
            }
        }

        List<Entry> entries = ArcaneVaultDemoData.entriesFor(activeTab, activeCategory);
        for (int i = 0; i < 3; i++) {
            int x = wideLayout ? contentX + (i == 2 ? (contentWidth - cardWidth) / 2 : i * (cardWidth + 8)) : contentX + i * (cardWidth + 8);
            int y = wideLayout ? cardsY + (i / 2) * (cardHeight + 8) : cardsY;
            int shake = cardShakeOffset(i);
            graphics.pose().pushMatrix();
            graphics.pose().translate(shake, 0.0F);
            Entry entry = i < entries.size() ? entries.get(i) : null;
            boolean isLocked = entry != null && !entry.unlocked();
            boolean selected = wideLayout && i == selectedEntryIndex;
            boolean hovered = inside(mouseX, mouseY, x, y + animationOffsetInt(), cardWidth, cardHeight);
            int cardFill = isLocked ? 0xFF282321 : (selected ? 0xFF4A4032 : (hovered ? 0xFF494239 : PANEL_ALT));
            graphics.fill(x + 3, y + 4, x + cardWidth + 3, y + cardHeight + 4, EDGE);
            graphics.fill(x, y, x + cardWidth, y + cardHeight, cardFill);
            graphics.outline(x, y, cardWidth, cardHeight,
                    isLocked && shake != 0 ? LOCKED : (selected ? activeTab.accentColor()
                            : (hovered ? activeTab.accentColor() : 0xFF70675A)));
            graphics.fill(x + 1, y + 1, x + cardWidth - 1, y + 3,
                    isLocked ? 0xFF5C4240 : (selected ? 0xFFE4D0AE : 0xFF8A7B65));
            graphics.fill(x, y, x + 3, y + cardHeight,
                    isLocked ? 0xFF8D4D4D : activeTab.accentColor());
            graphics.fill(x + 7, y + 7, x + 27, y + 27,
                    isLocked ? 0xFF382A28 : withAlpha(activeCategory.accentColor(), 0x62));
            graphics.outline(x + 7, y + 7, 20, 20, isLocked ? 0xFF98615B : 0xFF8A806F);
            graphics.pose().popMatrix();
        }

        if (wideLayout) {
            drawPreviewPanelBackground(graphics);
            drawButtonSurface(graphics, mouseX, mouseY, previewX + 12,
                    previewY + previewHeight - 25, Math.max(1, previewWidth - 24), 18, true);
        }
        drawButtonSurface(graphics, mouseX, mouseY, panelX + panelWidth - 78, closeY, 66, 18, false);
        drawInteractionPulse(graphics);
        graphics.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.0F, animationOffset());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        drawArcaneSeal(graphics, panelX + 13, panelY + 11, activeTab.accentColor());
        graphics.text(font, "ARCANEVAULT", panelX + 36, panelY + 15, TEXT);
        graphics.text(font, "TALENT ARCHIVE  /  CHARACTER PROGRESSION",
                panelX + 36, panelY + 27, MUTED);

        int tabGap = 6;
        int tabWidth = Math.max(1, (contentWidth - tabGap * 2) / 3);
        for (int i = 0; i < MainTab.values().length; i++) {
            MainTab tab = MainTab.values()[i];
            int x = contentX + i * (tabWidth + tabGap);
            drawMainTabIcon(graphics, tab, x + 7, tabsY + 5);
            graphics.text(font, tab.label(), x + 28, tabsY + 9,
                    activeTab == tab ? TEXT : MUTED);
        }

        for (int i = 0; i < Category.values().length; i++) {
            Category category = Category.values()[i];
            int x = categoryX[i];
            int y = categoryY[i];
            int iconY = y + Math.max(1, (categoryButtonHeight - 16) / 2);
            if (wideLayout) {
                drawCategoryIcon(graphics, category, x + 4, iconY);
                graphics.text(font, category.label(), x + 25, y + 8,
                        category == activeCategory ? TEXT : MUTED);
            } else {
                int iconX = x + (categoryWidth[i] - 16) / 2;
                drawCategoryIcon(graphics, category, iconX, iconY);
            }
            if (inputReady() && inside(mouseX, mouseY, x, y + animationOffsetInt(),
                    categoryWidth[i], categoryButtonHeight)) {
                graphics.setTooltipForNextFrame(Component.literal(category.label()), mouseX, mouseY);
            }
        }

        UnlockProgress unlock = ArcaneVaultDemoData.unlockProgress(activeTab, activeCategory);
        String unlockValue = unlock.unlocked() + " / " + unlock.total();
        int right = wideLayout ? contentX + contentWidth : panelX + panelWidth - 14;
        int summaryY = panelY + (compactLayout ? 80 : 101);
        graphics.text(font, activeCategory.label().toUpperCase(), contentX, summaryY,
                activeCategory.accentColor());
        String unlockedLabel = "UNLOCKED " + unlockValue;
        graphics.text(font, unlockedLabel, right - font.width(unlockedLabel), summaryY, MUTED);

        if (compactLayout) {
            drawPreview(graphics, activeCategory.description(), contentX, summaryY + 13,
                    contentWidth, MUTED, 1);
            int barY = summaryY + 25;
            graphics.fill(contentX, barY, right, barY + 3, BAR_BG);
            graphics.fill(contentX, barY,
                    contentX + Math.max(0, right - contentX) * unlock.percent() / 100,
                    barY + 3, activeTab.accentColor());
        } else {
            drawPreview(graphics, activeCategory.description(), contentX, summaryY + 14,
                    contentWidth - 8, MUTED, 2);
            int barY = summaryY + 35;
            graphics.fill(contentX, barY, right, barY + 3, BAR_BG);
            graphics.fill(contentX, barY,
                    contentX + Math.max(0, right - contentX) * unlock.percent() / 100,
                    barY + 3, activeTab.accentColor());
        }

        List<Entry> entries = ArcaneVaultDemoData.entriesFor(activeTab, activeCategory);
        for (int i = 0; i < Math.min(3, entries.size()); i++) {
            Entry entry = entries.get(i);
            int x = wideLayout ? contentX + (i == 2 ? (contentWidth - cardWidth) / 2 : i * (cardWidth + 8)) : contentX + i * (cardWidth + 8);
            int y = wideLayout ? cardsY + (i / 2) * (cardHeight + 8) : cardsY;
            int shake = cardShakeOffset(i);
            graphics.pose().pushMatrix();
            graphics.pose().translate(shake, 0.0F);

            int textColor = entry.unlocked() ? TEXT : MUTED;
            if (cardHeight < 58) {
                drawEntryIcon(graphics, entry, x + 8, y + 5);
                String compactState = entry.unlocked() ? "READY" : "LOCKED";
                graphics.text(font, compactState, x + 26, y + 11,
                        entry.unlocked() ? UNLOCKED : LOCKED);
                graphics.text(font, ellipsizePreviewLine(entry.title(), Math.max(18, cardWidth - 16)),
                        x + 8, y + 29, textColor);
            } else if (cardHeight < 74) {
                // Medium-height fallback keeps level and progress visible without crowding the title.
                drawEntryIcon(graphics, entry, x + 8, y + 5);
                graphics.text(font, entry.code(), x + 32, y + 9, activeTab.accentColor());
                String cardState = entry.unlocked() ? "UNLOCKED" : "LOCKED";
                graphics.text(font, cardState, x + 8, y + 27,
                        entry.unlocked() ? UNLOCKED : LOCKED);
                drawPreview(graphics, entry.title(), x + 8, y + 38,
                        Math.max(20, cardWidth - 16), textColor, 1);
                if (cardHeight >= 64) {
                    graphics.text(font, "LV " + entry.level() + "/" + entry.maxLevel(),
                            x + 8, y + cardHeight - 17, textColor);
                    int barY = y + cardHeight - 7;
                    int barWidth = Math.max(4, cardWidth - 16);
                    graphics.fill(x + 8, barY, x + 8 + barWidth, barY + 4, BAR_BG);
                    graphics.fill(x + 8, barY,
                            x + 8 + barWidth * entry.progressPercent() / 100, barY + 4,
                            entry.unlocked() ? activeTab.accentColor() : LOCKED);
                }
            } else {
                drawEntryIcon(graphics, entry, x + 9, y + 9);
                graphics.text(font, entry.code(), x + 32, y + 13, activeTab.accentColor());
                String cardState = entry.unlocked() ? "UNLOCKED" : "LOCKED";
                graphics.text(font, cardState, x + 8, y + 32,
                        entry.unlocked() ? UNLOCKED : LOCKED);
                int titleLines = cardHeight >= 112 ? 2 : 1;
                drawPreview(graphics, entry.title(), x + 8, y + 44,
                        Math.max(20, cardWidth - 16), textColor, titleLines);

                if (!wideLayout && cardHeight >= 120) {
                    drawPreview(graphics, entry.description(), x + 8, y + 67,
                            Math.max(20, cardWidth - 16), MUTED, 2);
                }

                if (cardHeight >= 74) {
                    int levelY = y + cardHeight - 18;
                    String levelText = "LV " + entry.level() + "/" + entry.maxLevel();
                    graphics.text(font, levelText, x + 8, levelY, textColor);
                    int barY = y + cardHeight - 8;
                    int barWidth = Math.max(4, cardWidth - 16);
                    graphics.fill(x + 8, barY, x + 8 + barWidth, barY + 4, BAR_BG);
                    graphics.fill(x + 8, barY,
                            x + 8 + barWidth * entry.progressPercent() / 100, barY + 4,
                            entry.unlocked() ? activeTab.accentColor() : LOCKED);
                }
            }

            graphics.pose().popMatrix();
        }

        if (wideLayout) {
            drawSelectedPreview(graphics, entries);
            graphics.text(font, "DISCIPLINES", panelX + 13, panelY + 88, MUTED);
            graphics.text(font, "TALENT CATALOGUE", contentX, panelY + 88, MUTED);
            String detailsLabel = "VIEW DETAILS";
            int detailsX = previewX + 12;
            int detailsY = previewY + previewHeight - 25;
            int detailsWidth = Math.max(1, previewWidth - 24);
            graphics.text(font, detailsLabel,
                    detailsX + (detailsWidth - font.width(detailsLabel)) / 2, detailsY + 5, TEXT);
        }
        String closeLabel = "CLOSE";
        int closeX = panelX + panelWidth - 78;
        graphics.text(font, closeLabel, closeX + (66 - font.width(closeLabel)) / 2,
                closeY + 5, MUTED);

        graphics.pose().popMatrix();
    }

    private void drawButtonSurface(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            int x,
            int y,
            int width,
            int height,
            boolean primary
    ) {
        boolean hovered = inside(mouseX, mouseY, x, y + animationOffsetInt(), width, height);
        int fill = primary
                ? (hovered ? 0xFF6A512F : 0xFF4B3B28)
                : (hovered ? 0xFF51483D : PANEL_DARK);
        graphics.fill(x + 2, y + 3, x + width + 2, y + height + 3, EDGE);
        graphics.fill(x, y, x + width, y + height, fill);
        graphics.outline(x, y, width, height,
                hovered ? activeTab.accentColor() : 0xFF756B5D);
        graphics.fill(x + 2, y + 1, x + width - 2, y + 2,
                hovered ? 0xFFFFDFA8 : 0xFF9B8A70);
    }

    private void drawPreviewPanelBackground(GuiGraphicsExtractor graphics) {
        graphics.fill(previewX + 8, previewY + 8, previewX + previewWidth - 8,
                previewY + 25, 0xFF24211C);
        graphics.fill(previewX + 10, previewY + 26, previewX + previewWidth - 10,
                previewY + 27, 0xFF625747);
    }

    private void drawSelectedPreview(GuiGraphicsExtractor graphics, List<Entry> entries) {
        if (!wideLayout || entries.isEmpty()) {
            return;
        }
        Entry entry = entries.get(Math.max(0, Math.min(selectedEntryIndex, entries.size() - 1)));
        int x = previewX + 12;
        int y = previewY + 11;
        int maxWidth = Math.max(24, previewWidth - 24);

        graphics.text(font, "SELECTED TALENT", x, y, MUTED);
        graphics.fill(x, y + 12, x + 34, y + 46, 0xFF090806);
        graphics.fill(x + 2, y + 14, x + 32, y + 44, activeTab.accentColor());
        graphics.fill(x + 3, y + 15, x + 31, y + 43, PANEL_DARK);
        drawEntryIcon(graphics, entry, x + 9, y + 21);
        graphics.text(font, ellipsizePreviewLine(entry.title(), Math.max(24, maxWidth - 44)),
                x + 42, y + 17, TEXT);
        String state = entry.unlocked() ? "UNLOCKED" : "LOCKED";
        graphics.text(font, state, x + 42, y + 31, entry.unlocked() ? UNLOCKED : LOCKED);
        graphics.text(font, "LV " + entry.level() + "/" + entry.maxLevel(),
                x + 42, y + 42, activeTab.accentColor());

        int dividerY = y + 54;
        graphics.fill(x, dividerY, x + maxWidth, dividerY + 1, 0xFF625747);
        graphics.text(font, "OVERVIEW", x, y + 63, activeCategory.accentColor());
        drawPreview(graphics, entry.description(), x, y + 77, maxWidth, MUTED, 3);

        graphics.text(font, "LEVEL PROGRESS", x, y + 112, activeTab.accentColor());
        int barY = y + 126;
        int segmentGap = 2;
        int segmentWidth = Math.max(1, (maxWidth - 9 * segmentGap) / 10);
        for (int i = 0; i < 10; i++) {
            int sx = x + i * (segmentWidth + segmentGap);
            int filledTo = (i + 1) * 10;
            graphics.fill(sx, barY, sx + segmentWidth, barY + 6,
                    entry.progressPercent() >= filledTo ? activeTab.accentColor() : BAR_BG);
        }
        String progressLabel = entry.level() >= entry.maxLevel()
                ? "MAX LEVEL"
                : entry.progressPercent() + "% toward next level";
        graphics.text(font, progressLabel, x, y + 138, MUTED);

        graphics.text(font, "UNLOCK CONDITION", x, y + 150, activeCategory.accentColor());
        int requirementLines = previewHeight < 230 ? 2 : 3;
        drawPreview(graphics, entry.unlockRequirement(), x, y + 164, maxWidth, MUTED, requirementLines);
    }

    private static void drawEntryIcon(GuiGraphicsExtractor graphics, Entry entry, int x, int y) {
        ItemStack icon = switch (entry.code()) {
            case "A1" -> new ItemStack(Items.ENCHANTED_BOOK);
            case "B1" -> new ItemStack(Items.EXPERIENCE_BOTTLE);
            default -> new ItemStack(Items.NETHER_STAR);
        };
        graphics.item(icon, x, y);
    }

    static void drawArcaneSeal(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x + 7, y, x + 11, y + 3, color);
        graphics.fill(x + 3, y + 3, x + 15, y + 7, color);
        graphics.fill(x, y + 7, x + 18, y + 11, color);
        graphics.fill(x + 3, y + 11, x + 15, y + 15, color);
        graphics.fill(x + 7, y + 15, x + 11, y + 18, color);
        graphics.fill(x + 7, y + 4, x + 11, y + 14, 0xFF211C17);
        graphics.fill(x + 4, y + 7, x + 14, y + 11, 0xFF211C17);
        graphics.fill(x + 8, y + 7, x + 10, y + 11, 0xFFE8D5B8);
    }

    private void pulse(int x, int y, int width, int height) {
        pulseX = x;
        pulseY = y;
        pulseWidth = width;
        pulseHeight = height;
        pulseStartedAt = System.currentTimeMillis();
    }

    private void drawInteractionPulse(GuiGraphicsExtractor graphics) {
        if (pulseStartedAt == 0L) {
            return;
        }
        float progress = Math.min(1.0F, (System.currentTimeMillis() - pulseStartedAt) / 150.0F);
        if (progress >= 1.0F) {
            pulseStartedAt = 0L;
            return;
        }
        int alpha = Math.round(0x48 * (1.0F - progress));
        graphics.fill(pulseX, pulseY, pulseX + pulseWidth, pulseY + pulseHeight,
                (alpha << 24) | (activeTab.accentColor() & 0x00FFFFFF));
    }

    private int cardShakeOffset(int index) {
        if (index != lockedFeedbackIndex || lockedFeedbackStartedAt == 0L) {
            return 0;
        }
        long elapsed = System.currentTimeMillis() - lockedFeedbackStartedAt;
        if (elapsed >= 210L) {
            lockedFeedbackIndex = -1;
            lockedFeedbackStartedAt = 0L;
            return 0;
        }
        int[] offsets = {0, -3, 3, -4, 4, -2, 2, -1, 1};
        return offsets[Math.min(offsets.length - 1, (int) (elapsed / 24L))];
    }

    private float animationOffset() {
        float t = Math.min(1.0F, (System.currentTimeMillis() - animationStartedAt) / 180.0F);
        float inverse = 1.0F - t;
        return 38.0F * inverse * inverse * inverse;
    }

    private int animationOffsetInt() {
        return Math.round(animationOffset());
    }

    private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    private static void drawMainTabIcon(GuiGraphicsExtractor graphics, MainTab tab, int x, int y) {
        switch (tab) {
            case SKILL -> graphics.item(new ItemStack(Items.IRON_AXE), x, y);
            case PASSIVE -> drawLuckEffectIcon(graphics, x, y);
            case ABILITY -> graphics.item(new ItemStack(Items.ENDER_PEARL), x, y);
        }
    }

    private static void drawLuckEffectIcon(GuiGraphicsExtractor graphics, int x, int y) {
        int green = 0xFF8EDB75;
        graphics.fill(x + 6, y + 1, x + 10, y + 5, green);
        graphics.fill(x + 2, y + 5, x + 7, y + 10, green);
        graphics.fill(x + 9, y + 5, x + 14, y + 10, green);
        graphics.fill(x + 5, y + 9, x + 11, y + 15, green);
        graphics.fill(x + 7, y + 3, x + 9, y + 13, 0xFF426B3D);
    }

    static void drawCategoryIcon(GuiGraphicsExtractor graphics, Category category, int x, int y) {
        switch (category) {
            case OFFENSIVE -> graphics.item(new ItemStack(Items.REDSTONE_BLOCK), x, y);
            case DEFENSIVE -> graphics.item(new ItemStack(Items.SHIELD), x, y);
            case MOBILITY -> drawSpeedEffectIcon(graphics, x, y);
            case SUPPORT -> drawMinecraftHeart(graphics, x, y);
            case UTILITY -> graphics.item(new ItemStack(Items.SCAFFOLDING), x, y);
            case EXPLORATION -> graphics.item(new ItemStack(Items.FILLED_MAP), x, y);
            case RESOURCE -> graphics.item(new ItemStack(Items.HAY_BLOCK), x, y);
        }
    }

    private static void drawSpeedEffectIcon(GuiGraphicsExtractor graphics, int x, int y) {
        int white = 0xFFE5F2FF;
        graphics.fill(x + 9, y + 1, x + 13, y + 5, white);
        graphics.fill(x + 7, y + 5, x + 11, y + 9, white);
        graphics.fill(x + 4, y + 7, x + 8, y + 10, white);
        graphics.fill(x + 9, y + 8, x + 13, y + 11, white);
        graphics.fill(x + 6, y + 10, x + 9, y + 14, white);
        graphics.fill(x + 1, y + 12, x + 6, y + 14, white);
        graphics.fill(x + 10, y + 11, x + 14, y + 15, white);
        graphics.fill(x + 1, y + 4, x + 5, y + 5, 0xFF7FC7E8);
    }

    private static void drawMinecraftHeart(GuiGraphicsExtractor graphics, int x, int y) {
        int red = 0xFFE35B65;
        int dark = 0xFF9E2938;
        graphics.fill(x + 2, y + 1, x + 7, y + 5, red);
        graphics.fill(x + 9, y + 1, x + 14, y + 5, red);
        graphics.fill(x, y + 4, x + 16, y + 10, red);
        graphics.fill(x + 2, y + 9, x + 14, y + 13, red);
        graphics.fill(x + 5, y + 12, x + 11, y + 15, red);
        graphics.fill(x + 3, y + 2, x + 6, y + 4, 0xFFFFB5B8);
        graphics.fill(x + 10, y + 2, x + 13, y + 4, 0xFFFFB5B8);
        graphics.fill(x + 7, y + 12, x + 9, y + 15, dark);
    }

    private void drawPreview(
            GuiGraphicsExtractor graphics,
            String value,
            int x,
            int y,
            int maxWidth,
            int color,
            int maxLines
    ) {
        List<String> lines = wrapPreview(value, Math.max(18, maxWidth), maxLines);
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), x, y + i * 10, color);
        }
    }

    private List<String> wrapPreview(String value, int maxWidth, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (maxLines <= 0 || value == null || value.isBlank()) {
            return lines;
        }

        String current = "";
        for (String word : value.trim().split("\\s+")) {
            if (current.isEmpty()) {
                if (font.width(word) > maxWidth) {
                    lines.add(ellipsizePreviewLine(word, maxWidth));
                    return lines;
                }
                current = word;
                continue;
            }

            String candidate = current + " " + word;
            if (font.width(candidate) <= maxWidth) {
                current = candidate;
                continue;
            }

            lines.add(current);
            if (lines.size() >= maxLines) {
                int last = lines.size() - 1;
                lines.set(last, ellipsizePreviewLine(lines.get(last), maxWidth));
                return lines;
            }
            current = word;
            if (font.width(current) > maxWidth) {
                lines.add(ellipsizePreviewLine(current, maxWidth));
                return lines;
            }
        }

        if (!current.isEmpty()) {
            lines.add(current);
        }
        return lines;
    }

    private String ellipsizePreviewLine(String value, int maxWidth) {
        String suffix = "...";
        int end = value.length();
        while (end > 0 && font.width(value.substring(0, end) + suffix) > maxWidth) {
            end = value.offsetByCodePoints(end, -1);
        }
        return value.substring(0, end).stripTrailing() + suffix;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
