package com.usuup.arcanevault.client;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.TalentNodeInfoPanelLayout;
import com.usuup.arcanevault.TalentNodeInfoPanelState;
import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import com.usuup.arcanevault.mixin.AdvancementTabAccessor;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Client-only renderer and input handler for the persistent right-side Talent node info panel. */
public final class TalentNodeInfoPanel {
    private static final TalentNodeInfoPanelState STATE = new TalentNodeInfoPanelState();
    private static ActivePanel lastActivePanel;
    private static AdvancementTab selectedOnTab;
    private static AdvancementHolder selectedHolder;
    private static final int TEXT_COLOR = 0xFFE3E6F0;
    private static final int PANEL_COLOR = 0xE010121B;
    private static final int BORDER_COLOR = 0xFF747B91;
    private static final int TRACK_COLOR = 0xAA000000;
    private static final int THUMB_COLOR = 0xFFD0D4E0;
    private static final int FOOTER_BACKGROUND = 0xFF242938;
    private TalentNodeInfoPanel() {}

    public static void render(GuiGraphicsExtractor graphics, AdvancementTab tab, int leftPos, int topPos) {
        if (!STATE.isOpen()) return;
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active == null) {
            if (TalentInterfaceScreen.isActive()) renderPlaceholder(graphics, leftPos, topPos);
            return;
        }

        TalentNodeInfoPanelLayout.Bounds b = active.bounds();
        Font font = Minecraft.getInstance().font;
        int x = b.panelX(), y = b.panelY(), right = b.panelRight(), bottom = b.panelBottom();
        graphics.fill(x, y, right, bottom, PANEL_COLOR);
        graphics.outline(x, y, b.panelWidth(), b.panelHeight(), BORDER_COLOR);

        List<FormattedCharSequence> titleLines = font.split(active.title(), Math.max(1, b.panelWidth() - 12));
        if (!titleLines.isEmpty()) graphics.text(font, titleLines.get(0), x + 6, y + 4, 0xFFFFAA00, false);
        List<FormattedCharSequence> progressLines = font.split(active.progress(), Math.max(1, b.panelWidth() - 12));
        if (!progressLines.isEmpty()) graphics.text(font, progressLines.get(0), x + 6, y + 14, 0xFFB8C0D8, false);
        graphics.horizontalLine(x + 5, right - 5, y + TalentNodeInfoPanelLayout.HEADER_HEIGHT - 1, 0xFF41475A);

        int viewportX = b.viewportX(), viewportY = b.viewportY();
        int viewportBottom = viewportY + b.viewportHeight();
        graphics.enableScissor(viewportX, viewportY, viewportX + b.viewportWidth(), viewportBottom);
        try {
            int lineY = viewportY - STATE.scrollOffset();
            for (FormattedCharSequence line : active.lines()) {
                graphics.text(font, line, viewportX, lineY, TEXT_COLOR, false);
                lineY += TalentNodeInfoPanelLayout.LINE_HEIGHT;
            }
        } finally {
            graphics.disableScissor();
        }

        if (STATE.maxScroll() > 0) {
            graphics.fill(b.scrollbarX(), viewportY, b.scrollbarX() + 2, viewportBottom, TRACK_COLOR);
            int thumbHeight = Math.max(8, b.viewportHeight() * b.viewportHeight()
                    / Math.max(1, active.contentHeight()));
            thumbHeight = Math.min(b.viewportHeight(), thumbHeight);
            int travel = b.viewportHeight() - thumbHeight;
            int thumbY = viewportY + travel * STATE.scrollOffset() / STATE.maxScroll();
            graphics.fill(b.scrollbarX(), thumbY, b.scrollbarX() + 2, thumbY + thumbHeight, THUMB_COLOR);
        }

