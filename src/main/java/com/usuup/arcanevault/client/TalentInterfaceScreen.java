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
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Standalone Talent Tree UI. Advancement progress remains the authoritative unlock source. */
public final class TalentInterfaceScreen extends Screen {
    private static final int BACKDROP = 0xFF0D0F14;
    private static final int CANVAS = 0xFF12141A;
    private static final int PANEL = 0xFF171A21;
    private static final int NODE_BODY = 0xFF1E1B16;
    private static final int GOLD = 0xFFE5B84B;
    private static final int ICE = 0xFF83D9F2;
    private static final int SLATE = 0xFF647080;
    private static final int TEXT = 0xFFE8EAF0;
    private static final int MUTED = 0xFF929AA8;
    private static final int GREEN = 0xFF70D69A;
    private static final int NODE_SIZE = 26;
    private static final int ROOT_SIZE = 36;
    private static final float MIN_ZOOM = 0.35F;
    private static final float MAX_ZOOM = 2.0F;
    private static final int GRID_STEP = 32;
    private static final long TRANSITION_DURATION_MS = 200L;
    private static final long NODE_FEEDBACK_DURATION_MS = 220L;

    private final Map<AdvancementNode, AdvancementWidget> widgets = new HashMap<>();
    private final Map<AdvancementNode, NodePosition> positions = new HashMap<>();
    private final List<AdvancementNode> nodes = new ArrayList<>();
    private record NodePosition(int x, int y) {}
    private record CanvasTransform(double originX, double originY, double zoom) {
        double toCanvasX(double screenX) { return (screenX - originX) / zoom; }
        double toCanvasY(double screenY) { return (screenY - originY) / zoom; }
        double toScreenX(double canvasX) { return originX + canvasX * zoom; }
        double toScreenY(double canvasY) { return originY + canvasY * zoom; }
    }
    private AdvancementHolder selected;
    private EditBox searchBox;
    private Button allFilter;
    private Button lockedFilter;
    private Button unlockedFilter;
    private Button resetButton;
    private Button zoomInButton;
    private Button zoomOutButton;
    private Button recenterButton;
    private Button unlockButton;
    private Filter filter = Filter.ALL;

    private int panelX, panelY, panelWidth, panelHeight;
    private int toolbarY, canvasX, canvasY, canvasWidth, canvasHeight;
    private int detailX, detailY, detailWidth, detailHeight;
    private double panX, panY;
    private double centerWorldX, centerWorldY;
    private float zoom = 1.0F;
    private boolean dragging;
    private int dragButton = -1;
    private double detailScroll;
    private long openedAt;
    private long pulseAt;
    private long lockedShakeAt;
    private boolean closing;
    private long closingAt;
    private AdvancementHolder pulseTarget;
    private AdvancementHolder pendingUnlockTarget;
    private long pendingUnlockAt;
    private int detailContentHeight;
    private int detailViewportHeight;
    private AdvancementNode hoveredNode;

    private enum Filter { ALL, LOCKED, UNLOCKED }

    public TalentInterfaceScreen() {
        super(Component.translatable("gui.arcanevault.talents"));
    }

    public static boolean isActive() {
        return Minecraft.getInstance().gui.screen() instanceof TalentInterfaceScreen;
    }

