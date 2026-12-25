package com.usuup.arcanevault.client;

import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Standalone Talent tree. Advancement data remains authoritative; this screen owns its presentation and input. */
public final class TalentInterfaceScreen extends Screen {
    private static final int BORDER = 0xFF555555;
    private static final int TEXT = 0xFFE0E0E0;
    private static final int MUTED = 0xFFAAAAAA;
    private static final int GOLD = 0xFFFFD34E;
    private static final int GREEN = 0xFF55CC77;
    private static final int RED = 0xFFE06A6A;
    private static final int NODE_SIZE = 26;
    private static final float MIN_ZOOM = 0.35F;
    private static final float MAX_ZOOM = 1.75F;

    private final Map<AdvancementNode, AdvancementWidget> widgets = new HashMap<>();
    private final List<AdvancementNode> nodes = new ArrayList<>();
    private ClientAdvancements advancements;
    private AdvancementHolder selected;
    private EditBox searchBox;
    private Button allFilter;
    private Button lockedFilter;
    private Button unlockedFilter;
    private Button unlockButton;
    private Filter filter = Filter.ALL;

    private int panelX, panelY, panelWidth, panelHeight;
    private int graphX, graphY, graphWidth, graphHeight;
    private int detailX, detailY, detailWidth, detailHeight;
    private double panX, panY;
    private float zoom = 1.0F;
    private double centerWorldX, centerWorldY;
    private boolean dragging;
    private double detailScroll;
    private int detailContentHeight;
    private int detailViewportHeight;

    private enum Filter { ALL, LOCKED, UNLOCKED }

    public TalentInterfaceScreen() {
        super(Component.translatable("gui.arcanevault.talents"));
    }

    /** Compatibility hook for old client-only helpers; this is not an Advancement screen. */
    public static boolean isActive() {
        return Minecraft.getInstance().gui.screen() instanceof TalentInterfaceScreen;
    }

    @Override
    protected void init() {
        layout();
        rebuildTalentNodes();

        searchBox = new EditBox(font, panelX + 10, panelY + 24,
                Math.min(142, Math.max(92, panelWidth / 5)), 18,
                Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.translatable("gui.arcanevault.talents.search"));
        addRenderableWidget(searchBox);

        int filterX = searchBox.getX() + searchBox.getWidth() + 5;
        allFilter = addRenderableWidget(Button.builder(
                Component.translatable("gui.arcanevault.talents.all"), button -> setFilter(Filter.ALL))
                .bounds(filterX, panelY + 24, 38, 18).build());
        lockedFilter = addRenderableWidget(Button.builder(
                Component.translatable("gui.arcanevault.talents.locked"), button -> setFilter(Filter.LOCKED))
                .bounds(filterX + 40, panelY + 24, 58, 18).build());
        unlockedFilter = addRenderableWidget(Button.builder(
                Component.translatable("gui.arcanevault.talents.unlocked"), button -> setFilter(Filter.UNLOCKED))
                .bounds(filterX + 100, panelY + 24, 62, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.reset_view"),
                button -> resetView()).bounds(panelX + panelWidth - 92, panelY + 24, 82, 18).build());

        unlockButton = addRenderableWidget(Button.builder(
                Component.translatable("gui.arcanevault.talents.unlock"), button -> requestSelectedUnlock())
                .bounds(detailX + 8, detailY + detailHeight - 28, Math.max(80, detailWidth - 16), 20).build());
        updateFilterButtons();
        updateUnlockButton();
    }

    private void layout() {
        panelWidth = Math.max(220, Math.min(width - 16, 1040));
        panelHeight = Math.max(160, Math.min(height - 16, 680));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        int contentTop = panelY + 48;
        int contentHeight = Math.max(90, panelHeight - 58);
        int availableWidth = Math.max(200, panelWidth - 24);
        graphWidth = Math.max(110, (int) (availableWidth * 0.66));
        detailWidth = Math.max(88, availableWidth - graphWidth - 8);
        graphX = panelX + 8;
        graphY = contentTop;
        graphHeight = contentHeight;
        detailX = graphX + graphWidth + 8;
        detailY = contentTop;
        detailHeight = contentHeight;
    }

