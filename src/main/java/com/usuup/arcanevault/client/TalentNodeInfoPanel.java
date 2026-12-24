package com.usuup.arcanevault.client;

import com.mojang.blaze3d.platform.InputConstants;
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

/** Client-only renderer and input handler for the fixed bottom-left Talent node info panel. */
public final class TalentNodeInfoPanel {
    private static final TalentNodeInfoPanelState STATE = new TalentNodeInfoPanelState();
    private static final int TEXT_COLOR = 0xFFE3E6F0;
    private static final int PANEL_COLOR = 0xE010121B;
    private static final int BORDER_COLOR = 0xFF747B91;
    private static final int TRACK_COLOR = 0xAA000000;
    private static final int THUMB_COLOR = 0xFFD0D4E0;
    private TalentNodeInfoPanel() {}

    public static void render(GuiGraphicsExtractor graphics, AdvancementTab tab, int leftPos, int topPos) {
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active == null) return;
        TalentNodeInfoPanelLayout.Bounds b = active.bounds();
        Font font = Minecraft.getInstance().font;
        int x = b.panelX(), y = b.panelY(), right = b.panelRight(), bottom = b.panelBottom();
        graphics.fill(x, y, right, bottom, PANEL_COLOR);
        graphics.outline(x, y, b.panelWidth(), b.panelHeight(), BORDER_COLOR);
        int titleWidth = Math.max(1, b.panelWidth() - 12);
        List<FormattedCharSequence> titleLines = font.split(active.title(), titleWidth);
        if (!titleLines.isEmpty()) graphics.text(font, titleLines.get(0), x + 6, y + 4, 0xFFFFAA00, false);
        String modeLabel = active.mode() == TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION
                ? "Deskripsi lengkap" : "Persyaratan & progres";
        List<FormattedCharSequence> modeLines = font.split(Component.literal(modeLabel), titleWidth);
        if (!modeLines.isEmpty()) graphics.text(font, modeLines.get(0), x + 6, y + 14, 0xFF9CA4BC, false);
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
    }

    public static boolean handleScroll(double mouseX, double mouseY, double scrollY,
                                       AdvancementTab tab, int leftPos, int topPos) {
        ActivePanel active = prepare(tab, leftPos, topPos);
        if (active == null || scrollY == 0.0D || !active.bounds().containsViewport(mouseX, mouseY)) return false;
        if (STATE.maxScroll() <= 0) return true;
        int delta = (int) Math.round(-scrollY * TalentNodeInfoPanelLayout.LINE_HEIGHT * 3.0D);
        if (delta == 0) delta = scrollY > 0.0D ? -TalentNodeInfoPanelLayout.LINE_HEIGHT
                : TalentNodeInfoPanelLayout.LINE_HEIGHT;
        STATE.scrollBy(delta);
        return true;
    }

    private static ActivePanel prepare(AdvancementTab tab, int leftPos, int topPos) {
        if (tab == null) { STATE.clear(); return null; }
        AdvancementWidget widget = TalentHoverTracker.getHovered(tab);
        if (widget == null) widget = ((AdvancementTabAccessor) tab).arcanevault$getHovered();
        if (widget == null) { STATE.clear(); return null; }
        AdvancementHolder holder = widget.getAdvancement();
        if (!ArcaneVault.MOD_ID.equals(holder.id().getNamespace())
                || !TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) {
            STATE.clear(); return null;
        }

        boolean shiftDown = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT);
        boolean controlDown = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL);
        TalentNodeInfoPanelState.Mode mode = shiftDown ? TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION
                : controlDown ? TalentNodeInfoPanelState.Mode.REQUIREMENTS : null;
        if (mode == null) { STATE.clear(); return null; }

        Minecraft minecraft = Minecraft.getInstance();
        var connection = minecraft.getConnection();
        AdvancementProgress progress = connection == null ? null
                : connection.getAdvancements().progress().get(holder);
        List<Component> content = mode == TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION
                ? TalentNodeTooltipFormatter.formatDescription(holder)
                : TalentNodeTooltipFormatter.formatRequirements(holder, progress);
        TalentNodeInfoPanelLayout.Bounds bounds = TalentNodeInfoPanelLayout.compute(
                AdvancementScreenLayout.insideLeft(leftPos), AdvancementScreenLayout.insideTop(topPos),
                AdvancementScreenLayout.insideWidth(), AdvancementScreenLayout.insideHeight());
        Font font = minecraft.font;
        ArrayList<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : content) {
            wrapped.addAll(TalentNodeInfoPanelLayout.wrap(line, bounds.contentWidth(),
                    (component, width) -> font.split(component, width)));
        }
        int contentHeight = wrapped.size() * TalentNodeInfoPanelLayout.LINE_HEIGHT;
        STATE.update(holder.id().toString(), mode, contentHeight, bounds.viewportHeight());
        return new ActivePanel(widget.getDisplay().title(), mode, bounds, List.copyOf(wrapped), contentHeight);
    }

    private record ActivePanel(Component title, TalentNodeInfoPanelState.Mode mode,
                               TalentNodeInfoPanelLayout.Bounds bounds,
                               List<FormattedCharSequence> lines, int contentHeight) {}
}
