package com.usuup.arcanevault.client.gui;

import com.usuup.arcanevault.gui.ArcaneVaultDemoData.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Compact, vertically scrollable detail view. The title/description header and Back control remain fixed.
 */
public final class ArcaneVaultDetailScreen extends Screen {
    private static final int PANEL = 0xFF2B2925;
    private static final int PANEL_ALT = 0xFF38342E;
    private static final int PANEL_DARK = 0xFF1A1815;
    private static final int TEXT = 0xFFF1E8D8;
    private static final int MUTED = 0xFFB9AD9A;
    private static final int BAR_BG = 0xFF4A4339;
    private static final int SCROLL_TRACK = 0xFF171512;
    private static final int LOCKED = 0xFFE47777;
    private static final int UNLOCKED = 0xFF9FC18E;

    private final ArcaneVaultScreen parent;
    private final Entry entry;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int viewportLeft;
    private int viewportTop;
    private int viewportRight;
    private int viewportBottom;
    private int scrollOffset;
    private int maxScroll;
    private int contentHeight;
    private long animationStartedAt;

    public ArcaneVaultDetailScreen(ArcaneVaultScreen parent, Entry entry) {
        super(Component.literal(entry.title()));
        this.parent = parent;
        this.entry = entry;
    }

    @Override
    protected void init() {
        super.init();
        animationStartedAt = System.currentTimeMillis();
        clearWidgets();

        panelWidth = Math.max(1, Math.min(560, width - 24));
        panelHeight = Math.max(1, Math.min(380, height - 24));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        viewportLeft = panelX + 24;
        viewportTop = panelY + 124;
        viewportRight = panelX + panelWidth - 30;
        viewportBottom = panelY + panelHeight - 48;

        addRenderableWidget(new ArcaneVaultHitbox(panelX + panelWidth - 70,
                panelY + panelHeight - 29, 58, 18, Component.literal("Back"), () -> {
            if (inputReady()) {
                ArcaneVaultUiFeedback.playClick();
                onClose();
            }
        }));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x99000000);
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.0F, animationOffset());

        // Match the warm stone/bronze layered treatment of the catalogue panel.
        graphics.fill(panelX + 4, panelY + 5, panelX + panelWidth + 4, panelY + panelHeight + 5, 0xAA000000);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF100E0B);
        graphics.fill(panelX + 1, panelY + 1, panelX + panelWidth - 1, panelY + panelHeight - 1, PANEL);
        graphics.fill(panelX + 3, panelY + 3, panelX + panelWidth - 3, panelY + 5,
                withAlpha(entry.tab().accentColor(), 0x88));
        graphics.fill(panelX + 3, panelY + 6, panelX + panelWidth - 3, panelY + panelHeight - 4, PANEL_ALT);
        graphics.outline(panelX + 2, panelY + 2, panelWidth - 4, panelHeight - 4, 0xFF665B4B);
        graphics.fill(panelX + 10, panelY + 10, panelX + panelWidth - 10, panelY + 46, PANEL_DARK);
        graphics.fill(panelX + 10, panelY + 47, panelX + panelWidth - 10, panelY + 48, 0xFF756957);
        graphics.fill(panelX + 10, panelY + panelHeight - 7,
                panelX + panelWidth - 10, panelY + panelHeight - 6, 0xFF100E0B);
        graphics.fill(panelX + 7, panelY + 7, panelX + 9, panelY + 18, entry.tab().accentColor());
        graphics.fill(panelX + panelWidth - 9, panelY + 7,
                panelX + panelWidth - 7, panelY + 18, entry.tab().accentColor());

        // Raised icon tile beside the talent title.
        graphics.fill(panelX + 25, panelY + 69, panelX + 59, panelY + 103, 0xFF090806);
        graphics.fill(panelX + 23, panelY + 67, panelX + 57, panelY + 101,
                entry.category().accentColor());
        graphics.fill(panelX + 25, panelY + 69, panelX + 55, panelY + 99, PANEL_DARK);
        graphics.outline(panelX + 23, panelY + 67, 34, 34, 0xFF948674);

        int backX = panelX + panelWidth - 70;
        int backY = panelY + panelHeight - 29;
        boolean backHovered = mouseX >= backX && mouseX <= backX + 58
                && mouseY >= backY + Math.round(animationOffset())
                && mouseY <= backY + 18 + Math.round(animationOffset());
        graphics.fill(backX + 2, backY + 3, backX + 60, backY + 21, 0xFF100E0B);
        graphics.fill(backX, backY, backX + 58, backY + 18,
                backHovered ? 0xFF51483D : PANEL_DARK);
        graphics.outline(backX, backY, 58, 18,
                backHovered ? entry.tab().accentColor() : 0xFF756B5D);
        graphics.fill(backX + 2, backY + 1, backX + 56, backY + 2,
                backHovered ? 0xFFFFDFA8 : 0xFF9B8A70);
        graphics.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(0.0F, animationOffset());
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = viewportLeft;
        int right = viewportRight;
        int contentWidth = Math.max(64, right - left - 12);
        int titleX = panelX + 68;
        int titleRight = panelX + panelWidth - 24;
        int levelY = panelY + 73;

        // Header hierarchy: emblem left; name, state, and description to its right.
        ArcaneVaultScreen.drawArcaneSeal(graphics, panelX + 17, panelY + 14, entry.tab().accentColor());
        graphics.text(font, "ARCANEVAULT  /  TALENT ARCHIVE", panelX + 41, panelY + 25, MUTED);
        String context = entry.tab().label().toUpperCase() + "  /  " + entry.category().label().toUpperCase();
        graphics.text(font, context, titleRight - font.width(context), panelY + 25,
                entry.category().accentColor());

        ArcaneVaultScreen.drawCategoryIcon(graphics, entry.category(), panelX + 32, panelY + 75);
        String levelText = "LV " + entry.level() + "/" + entry.maxLevel();
        int levelWidth = font.width(levelText);
        int titleWidth = Math.max(48, titleRight - titleX - levelWidth - 12);
        graphics.text(font, ellipsize(entry.title(), titleWidth), titleX, levelY, TEXT);
        graphics.text(font, levelText, titleRight - levelWidth, levelY, entry.tab().accentColor());

        String status = entry.code() + "  •  " + (entry.unlocked() ? "UNLOCKED" : "LOCKED");
        graphics.text(font, status, titleX, panelY + 87, entry.unlocked() ? UNLOCKED : LOCKED);
        graphics.text(font, ellipsize(entry.description(), Math.max(48, titleRight - titleX)),
                titleX, panelY + 102, MUTED);

        // The scroll viewport clips long content instead of compressing it into the panel.
        graphics.enableScissor(viewportLeft, viewportTop, viewportRight, viewportBottom);
        int cursorY = viewportTop + 8 - scrollOffset;

        graphics.text(font, "DESCRIPTION", left, cursorY, entry.category().accentColor());
        cursorY += 16;
        cursorY = drawWrapped(graphics, entry.description(), left, cursorY, contentWidth, MUTED);
        cursorY += 14;

        graphics.text(font, "INDIVIDUAL PROGRESS", left, cursorY, entry.tab().accentColor());
        cursorY += 16;
        int segmentGap = 2;
        int segmentWidth = Math.max(1, (contentWidth - 9 * segmentGap) / 10);
        for (int i = 0; i < 10; i++) {
            int sx = left + i * (segmentWidth + segmentGap);
            graphics.fill(sx, cursorY, sx + segmentWidth, cursorY + 7,
                    entry.progressPercent() >= (i + 1) * 10 ? entry.tab().accentColor() : BAR_BG);
        }
        cursorY += 13;
        String progressLabel = entry.level() >= entry.maxLevel()
                ? "MAX LEVEL"
                : entry.progressPercent() + "% current-level progress";
        graphics.text(font, progressLabel, left, cursorY, MUTED);
        cursorY += 24;

        graphics.text(font, "UNLOCK REQUIREMENTS", left, cursorY, entry.category().accentColor());
        cursorY += 16;
        cursorY = drawWrapped(graphics, entry.unlockRequirement(), left, cursorY, contentWidth, MUTED);
        cursorY += 14;

        graphics.text(font, "PROGRESSION METHOD", left, cursorY, entry.category().accentColor());
        cursorY += 16;
        cursorY = drawWrapped(graphics, entry.progressionMethod(), left, cursorY, contentWidth, MUTED);
        cursorY += 14;

        graphics.text(font, "EFFECT & STATISTICS PREVIEW", left, cursorY, entry.category().accentColor());
        cursorY += 16;
        cursorY = drawWrapped(graphics, entry.effectPreview(), left, cursorY, contentWidth, MUTED);

        contentHeight = cursorY + scrollOffset - viewportTop + 8;
        maxScroll = Math.max(0, contentHeight - (viewportBottom - viewportTop));
        if (scrollOffset > maxScroll) {
            scrollOffset = maxScroll;
        }

        drawScrollbar(graphics);
        graphics.disableScissor();
        String backLabel = "BACK";
        int backX = panelX + panelWidth - 70;
        int backY = panelY + panelHeight - 29;
        graphics.text(font, backLabel, backX + (58 - font.width(backLabel)) / 2,
                backY + 5, MUTED);
        graphics.pose().popMatrix();
    }

    private int drawWrapped(
            GuiGraphicsExtractor graphics,
            String value,
            int x,
            int y,
            int maxWidth,
            int color
    ) {
        List<FormattedCharSequence> lines = font.split(Component.literal(value), Math.max(24, maxWidth));
        for (int i = 0; i < lines.size(); i++) {
            graphics.text(font, lines.get(i), x, y + i * 10, color);
        }
        return y + lines.size() * 10;
    }

    private String ellipsize(String value, int maxWidth) {
        if (font.width(value) <= maxWidth) {
            return value;
        }
        String suffix = "...";
        int end = value.length();
        while (end > 0 && font.width(value.substring(0, end) + suffix) > maxWidth) {
            end = value.offsetByCodePoints(end, -1);
        }
        return value.substring(0, end).stripTrailing() + suffix;
    }

    private void drawScrollbar(GuiGraphicsExtractor graphics) {
        if (maxScroll <= 0) {
            return;
        }

        int trackX = viewportRight - 4;
        int trackTop = viewportTop + 3;
        int trackBottom = viewportBottom - 3;
        int trackHeight = Math.max(1, trackBottom - trackTop);
        int viewportHeight = Math.max(1, viewportBottom - viewportTop);
        int thumbHeight = Math.max(18, trackHeight * viewportHeight / Math.max(viewportHeight, contentHeight));
        thumbHeight = Math.min(trackHeight, thumbHeight);
        int thumbTravel = Math.max(0, trackHeight - thumbHeight);
        int thumbY = trackTop + (maxScroll == 0 ? 0 : thumbTravel * scrollOffset / maxScroll);

        graphics.fill(trackX, trackTop, trackX + 4, trackBottom, SCROLL_TRACK);
        graphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, entry.tab().accentColor());
    }

    private boolean inputReady() {
        return System.currentTimeMillis() - animationStartedAt >= 180L;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float panelOffset = animationOffset();
        double visibleTop = viewportTop + panelOffset;
        double visibleBottom = viewportBottom + panelOffset;
        if (mouseX >= viewportLeft && mouseX <= viewportRight
                && mouseY >= visibleTop && mouseY <= visibleBottom
                && maxScroll > 0 && scrollY != 0.0D) {
            scrollOffset = Math.max(0, Math.min(maxScroll,
                    scrollOffset - (int) Math.round(scrollY * 24.0D)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private float animationOffset() {
        float t = Math.min(1.0F, (System.currentTimeMillis() - animationStartedAt) / 180.0F);
        float inverse = 1.0F - t;
        return 38.0F * inverse * inverse * inverse;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