    private void rebuildTalentNodes() {
        widgets.clear();
        nodes.clear();
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        advancements = connection.getAdvancements();
        advancements.tree().repositionNodes();

        for (AdvancementNode node : advancements.tree().nodes()) {
            AdvancementHolder holder = node.holder();
            if (!"arcanevault".equals(holder.id().getNamespace())
                    || !TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) continue;
            AdvancementWidget widget = AdvancementWidget.createWidget(Minecraft.getInstance(), node);
            if (widget == null) continue;
            AdvancementProgress progress = advancements.progress().get(holder);
            if (progress != null) widget.setProgress(progress);
            widgets.put(node, widget);
            nodes.add(node);
        }

        nodes.sort(Comparator
                .comparingDouble((AdvancementNode node) -> widgets.get(node).getY())
                .thenComparingDouble(node -> widgets.get(node).getX())
                .thenComparing(node -> node.holder().id().toString()));

        for (AdvancementNode node : nodes) {
            AdvancementNode parent = node.parent();
            AdvancementWidget parentWidget = parent == null ? null : widgets.get(parent);
            AdvancementWidget childWidget = widgets.get(node);
            if (parentWidget != null && childWidget != null) parentWidget.addChild(childWidget);
        }

        if (selected == null || nodes.stream().noneMatch(node -> node.holder().equals(selected))) {
            selected = nodes.stream().map(AdvancementNode::holder).findFirst().orElse(null);
        }
        fitTreeToViewport();
    }