        int footerY = b.footerY();
        graphics.fill(x + 5, footerY, right - 5, bottom - 4, FOOTER_BACKGROUND);
        graphics.outline(x + 5, footerY, Math.max(1, b.panelWidth() - 10),
                Math.max(1, bottom - 4 - footerY), 0xFF596178);
        List<FormattedCharSequence> footerLines = font.split(active.footerStatus(), Math.max(1, b.panelWidth() - 20));
        if (!footerLines.isEmpty()) graphics.text(font, footerLines.get(0), x + 9, footerY + 3,
                active.unlocked() ? 0xFF75D69A : 0xFFFFD36A, false);
    }

    private static void renderPlaceholder(GuiGraphicsExtractor graphics, int leftPos, int topPos) {
        TalentNodeInfoPanelLayout.Bounds b = bounds(leftPos, topPos);
        int x = b.panelX(), y = b.panelY(), right = b.panelRight(), bottom = b.panelBottom();
        graphics.fill(x, y, right, bottom, PANEL_COLOR);
        graphics.outline(x, y, b.panelWidth(), b.panelHeight(), BORDER_COLOR);
        Font font = Minecraft.getInstance().font;
        graphics.text(font, Component.literal("Talent Interface"), x + 6, y + 5, 0xFFFFAA00, false);
        graphics.horizontalLine(x + 5, right - 5, y + TalentNodeInfoPanelLayout.HEADER_HEIGHT - 1, 0xFF41475A);
        List<String> hints = List.of(
                "Pilih node untuk melihat detail.",
                "Klik kiri: pilih node.",
                "Klik kanan: buka node jika tersedia."
        );
        int lineY = b.viewportY();
        for (String hint : hints) {
            for (FormattedCharSequence line : font.split(Component.literal(hint), b.contentWidth())) {
                graphics.text(font, line, b.viewportX(), lineY, TEXT_COLOR, false);
                lineY += TalentNodeInfoPanelLayout.LINE_HEIGHT;
            }
        }
    }

    public static void selectNode(AdvancementTab tab, AdvancementHolder holder) {
        if (tab == null || holder == null
                || !ArcaneVault.MOD_ID.equals(holder.id().getNamespace())
                || !TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) {
            clearSelection();
            return;
        }
        selectedOnTab = tab;
        selectedHolder = holder;
        lastActivePanel = null;
    }

    public static void clearSelection() {
        selectedOnTab = null;
        selectedHolder = null;
        lastActivePanel = null;
    }

    public static boolean handleLeftShiftPressed(AdvancementTab tab, int leftPos, int topPos) {
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active == null) return false;
        return STATE.pressLeftShift();
    }

    public static void handleLeftShiftReleased() {
        STATE.releaseLeftShift();
    }

    /** Keeps the detail panel open for the dedicated Talent interface. */
    public static void setOpen(boolean open) {
        if (STATE.isOpen() != open) STATE.toggle();
    }

    public static boolean handleScroll(double mouseX, double mouseY, double scrollY,
                                       AdvancementTab tab, int leftPos, int topPos) {
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active == null || !STATE.isOpen() || scrollY == 0.0D
                || !active.bounds().containsViewport(mouseX, mouseY)) return false;
        if (STATE.maxScroll() <= 0) return true;
        int delta = (int) Math.round(-scrollY * TalentNodeInfoPanelLayout.LINE_HEIGHT * 3.0D);
        if (delta == 0) delta = scrollY > 0.0D ? -TalentNodeInfoPanelLayout.LINE_HEIGHT
                : TalentNodeInfoPanelLayout.LINE_HEIGHT;
        STATE.scrollBy(delta);
        return true;
    }

    public static boolean handleHorizontalTreeScroll(double mouseX, double mouseY,
                                                       double scrollX, double scrollY, boolean shiftDown,
                                                       boolean controlDown, AdvancementTab tab,
                                                       int leftPos, int topPos) {
        if (controlDown || tab == null) return false;
        double screenDelta = AdvancementZoomState.horizontalWheelPixels(scrollX, scrollY, shiftDown);
        if (screenDelta == 0.0D) return false;
        int canvasX = AdvancementScreenLayout.insideLeft(leftPos);
        int canvasY = AdvancementScreenLayout.insideTop(topPos);
        if (mouseX < canvasX || mouseY < canvasY
                || mouseX >= canvasX + AdvancementScreenLayout.insideWidth()
                || mouseY >= canvasY + AdvancementScreenLayout.insideHeight()) return false;
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active != null && STATE.isOpen()
                && mouseX >= active.bounds().panelX() && mouseX < active.bounds().panelRight()
                && mouseY >= active.bounds().panelY() && mouseY < active.bounds().panelBottom()) return false;
        tab.scroll(screenDelta, 0.0D);
        return true;
    }

    private static ActivePanel prepare(AdvancementTab tab, int leftPos, int topPos) {
        if (tab == null) {
            if (TalentInterfaceScreen.isActive()) clearSelection();
            else clear();
            return null;
        }
        if (selectedOnTab != null && selectedOnTab != tab) clearSelection();

        AdvancementWidget widget = TalentHoverTracker.getHovered(tab);
        if (widget == null) widget = ((AdvancementTabAccessor) tab).arcanevault$getHovered();
        AdvancementHolder holder = selectedOnTab == tab ? selectedHolder : null;
        if (holder == null && widget != null) holder = widget.getAdvancement();

        if (holder != null) {
            if (!ArcaneVault.MOD_ID.equals(holder.id().getNamespace())
                    || !TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) {
                if (TalentInterfaceScreen.isActive()) clearSelection();
                else clear();
                return null;
            }
            Minecraft minecraft = Minecraft.getInstance();
            var connection = minecraft.getConnection();
            AdvancementProgress progress = connection == null ? null
                    : connection.getAdvancements().progress().get(holder);
            List<Component> panelContent = TalentNodeTooltipFormatter.formatPanelContent(holder, progress);
            Component title = panelContent.get(0);
            Component progressSummary = panelContent.get(1);
            Component footer = panelContent.get(panelContent.size() - 1);
            boolean unlocked = footer.getString().contains("Terbuka");
            List<Component> body = panelContent.subList(2, panelContent.size() - 1);
            TalentNodeInfoPanelLayout.Bounds bounds = bounds(leftPos, topPos);
            Font font = minecraft.font;
            ArrayList<FormattedCharSequence> wrapped = new ArrayList<>();
            for (Component line : body) {
                wrapped.addAll(TalentNodeInfoPanelLayout.wrap(line, bounds.contentWidth(),
                        (component, width) -> font.split(component, width)));
            }
            int contentHeight = wrapped.size() * TalentNodeInfoPanelLayout.LINE_HEIGHT;
            STATE.update(holder.id().toString(), contentHeight, bounds.viewportHeight());
            lastActivePanel = new ActivePanel(tab, title, progressSummary, footer, bounds,
                    List.copyOf(wrapped), contentHeight, unlocked);
            return lastActivePanel;
        }

        if (lastActivePanel == null || lastActivePanel.tab() != tab) {
            if (!TalentInterfaceScreen.isActive()) clear();
            return null;
        }
        TalentNodeInfoPanelLayout.Bounds currentBounds = bounds(leftPos, topPos);
        if (!currentBounds.equals(lastActivePanel.bounds())) {
            if (!TalentInterfaceScreen.isActive()) clear();
            else lastActivePanel = null;
            return null;
        }
        return lastActivePanel;
    }

    private static TalentNodeInfoPanelLayout.Bounds bounds(int leftPos, int topPos) {
        return TalentNodeInfoPanelLayout.compute(
                AdvancementScreenLayout.insideLeft(leftPos), AdvancementScreenLayout.insideTop(topPos),
                AdvancementScreenLayout.insideWidth(), AdvancementScreenLayout.insideHeight());
    }

    private static void clear() {
        STATE.clear();
        clearSelection();
    }

    private record ActivePanel(AdvancementTab tab, Component title, Component progress, Component footerStatus,
                               TalentNodeInfoPanelLayout.Bounds bounds,
                               List<FormattedCharSequence> lines, int contentHeight, boolean unlocked) {}
}