    @Override
    protected void init() {
        openedAt = System.currentTimeMillis();
        closing = false;
        closingAt = 0L;
        layout();
        rebuildTalentNodes();

        int searchWidth = Math.max(112, Math.min(190, (int) (panelWidth * 0.17)));
        searchBox = new EditBox(font, canvasX, toolbarY, searchWidth, 20,
                Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.translatable("gui.arcanevault.talents.search"));
        addRenderableWidget(searchBox);

        int x = searchBox.getX() + searchBox.getWidth() + 6;
        int pillWidth = 78;
        allFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.ALL))
                .bounds(x, toolbarY, pillWidth, 20).build());
        lockedFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.LOCKED))
                .bounds(x + pillWidth + 4, toolbarY, pillWidth, 20).build());
        unlockedFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.UNLOCKED))
                .bounds(x + (pillWidth + 4) * 2, toolbarY, pillWidth, 20).build());

        resetButton = addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.reset_view"),
                b -> { playUiClick(1.0F); resetView(); }).bounds(panelX + panelWidth - 100, toolbarY, 92, 20).build());

        int controlY = canvasY + canvasHeight - 27;
        zoomInButton = addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            playUiClick(1.08F); zoomAt(1.15F, canvasX + 36, controlY);
        }).bounds(canvasX + 8, controlY, 22, 20).build());
        zoomOutButton = addRenderableWidget(Button.builder(Component.literal("−"), b -> {
            playUiClick(0.96F); zoomAt(1.0F / 1.15F, canvasX + 36, controlY);
        }).bounds(canvasX + 34, controlY, 22, 20).build());
        recenterButton = addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.center"),
                b -> { playUiClick(1.0F); resetView(); }).bounds(canvasX + 60, controlY, 76, 20).build());

        unlockButton = addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.unlock"),
                b -> requestSelectedUnlock()).bounds(detailX + 10, detailY + detailHeight - 22,
                Math.max(90, detailWidth - 20), 18).build());

        updateFilterButtons();
        updateUnlockButton();
    }

    private void layout() {
        panelWidth = Math.max(280, Math.min(width - 20, 1240));
        panelHeight = Math.max(190, Math.min(height - 20, 760));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        toolbarY = panelY + 30;

        int innerX = panelX + 14;
        int innerWidth = panelWidth - 28;
        int contentTop = panelY + 60;
        int contentHeight = panelHeight - 74;
        canvasWidth = Math.max(150, (int) (innerWidth * 0.65));
        detailWidth = innerWidth - canvasWidth - 12;
        canvasX = innerX;
        canvasY = contentTop;
        canvasHeight = contentHeight;
        detailX = canvasX + canvasWidth + 12;
        detailY = contentTop;
        detailHeight = contentHeight;
    }

    private void rebuildTalentNodes() {
        widgets.clear();
        nodes.clear();
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        var advancements = connection.getAdvancements();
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

        nodes.sort(Comparator.comparingDouble((AdvancementNode n) -> widgets.get(n).getY())
                .thenComparingDouble(n -> widgets.get(n).getX())
                .thenComparing(n -> n.holder().id().toString()));
        reflowNodePositions();
        for (AdvancementNode node : nodes) {
            AdvancementNode parent = node.parent();
            AdvancementWidget parentWidget = parent == null ? null : widgets.get(parent);
            AdvancementWidget childWidget = widgets.get(node);
            if (parentWidget != null && childWidget != null) parentWidget.addChild(childWidget);
        }

        if (selected == null || nodes.stream().noneMatch(n -> n.holder().equals(selected))) {
            selected = nodes.stream().map(AdvancementNode::holder).findFirst().orElse(null);
        }
        fitTreeToViewport();
    }

    private void reflowNodePositions() {
        positions.clear();
        Map<Integer, List<AdvancementNode>> layers = new java.util.TreeMap<>();
        for (AdvancementNode node : nodes) {
            int originalLayer = Math.round(widgets.get(node).getY() / 32.0F);
            layers.computeIfAbsent(originalLayer, ignored -> new ArrayList<>()).add(node);
        }

        int rowY = 0;
        for (List<AdvancementNode> layer : layers.values()) {
            layer.sort(Comparator.comparingInt((AdvancementNode n) -> widgets.get(n).getX())
                    .thenComparing(n -> n.holder().id().toString()));
            int[] xs = new int[layer.size()];
            int cursor = Integer.MIN_VALUE / 2;
            int minX = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE;
            int rowNodeHeight = 0;
            for (int i = 0; i < layer.size(); i++) {
                AdvancementNode node = layer.get(i);
                int size = nodeSize(node);
                int desired = widgets.get(node).getX();
                // Every node reserves a 76 px label footprint; the 36 px clear gap
                // keeps adjacent labels and neighboring columns visually separate.
                int min = i == 0 ? desired : cursor + 76 + 36;
                xs[i] = Math.max(desired, min);
                cursor = xs[i] + Math.max(size, 76);
                minX = Math.min(minX, xs[i]);
                maxX = Math.max(maxX, xs[i] + Math.max(size, 76));
                rowNodeHeight = Math.max(rowNodeHeight, size);
            }
            int shift = (minX + maxX) / 2;
            for (int i = 0; i < layer.size(); i++) {
                AdvancementNode node = layer.get(i);
                positions.put(node, new NodePosition(xs[i] - shift, rowY));
            }
            // Two wrapped label lines (18 px), 3 px label offset, and >=44 px
            // clear vertical space are reserved even when zoom hides ordinary labels.
            rowY += rowNodeHeight + 3 + 18 + 44;
        }
    }

    private int nodeX(AdvancementNode node) {
        NodePosition p = positions.get(node);
        int x = p == null ? widgets.get(node).getX() : p.x();
        if (selected != null && selected.equals(node.holder()) && lockedShakeAt > 0L) {
            long age = System.currentTimeMillis() - lockedShakeAt;
            if (age >= 0L && age < 180L) {
                double progress = age / 180.0D;
                double envelope = 1.0D - progress;
                x += (int) Math.round(Math.sin(progress * Math.PI * 6.0D) * 3.0D * envelope);
            }
        }
        return x;
    }

    private int nodeY(AdvancementNode node) {
        NodePosition p = positions.get(node);
        return p == null ? widgets.get(node).getY() : p.y();
    }

    private void layoutBounds(double[] bounds) {
        bounds[0] = Double.MAX_VALUE;
        bounds[1] = Double.MAX_VALUE;
        bounds[2] = -Double.MAX_VALUE;
        bounds[3] = -Double.MAX_VALUE;
        for (AdvancementNode node : nodes) {
            AdvancementWidget widget = widgets.get(node);
            int size = nodeSize(node);
            bounds[0] = Math.min(bounds[0], nodeX(node));
            bounds[1] = Math.min(bounds[1], nodeY(node));
            bounds[2] = Math.max(bounds[2], nodeX(node) + size);
            bounds[3] = Math.max(bounds[3], nodeY(node) + size + (nodeSize(node) == ROOT_SIZE || zoom >= 0.75F ? 22 : 0));
        }
    }

    private void fitTreeToViewport() {
        if (nodes.isEmpty()) {
            centerWorldX = centerWorldY = panX = panY = 0.0D;
            zoom = 1.0F;
            return;
        }
        double[] b = new double[4];
        layoutBounds(b);
        centerWorldX = (b[0] + b[2]) / 2.0D;
        centerWorldY = (b[1] + b[3]) / 2.0D;
        double spanX = Math.max(1.0D, b[2] - b[0] + 60.0D);
        double spanY = Math.max(1.0D, b[3] - b[1] + 60.0D);
        zoom = (float) Math.max(MIN_ZOOM, Math.min(1.0D,
                Math.min((canvasWidth - 32.0D) / spanX, (canvasHeight - 48.0D) / spanY)));
        panX = panY = 0.0D;
    }

    private void resetView() { fitTreeToViewport(); }

    private int nodeSize(AdvancementNode node) {
        String path = node.holder().id().getPath();
        return isStructuralNode(node) ? ROOT_SIZE : NODE_SIZE;
    }

    private boolean isStructuralNode(AdvancementNode node) {
        String path = node.holder().id().getPath();
        return path.equals("talent_tree/root")
                || path.matches("talent_tree/(ability|passive|skill)")
                || path.matches("talent_tree/(ability|passive|skill)/[^/]+");
    }

    private Component descriptionFor(AdvancementHolder holder) {
        String path = holder.id().getPath();
        String key = path.equals("talent_tree/root") ? "gui.arcanevault.talents.description.root"
                : path.matches("talent_tree/ability(/[^/]+)?") ? "gui.arcanevault.talents.description.ability"
                : path.matches("talent_tree/passive(/[^/]+)?") ? "gui.arcanevault.talents.description.passive"
                : path.matches("talent_tree/skill(/[^/]+)?") ? "gui.arcanevault.talents.description.skill" : null;
        if (key != null) return Component.translatable(key);
        return holder.value().display().map(d -> d.description())
                .filter(description -> !description.getString().isBlank())
                .orElse(Component.translatable("gui.arcanevault.talents.description_unavailable"));
    }

    private boolean isUnlocked(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        AdvancementProgress p = connection.getAdvancements().progress().get(holder);
        return p != null && p.isDone();
    }

    private boolean isAvailable(AdvancementNode node) {
        if (isUnlocked(node.holder())) return false;
        AdvancementNode parent = node.parent();
        return parent == null || isUnlocked(parent.holder());
    }

    private boolean isVisible(AdvancementHolder holder) {
        boolean unlocked = isUnlocked(holder);
        boolean filterMatch = switch (filter) {
            case ALL -> true;
            case LOCKED -> !unlocked;
            case UNLOCKED -> unlocked;
        };
        if (!filterMatch) return false;
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return true;
        String title = holder.value().display().map(d -> d.title().getString()).orElse("");
        String description = holder.value().display().map(d -> d.description().getString()).orElse("");
        return title.toLowerCase(Locale.ROOT).contains(query)
                || description.toLowerCase(Locale.ROOT).contains(query)
                || holder.id().toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private int count(Filter target) {
        int result = 0;
        for (AdvancementNode node : nodes) {
            boolean unlocked = isUnlocked(node.holder());
            if (target == Filter.ALL || (target == Filter.UNLOCKED && unlocked)
                    || (target == Filter.LOCKED && !unlocked)) result++;
        }
        return result;
    }

    private void setFilter(Filter next) {
        playUiClick(1.0F);
        filter = next;
        updateFilterButtons();
    }

    private void updateFilterButtons() {
        if (allFilter == null) return;
        allFilter.setMessage(filter == Filter.ALL
                ? Component.literal("• ").append(Component.translatable("gui.arcanevault.talents.all_count", count(Filter.ALL)))
                : Component.translatable("gui.arcanevault.talents.all_count", count(Filter.ALL)));
        lockedFilter.setMessage(filter == Filter.LOCKED
                ? Component.literal("• ").append(Component.translatable("gui.arcanevault.talents.locked_count", count(Filter.LOCKED)))
                : Component.translatable("gui.arcanevault.talents.locked_count", count(Filter.LOCKED)));
        unlockedFilter.setMessage(filter == Filter.UNLOCKED
                ? Component.literal("• ").append(Component.translatable("gui.arcanevault.talents.unlocked_count", count(Filter.UNLOCKED)))
                : Component.translatable("gui.arcanevault.talents.unlocked_count", count(Filter.UNLOCKED)));
    }

    private int completedCriteria(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return 0;
        AdvancementProgress p = connection.getAdvancements().progress().get(holder);
        if (p == null) return 0;
        int completed = 0;
        for (String key : holder.value().criteria().keySet()) {
            var criterion = p.getCriterion(key);
            if (criterion != null && criterion.isDone()) completed++;
        }
        return completed;
    }

    private int totalCriteria(AdvancementHolder holder) {
        return holder.value().criteria().size();
    }

    private int progressPercent(AdvancementHolder holder) {
        if (isUnlocked(holder)) return 100;
        int total = totalCriteria(holder);
        return total <= 0 ? 0 : Math.round(completedCriteria(holder) * 100.0F / total);
    }

    private String statusKey(AdvancementNode node) {
        if (isUnlocked(node.holder())) return "gui.arcanevault.talents.status_unlocked";
        if (isAvailable(node)) return "gui.arcanevault.talents.status_available";
        return "gui.arcanevault.talents.status_locked";
    }

    private int statusColor(AdvancementNode node) {
        if (isUnlocked(node.holder())) return GOLD;
        if (isAvailable(node)) return ICE;
        return SLATE;
    }

    private double originX() {
        return canvasX + canvasWidth / 2.0D + panX - centerWorldX * zoom;
    }

    private double originY() {
        return canvasY + canvasHeight / 2.0D + panY - centerWorldY * zoom;
    }

    private CanvasTransform canvasTransform() {
        return new CanvasTransform(originX(), originY(), zoom);
    }

    private double[] screenToWorld(double x, double y) {
        CanvasTransform transform = canvasTransform();
        return new double[]{transform.toCanvasX(x), transform.toCanvasY(y)};
    }

    private void playUiClick(float pitch) {
        if (minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.28F, pitch);
    }

    private void playUnlockChime() {
        if (minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 0.24F, 1.25F);
    }

    private void playLockedSound() {
        if (minecraft.player != null) minecraft.player.playSound(net.minecraft.sounds.SoundEvents.VILLAGER_NO, 0.20F, 0.72F);
    }

    private float transitionProgress(long now) {
        long start = closing ? closingAt : openedAt;
        return Math.max(0.0F, Math.min(1.0F, (now - start) / (float) TRANSITION_DURATION_MS));
    }

    private float easeOut(float progress) {
        float inverse = 1.0F - progress;
        return 1.0F - inverse * inverse * inverse;
    }

    /** Applies the same short panel transform in both extraction passes. */
    private void pushPanelTransition(GuiGraphicsExtractor graphics, long now) {
        float eased = easeOut(transitionProgress(now));
        float scale = closing ? 1.0F - 0.035F * eased : 0.965F + 0.035F * eased;
        float slideY = closing ? -5.0F * eased : 5.0F * (1.0F - eased);
        float centerX = panelX + panelWidth / 2.0F;
        float centerY = panelY + panelHeight / 2.0F;
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, centerY + slideY);
        graphics.pose().scale(scale, scale);
        graphics.pose().translate(-centerX, -centerY);
    }

    private void popPanelTransition(GuiGraphicsExtractor graphics) {
        graphics.pose().popMatrix();
    }

    private boolean canvasContains(double x, double y) {
        return x >= canvasX && y >= canvasY && x < canvasX + canvasWidth && y < canvasY + canvasHeight;
    }

    private boolean detailContains(double x, double y) {
        return x >= detailX && y >= detailY && x < detailX + detailWidth && y < detailY + detailHeight;
    }

    private AdvancementNode nodeAt(double mouseX, double mouseY) {
        if (!canvasContains(mouseX, mouseY)) return null;
        double[] world = screenToWorld(mouseX, mouseY);
        double worldX = world[0];
        double worldY = world[1];
        for (int i = nodes.size() - 1; i >= 0; i--) {
            AdvancementNode node = nodes.get(i);
            AdvancementWidget widget = widgets.get(node);
            int size = nodeSize(node);
            if (widget != null && worldX >= nodeX(node) && worldY >= nodeY(node)
                    && worldX < nodeX(node) + size && worldY < nodeY(node) + size) return node;
        }
        return null;
    }

    private void zoomAt(float multiplier, double mouseX, double mouseY) {
        float next = (float) Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom * multiplier));
        if (next == zoom) return;
        double[] world = screenToWorld(mouseX, mouseY);
        double worldX = world[0];
        double worldY = world[1];
        zoom = next;
        panX = mouseX - canvasX - canvasWidth / 2.0D - (worldX - centerWorldX) * zoom;
        panY = mouseY - canvasY - canvasHeight / 2.0D - (worldY - centerWorldY) * zoom;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, BACKDROP);
        graphics.outline(3, 3, width - 6, height - 6, 0xFF303642);
        pushPanelTransition(graphics, System.currentTimeMillis());
        try {
            graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL);
            graphics.outline(panelX, panelY, panelWidth, panelHeight, 0xFF414957);
            graphics.fill(canvasX, canvasY, canvasX + canvasWidth, canvasY + canvasHeight, CANVAS);
            graphics.fill(detailX, detailY, detailX + detailWidth, detailY + detailHeight, 0xFF151820);
            graphics.fill(detailX - 6, detailY, detailX - 5, detailY + detailHeight, 0xFF3A414D);
            graphics.horizontalLine(panelX + 12, panelX + panelWidth - 12, panelY + 23, 0xFF343B47);
            graphics.fill(panelX + 4, panelY + 4, panelX + 18, panelY + 5, GOLD);
            graphics.fill(panelX + 4, panelY + 4, panelX + 5, panelY + 18, GOLD);
            graphics.fill(panelX + panelWidth - 18, panelY + panelHeight - 5,
                    panelX + panelWidth - 4, panelY + panelHeight - 4, GOLD);
            graphics.fill(panelX + panelWidth - 5, panelY + panelHeight - 18,
                    panelX + panelWidth - 4, panelY + panelHeight - 4, GOLD);
        } finally {
            popPanelTransition(graphics);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.currentTimeMillis();
        float eased = easeOut(transitionProgress(now));
        pushPanelTransition(graphics, now);
        try {
            Font f = Minecraft.getInstance().font;
            graphics.text(f, Component.translatable("gui.arcanevault.talents"), panelX + 14, panelY + 8, GOLD, false);
            extractCanvas(graphics, mouseX, mouseY);
            extractDetails(graphics);
            extractZoomHud(graphics);
            extractChromeOverlay(graphics);
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        } finally {
            popPanelTransition(graphics);
        }

        int overlayAlpha = closing ? Math.round(eased * 150.0F) : Math.round((1.0F - eased) * 120.0F);
        if (overlayAlpha > 0) graphics.fill(0, 0, width, height, (overlayAlpha << 24));
        if (!closing && hoveredNode != null && canvasContains(mouseX, mouseY)) {
            Component title = hoveredNode.holder().value().display()
                    .map(d -> d.title()).orElse(Component.translatable("gui.arcanevault.talents"));
            Component status = Component.translatable(statusKey(hoveredNode));
            graphics.setTooltipForNextFrame(Component.empty().append(title).append(Component.literal(" · "))
                    .append(status), mouseX + 12, mouseY + 12);
        }
    }

    private void extractChromeOverlay(GuiGraphicsExtractor graphics) {
        graphics.outline(panelX, panelY, panelWidth, panelHeight, 0xFF414957);
        graphics.outline(canvasX, canvasY, canvasWidth, canvasHeight, 0xFF3A414D);
        graphics.outline(detailX, detailY, detailWidth, detailHeight, 0xFF3A414D);
        graphics.fill(detailX - 6, detailY, detailX - 5, detailY + detailHeight, 0xFF3A414D);
        graphics.horizontalLine(panelX + 12, panelX + panelWidth - 12, panelY + 23, 0xFF343B47);
    }

    @Override
    public void tick() {
        super.tick();
        long now = System.currentTimeMillis();
        updateFilterButtons();
        updateUnlockButton();
        if (pendingUnlockTarget != null) {
            if (isUnlocked(pendingUnlockTarget)) {
                pulseTarget = pendingUnlockTarget;
                pulseAt = now;
                playUnlockChime();
                pendingUnlockTarget = null;
                pendingUnlockAt = 0L;
            } else if (now - pendingUnlockAt >= 5_000L) {
                pendingUnlockTarget = null;
                pendingUnlockAt = 0L;
            }
        }
        if (closing && now - closingAt >= TRANSITION_DURATION_MS) minecraft.gui.setScreen(null);
    }

    private void extractCanvas(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.enableScissor(canvasX + 1, canvasY + 1, canvasX + canvasWidth - 1, canvasY + canvasHeight - 1);
        try {
            graphics.pose().pushMatrix();
            CanvasTransform transform = canvasTransform();
            graphics.pose().translate((float) transform.originX(), (float) transform.originY());
            graphics.pose().scale((float) transform.zoom(), (float) transform.zoom());
            extractGrid(graphics);
            extractConnections(graphics);
            hoveredNode = nodeAt(mouseX, mouseY);
            for (AdvancementNode node : nodes) extractNode(graphics, node, node == hoveredNode);
            graphics.pose().popMatrix();
        } finally {
            graphics.disableScissor();
        }
    }

    private void extractGrid(GuiGraphicsExtractor graphics) {
        double left = (canvasX - originX()) / zoom;
        double top = (canvasY - originY()) / zoom;
        double right = (canvasX + canvasWidth - originX()) / zoom;
        double bottom = (canvasY + canvasHeight - originY()) / zoom;
        int startX = (int) Math.floor(left / GRID_STEP) * GRID_STEP;
        int startY = (int) Math.floor(top / GRID_STEP) * GRID_STEP;
        for (int x = startX; x <= right; x += GRID_STEP) {
            graphics.fill(x, (int) top, x + 1, (int) bottom, 0xFF1A1E28);
        }
        for (int y = startY; y <= bottom; y += GRID_STEP) {
            graphics.fill((int) left, y, (int) right, y + 1, 0xFF1A1E28);
        }
    }

    private void extractConnections(GuiGraphicsExtractor graphics) {
        for (AdvancementNode node : nodes) drawConnectionFor(graphics, node, false);
        for (AdvancementNode node : nodes) drawConnectionFor(graphics, node, true);
    }

    private void drawConnectionFor(GuiGraphicsExtractor graphics, AdvancementNode node, boolean unlockedRoute) {
        AdvancementNode parent = node.parent();
        if (parent == null || !widgets.containsKey(parent) || isUnlocked(node.holder()) != unlockedRoute) return;
        AdvancementWidget from = widgets.get(parent);
        AdvancementWidget to = widgets.get(node);
        int fromSize = nodeSize(parent), toSize = nodeSize(node);
        int x1 = nodeX(parent) + fromSize / 2, y1 = nodeY(parent) + fromSize / 2;
        int x2 = nodeX(node) + toSize / 2, y2 = nodeY(node) + toSize / 2;
        drawConnector(graphics, x1, y1, x2, y2, 2, unlockedRoute ? GOLD : 0xFF515A68);

    }

    private void drawConnector(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int thickness, int color) {
        int midX = (x1 + x2) / 2;
        if (Math.abs(x2 - x1) >= Math.abs(y2 - y1)) {
            fillLine(g, x1, y1, midX, y1, thickness, color);
            fillLine(g, midX, y1, midX, y2, thickness, color);
            fillLine(g, midX, y2, x2, y2, thickness, color);
        } else {
            fillLine(g, x1, y1, x1, (y1 + y2) / 2, thickness, color);
            fillLine(g, x1, (y1 + y2) / 2, x2, (y1 + y2) / 2, thickness, color);
            fillLine(g, x2, (y1 + y2) / 2, x2, y2, thickness, color);
        }
    }

    private void fillLine(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int t, int color) {
        if (x1 == x2) g.fill(x1 - t / 2, Math.min(y1, y2), x1 + (t + 1) / 2, Math.max(y1, y2) + 1, color);
        else if (y1 == y2) g.fill(Math.min(x1, x2), y1 - t / 2, Math.max(x1, x2) + 1, y1 + (t + 1) / 2, color);
    }

    private void extractNode(GuiGraphicsExtractor g, AdvancementNode node, boolean hovered) {
        AdvancementWidget widget = widgets.get(node);
        if (widget == null) return;
        int x = nodeX(node), y = nodeY(node), size = nodeSize(node);
        boolean unlocked = isUnlocked(node.holder());
        boolean available = isAvailable(node);
        boolean selectedNode = selected != null && selected.equals(node.holder());
        boolean visible = isVisible(node.holder());
        int border = statusColor(node);
        long age = System.currentTimeMillis() - pulseAt;
        float pulse = pulseTarget != null && pulseTarget.equals(node.holder())
                && age >= 0L && age < NODE_FEEDBACK_DURATION_MS
                ? 1.0F - age / (float) NODE_FEEDBACK_DURATION_MS : 0.0F;
        float nodeScale = 1.0F + 0.10F * pulse;
        g.pose().pushMatrix();
        g.pose().translate(x + size / 2.0F, y + size / 2.0F);
        g.pose().scale(nodeScale, nodeScale);
        g.pose().translate(-(x + size / 2.0F), -(y + size / 2.0F));
        try {
            if (unlocked || available || selectedNode) {
                g.fill(x - 4, y - 4, x + size + 4, y + size + 4,
                        selectedNode ? 0x553E91A8 : unlocked ? 0x443D2C0B : 0x332A7187);
            }
            int inset = size == ROOT_SIZE ? 5 : 3;
            g.fill(x, y, x + size, y + size, NODE_BODY);
            g.fill(x + inset, y + 1, x + size - inset, y + size - 1, 0xFF29251E);
            g.fill(x + 1, y + inset, x + size - 1, y + size - inset, 0xFF29251E);
            g.outline(x, y, size, size, border);
            g.horizontalLine(x + inset, x + size - inset, y + 1, 0xFFB6A27A);
            g.horizontalLine(x + inset, x + size - inset, y + size - 2, 0xFF090A0D);
            g.fill(x + 1, y + 1, x + inset, y + inset, border);
            g.fill(x + size - inset, y + 1, x + size - 1, y + inset, border);
            g.fill(x + 1, y + size - inset, x + inset, y + size - 1, border);
            g.fill(x + size - inset, y + size - inset, x + size - 1, y + size - 1, border);

            ItemStack icon = node.holder().value().display().map(d -> d.icon().create()).orElse(ItemStack.EMPTY);
            if (!icon.isEmpty()) {
                int iconSize = 16;
                int iconX = x + (size - iconSize) / 2;
                int iconY = y + (size - iconSize) / 2;
                if (!visible) g.fill(iconX - 1, iconY - 1, iconX + 17, iconY + 17, 0x990D0F14);
                g.item(icon, iconX, iconY);
            }
            int level = romanLevel(node.holder().id().getPath());
            if (level > 0) {
                String roman = roman(level);
                g.fill(x + size - 10, y + size - 9, x + size - 1, y + size - 1, 0xE90D0F14);
                g.text(Minecraft.getInstance().font, Component.literal(roman),
                        x + size - 9, y + size - 8, GOLD, false);
            }
            if (isStructuralNode(node) || zoom >= 0.75F) {
                String label = node.holder().id().getPath().equals("talent_tree/root") ? "ROOT"
                        : node.holder().id().getPath().substring("talent_tree/".length()).replace('_', ' ').toUpperCase(Locale.ROOT);
                List<FormattedCharSequence> labelLines = Minecraft.getInstance().font.split(Component.literal(label), 76);
                int labelY = y + size + 3;
                for (FormattedCharSequence line : labelLines) {
                    g.centeredText(Minecraft.getInstance().font, line, x + size / 2, labelY, visible ? TEXT : MUTED);
                    labelY += 9;
                }
            }
            if (!visible) g.fill(x, y, x + size, y + size, 0x770D0F14);
            if (selectedNode || hovered) {
                int glow = Math.round(pulse * 150.0F);
                g.outline(x - 2, y - 2, size + 4, size + 4, selectedNode ? GOLD : 0xFFE9EDF5);
                g.outline(x - 3, y - 3, size + 6, size + 6,
                        selectedNode ? (glow << 24) | 0x00E5B84B : 0x6683D9F2);
            }
        } finally {
            g.pose().popMatrix();
        }
    }

    private int romanLevel(String path) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:riftvault_|wellspring_|oathstrike_)([1-7])$").matcher(path);
        if (!m.find()) return 0;
        return Integer.parseInt(m.group(1));
    }

    private String roman(int level) {
        return switch (level) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV";
            case 5 -> "V"; case 6 -> "VI"; case 7 -> "VII"; default -> "";
        };
    }

    private void extractZoomHud(GuiGraphicsExtractor g) {
        int y = canvasY + canvasHeight - 27;
        g.fill(canvasX + 7, y - 2, canvasX + 198, y + 22, 0xE90D0F14);
        g.outline(canvasX + 7, y - 2, 191, 24, 0xFF39424F);
        g.centeredText(Minecraft.getInstance().font, Component.literal(Math.round(zoom * 100) + "%"),
                canvasX + 164, y + 6, TEXT);
    }

    private void extractDetails(GuiGraphicsExtractor g) {
        Font f = Minecraft.getInstance().font;
        g.text(f, Component.translatable("gui.arcanevault.talents.details"), detailX + 12, detailY + 9, GOLD, false);
        g.horizontalLine(detailX + 10, detailX + detailWidth - 10, detailY + 25, 0xFF343B47);
        if (selected == null) {
            g.text(f, Component.translatable("gui.arcanevault.talents.no_selection"),
                    detailX + 12, detailY + 40, MUTED, false);
            if (unlockButton != null) unlockButton.active = false;
            return;
        }

        AdvancementNode selectedNode = nodes.stream().filter(n -> n.holder().equals(selected)).findFirst().orElse(null);
        if (selectedNode == null) return;

        ItemStack icon = selected.value().display().map(d -> d.icon().create()).orElse(ItemStack.EMPTY);
        if (!icon.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(detailX + 12, detailY + 32);
            g.pose().scale(2.0F, 2.0F);
            g.item(icon, 0, 0);
            g.pose().popMatrix();
        }

        Component title = selected.value().display().map(d -> d.title())
                .orElse(Component.translatable("gui.arcanevault.talents"));
        int titleX = detailX + 54;
        int titleWidth = Math.max(42, detailWidth - 66);
        int titleY = detailY + 33;
        List<FormattedCharSequence> titleLines = f.split(title, titleWidth);
        for (FormattedCharSequence line : titleLines) {
            g.text(f, line, titleX, titleY, TEXT, false);
            titleY += 10;
        }

        Component status = Component.translatable(statusKey(selectedNode));
        int pillWidth = Math.min(detailWidth - 24, f.width(status) + 14);
        int pillY = Math.max(detailY + 56, titleY + 2);
        g.fill(detailX + 12, pillY, detailX + 12 + pillWidth, pillY + 15, 0xFF202630);
        g.outline(detailX + 12, pillY, pillWidth, 15, statusColor(selectedNode));
        g.centeredText(f, status, detailX + 12 + pillWidth / 2, pillY + 4, statusColor(selectedNode));

        int dividerY = pillY + 22;
        g.horizontalLine(detailX + 10, detailX + detailWidth - 10, dividerY, 0xFF343B47);
        int contentTop = dividerY + 9;
        int barY = detailY + detailHeight - 50;
        int viewportHeight = Math.max(1, barY - contentTop - 9);

        List<Component> formatted = TalentNodeTooltipFormatter.formatPanelContent(selected, currentProgress(selected));
        ArrayList<Component> content = new ArrayList<>(formatted);
        Component description = descriptionFor(selected);
        if (content.size() >= 2) {
            content.set(1, description.copy().withStyle(ChatFormatting.GRAY));
        }
        ArrayList<FormattedCharSequence> lines = new ArrayList<>();
        ArrayList<Integer> lineColors = new ArrayList<>();
        int textWidth = Math.max(48, detailWidth - 26);
        for (int i = 0; i < content.size(); i++) {
            Component component = content.get(i);
            List<FormattedCharSequence> wrapped = f.split(component, textWidth);
            for (FormattedCharSequence line : wrapped) {
                lines.add(line);
                lineColors.add(i == 0 || i == 2 ? GOLD : (i == 1 ? MUTED : TEXT));
            }
        }

        detailContentHeight = lines.size() * 10;
        detailViewportHeight = viewportHeight;
        detailScroll = Math.max(0.0D,
                Math.min(Math.max(0, detailContentHeight - detailViewportHeight), detailScroll));
        g.enableScissor(detailX + 8, contentTop, detailX + detailWidth - 8, contentTop + detailViewportHeight);
        try {
            int lineY = contentTop - (int) detailScroll;
            for (int i = 0; i < lines.size(); i++) {
                g.text(f, lines.get(i), detailX + 12, lineY, lineColors.get(i), false);
                lineY += 10;
            }
        } finally {
            g.disableScissor();
        }

        int total = totalCriteria(selected);
        int done = completedCriteria(selected);
        int percent = progressPercent(selected);
        g.fill(detailX + 12, barY, detailX + detailWidth - 12, barY + 7, 0xFF090B10);
        int fillWidth = Math.max(0, (detailWidth - 24) * percent / 100);
        if (fillWidth > 0) g.fill(detailX + 12, barY, detailX + 12 + fillWidth, barY + 7, GOLD);
        g.centeredText(f, Component.translatable("gui.arcanevault.talents.progress_percent",
                percent, done, total), detailX + detailWidth / 2, barY + 9, TEXT);

        if (unlockButton != null) {
            boolean available = isAvailable(selectedNode);
            unlockButton.active = available && TalentUnlockClientActions.isManualUnlockNode(selected.id());
            unlockButton.setMessage(Component.translatable(isUnlocked(selected)
                    ? "gui.arcanevault.talents.unlocked_status"
                    : available && TalentUnlockClientActions.isManualUnlockNode(selected.id())
                        ? "gui.arcanevault.talents.unlock" : "gui.arcanevault.talents.progress_only"));
        }
    }

    private AdvancementProgress currentProgress(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getAdvancements().progress().get(holder);
    }

    private void updateUnlockButton() {
        if (unlockButton == null) return;
        AdvancementNode node = nodes.stream().filter(n -> n.holder().equals(selected)).findFirst().orElse(null);
        unlockButton.active = node != null && isAvailable(node)
                && TalentUnlockClientActions.isManualUnlockNode(selected.id());
    }

    private void requestSelectedUnlock() {
        if (selected == null || isUnlocked(selected)) return;
        playUiClick(1.0F);
        pendingUnlockTarget = selected;
        pendingUnlockAt = System.currentTimeMillis();
        TalentUnlockClientActions.request(selected);
        pulseTarget = selected;
        pulseAt = pendingUnlockAt;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (canvasContains(event.x(), event.y())) {
            // HUD widgets (zoom in/out and CENTER) own their clicks before canvas gestures.
            if (super.mouseClicked(event, doubleClick)) return true;
            if (event.button() == 0) {
                AdvancementNode hit = nodeAt(event.x(), event.y());
                if (hit != null) {
                    selected = hit.holder();
                    detailScroll = 0;
                    lockedShakeAt = 0L;
                    pulseTarget = selected;
                    pulseAt = System.currentTimeMillis();
                    if (isUnlocked(selected)) playUnlockChime();
                    else if (isAvailable(hit)) playUiClick(1.0F);
                    else { playLockedSound(); lockedShakeAt = System.currentTimeMillis(); }
                    updateUnlockButton();
                } else { dragging = true; dragButton = 0; }
                return true;
            }
            if (event.button() == 2) { dragging = true; dragButton = 2; return true; }
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) return true;
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging && event.button() == dragButton) {
            panX += dx;
            panY += dy;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == dragButton) { dragging = false; dragButton = -1; }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (detailContains(mouseX, mouseY)) {
            detailScroll = Math.max(0.0D, Math.min(Math.max(0, detailContentHeight - detailViewportHeight),
                    detailScroll - scrollY * 18.0D));
            return true;
        }
        if (canvasContains(mouseX, mouseY)) {
            boolean control = com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL)
                    || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RCONTROL);
            boolean shift = com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)
                    || com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_RSHIFT);
            if (control) zoomAt(scrollY > 0 ? 1.12F : 1.0F / 1.12F, mouseX, mouseY);
            else if (shift) panX += scrollY * 24.0D;
            else panY -= scrollY * 24.0D;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (closing) return;
        dragging = false;
        dragButton = -1;
        closing = true;
        closingAt = System.currentTimeMillis();
    }

    @Override
    public void removed() {
        super.removed();
        dragging = false;
        dragButton = -1;
        TalentNodeInfoPanel.clearSelection();
        TalentHoverTracker.clear();
    }
}