    private void fitTreeToViewport() {
        if (nodes.isEmpty()) {
            centerWorldX = centerWorldY = 0.0D;
            panX = panY = 0.0D;
            zoom = 1.0F;
            return;
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (AdvancementNode node : nodes) {
            AdvancementWidget widget = widgets.get(node);
            minX = Math.min(minX, widget.getX());
            minY = Math.min(minY, widget.getY());
            maxX = Math.max(maxX, widget.getX() + NODE_SIZE);
            maxY = Math.max(maxY, widget.getY() + NODE_SIZE);
        }
        centerWorldX = (minX + maxX) / 2.0D;
        centerWorldY = (minY + maxY) / 2.0D;
        double spanX = Math.max(1.0D, maxX - minX + 48.0D);
        double spanY = Math.max(1.0D, maxY - minY + 48.0D);
        zoom = (float) Math.max(MIN_ZOOM, Math.min(1.0D,
                Math.min((graphWidth - 28.0D) / spanX, (graphHeight - 28.0D) / spanY)));
        panX = panY = 0.0D;
    }

    private void resetView() { fitTreeToViewport(); }

    private void setFilter(Filter next) {
        filter = next;
        updateFilterButtons();
    }

    private void updateFilterButtons() {
        if (allFilter == null) return;
        allFilter.setMessage(filter == Filter.ALL ? Component.literal("✓ ").append(Component.translatable("gui.arcanevault.talents.all")) : Component.translatable("gui.arcanevault.talents.all"));
        lockedFilter.setMessage(filter == Filter.LOCKED ? Component.literal("✓ ").append(Component.translatable("gui.arcanevault.talents.locked")) : Component.translatable("gui.arcanevault.talents.locked"));
        unlockedFilter.setMessage(filter == Filter.UNLOCKED ? Component.literal("✓ ").append(Component.translatable("gui.arcanevault.talents.unlocked")) : Component.translatable("gui.arcanevault.talents.unlocked"));
    }

    private void updateUnlockButton() {
        if (unlockButton == null) return;
        boolean unlocked = selected != null && isUnlocked(selected);
        boolean manual = selected != null && TalentUnlockClientActions.isManualUnlockNode(selected.id());
        unlockButton.active = !unlocked && manual;
        unlockButton.setMessage(Component.translatable(unlocked
                ? "gui.arcanevault.talents.unlocked_status"
                : manual ? "gui.arcanevault.talents.unlock" : "gui.arcanevault.talents.progress_only"));
    }

    private AdvancementProgress progress(AdvancementHolder holder) {
        return advancements == null ? null : advancements.progress().get(holder);
    }

    private boolean isUnlocked(AdvancementHolder holder) {
        AdvancementProgress value = progress(holder);
        return value != null && value.isDone();
    }

    private boolean matchesFilter(AdvancementHolder holder) {
        boolean unlocked = isUnlocked(holder);
        return switch (filter) {
            case ALL -> true;
            case LOCKED -> !unlocked;
            case UNLOCKED -> unlocked;
        };
    }

    private boolean matchesSearch(AdvancementHolder holder) {
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return true;
        String title = holder.value().display().map(display -> display.title().getString()).orElse("");
        return title.toLowerCase(Locale.ROOT).contains(query)
                || holder.id().toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private boolean isVisible(AdvancementHolder holder) {
        return matchesFilter(holder) && matchesSearch(holder);
    }

    private double graphOriginX() {
        return graphX + graphWidth / 2.0D + panX - centerWorldX * zoom;
    }

    private double graphOriginY() {
        return graphY + graphHeight / 2.0D + panY - centerWorldY * zoom;
    }

    private AdvancementNode nodeAt(double mouseX, double mouseY) {
        double worldX = (mouseX - graphOriginX()) / zoom;
        double worldY = (mouseY - graphOriginY()) / zoom;
        for (int i = nodes.size() - 1; i >= 0; i--) {
            AdvancementNode node = nodes.get(i);
            AdvancementWidget widget = widgets.get(node);
            if (widget != null && widget.isMouseOver(0, 0, (int) worldX, (int) worldY)) return node;
        }
        return null;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0x88000000);
        extractMenuBackground(graphics, panelX, panelY, panelWidth, panelHeight);
        graphics.outline(panelX, panelY, panelWidth, panelHeight, BORDER);
        graphics.fill(graphX, graphY, graphX + graphWidth, graphY + graphHeight, 0xD0101010);
        graphics.outline(graphX, graphY, graphWidth, graphHeight, BORDER);
        graphics.fill(detailX, detailY, detailX + detailWidth, detailY + detailHeight, 0xE0181818);
        graphics.outline(detailX, detailY, detailWidth, detailHeight, BORDER);
        graphics.horizontalLine(panelX + 8, panelX + panelWidth - 8, panelY + 20, 0xFF777777);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        graphics.text(font, Component.translatable("gui.arcanevault.talents"), panelX + 10, panelY + 7, GOLD, false);
        graphics.text(font, Component.translatable("gui.arcanevault.talents.nodes", nodes.size()),
                detailX + 8, detailY + 7, MUTED, false);
        extractTree(graphics, mouseX, mouseY);
        extractDetails(graphics);
        if (nodes.isEmpty()) {
            graphics.centeredText(font, Component.translatable("gui.arcanevault.talents.empty"),
                    graphX + graphWidth / 2, graphY + graphHeight / 2, RED);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void extractTree(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.enableScissor(graphX + 1, graphY + 1, graphX + graphWidth - 1, graphY + graphHeight - 1);
        try {
            graphics.pose().pushMatrix();
            graphics.pose().translate((float) graphOriginX(), (float) graphOriginY());
            graphics.pose().scale(zoom, zoom);
            for (AdvancementNode node : nodes) {
                AdvancementWidget widget = widgets.get(node);
                if (widget != null) widget.extractConnectivity(graphics, 0, 0, true);
            }
            for (AdvancementNode node : nodes) {
                AdvancementWidget widget = widgets.get(node);
                if (widget == null) continue;
                widget.extractRenderState(graphics, 0, 0);
                if (!isVisible(node.holder())) {
                    graphics.fill(widget.getX(), widget.getY(), widget.getX() + NODE_SIZE,
                            widget.getY() + NODE_SIZE, 0xAA000000);
                }
                if (selected != null && selected.equals(node.holder())) {
                    graphics.outline(widget.getX() - 2, widget.getY() - 2,
                            NODE_SIZE + 4, NODE_SIZE + 4, GOLD);
                }
            }
            graphics.pose().popMatrix();
        } finally {
            graphics.disableScissor();
        }

        AdvancementNode hovered = graphContains(mouseX, mouseY) ? nodeAt(mouseX, mouseY) : null;
        if (hovered != null) {
            Component title = hovered.holder().value().display()
                    .map(display -> display.title()).orElse(Component.literal("Talent"));
            graphics.setTooltipForNextFrame(title, mouseX, mouseY);
        }
    }

    private void extractDetails(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        if (selected == null) {
            graphics.text(font, Component.translatable("gui.arcanevault.talents.no_selection"),
                    detailX + 8, detailY + 28, MUTED, false);
            if (unlockButton != null) unlockButton.active = false;
            return;
        }

        Component title = selected.value().display()
                .map(display -> display.title()).orElse(Component.literal("Talent"));
        AdvancementProgress currentProgress = progress(selected);
        boolean unlocked = currentProgress != null && currentProgress.isDone();
        graphics.text(font, title, detailX + 8, detailY + 24, GOLD, false);
        Component status = unlocked
                ? Component.translatable("gui.arcanevault.talents.unlocked_status").withStyle(ChatFormatting.GREEN)
                : TalentUnlockClientActions.isManualUnlockNode(selected.id())
                    ? Component.translatable("gui.arcanevault.talents.manual_locked").withStyle(ChatFormatting.YELLOW)
                    : Component.translatable("gui.arcanevault.talents.progress_locked").withStyle(ChatFormatting.GRAY);
        graphics.text(font, status, detailX + 8, detailY + 36, unlocked ? GREEN : MUTED, false);

        List<Component> content = TalentNodeTooltipFormatter.formatPanelContent(selected, currentProgress);
        ArrayList<FormattedCharSequence> lines = new ArrayList<>();
        int textWidth = Math.max(48, detailWidth - 18);
        for (int i = 2; i < content.size() - 1; i++) {
            Component line = content.get(i);
            if (i == 3) {
                lines.addAll(font.split(Component.translatable("gui.arcanevault.talents.requirements")
                        .withStyle(ChatFormatting.GOLD), textWidth));
            } else {
                lines.addAll(font.split(line, textWidth));
            }
        }
        detailContentHeight = lines.size() * 10;
        detailViewportHeight = Math.max(24, detailHeight - 92);
        int maxScroll = Math.max(0, detailContentHeight - detailViewportHeight);
        detailScroll = Math.max(0.0D, Math.min(maxScroll, detailScroll));

        int viewportTop = detailY + 50;
        graphics.enableScissor(detailX + 5, viewportTop, detailX + detailWidth - 5,
                viewportTop + detailViewportHeight);
        try {
            int lineY = viewportTop - (int) detailScroll;
            for (FormattedCharSequence line : lines) {
                graphics.text(font, line, detailX + 8, lineY, TEXT, false);
                lineY += 10;
            }
        } finally {
            graphics.disableScissor();
        }

        if (unlockButton != null) {
            unlockButton.active = !unlocked && TalentUnlockClientActions.isManualUnlockNode(selected.id());
            unlockButton.setMessage(Component.translatable(unlocked
                    ? "gui.arcanevault.talents.unlocked_status"
                    : TalentUnlockClientActions.isManualUnlockNode(selected.id())
                        ? "gui.arcanevault.talents.unlock" : "gui.arcanevault.talents.progress_only"));
        }
    }

    private void requestSelectedUnlock() {
        if (selected == null || isUnlocked(selected)
                || !TalentUnlockClientActions.isManualUnlockNode(selected.id())) return;
        TalentUnlockClientActions.request(selected);
    }

    private boolean graphContains(double mouseX, double mouseY) {
        return mouseX >= graphX && mouseY >= graphY
                && mouseX < graphX + graphWidth && mouseY < graphY + graphHeight;
    }

    private boolean detailContains(double mouseX, double mouseY) {
        return mouseX >= detailX && mouseY >= detailY
                && mouseX < detailX + detailWidth && mouseY < detailY + detailHeight;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (graphContains(event.x(), event.y())) {
            if (event.button() == 0) {
                AdvancementNode hit = nodeAt(event.x(), event.y());
                if (hit != null) {
                    selected = hit.holder();
                    detailScroll = 0.0D;
                    updateUnlockButton();
                } else {
                    dragging = true;
                }
                return true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging && event.button() == 0) {
            panX += dx;
            panY += dy;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (detailContains(mouseX, mouseY)) {
            detailScroll = Math.max(0.0D, Math.min(
                    Math.max(0, detailContentHeight - detailViewportHeight),
                    detailScroll - scrollY * 18.0D));
            return true;
        }
        if (graphContains(mouseX, mouseY)) {
            float nextZoom = (float) Math.max(MIN_ZOOM, Math.min(MAX_ZOOM,
                    zoom * (scrollY > 0 ? 1.12F : 0.89F)));
            if (nextZoom != zoom) {
                double beforeX = (mouseX - graphX - graphWidth / 2.0D - panX) / zoom + centerWorldX;
                double beforeY = (mouseY - graphY - graphHeight / 2.0D - panY) / zoom + centerWorldY;
                zoom = nextZoom;
                panX = mouseX - graphX - graphWidth / 2.0D - (beforeX - centerWorldX) * zoom;
                panY = mouseY - graphY - graphHeight / 2.0D - (beforeY - centerWorldY) * zoom;
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        dragging = false;
        minecraft.gui.setScreen(null);
    }

    @Override
    public void removed() {
        super.removed();
        dragging = false;
        TalentNodeInfoPanel.clearSelection();
        TalentHoverTracker.clear();
    }
}
