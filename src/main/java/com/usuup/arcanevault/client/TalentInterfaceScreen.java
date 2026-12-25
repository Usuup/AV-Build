package com.usuup.arcanevault.client;

import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Standalone Talent Tree UI. Vanilla Advancement progress remains authoritative. */
public final class TalentInterfaceScreen extends Screen {
    private static final int BACKDROP = 0xFF0D0F14;
    private static final int PANEL = 0xFF171A21;
    private static final int CANVAS = 0xFF12141A;
    private static final int GOLD = 0xFFE5B84B;
    private static final int ICE = 0xFF83D9F2;
    private static final int SLATE = 0xFF647080;
    private static final int TEXT = 0xFFE8EAF0;
    private static final int MUTED = 0xFF929AA8;
    private static final int NODE_BUTTON_SIZE = 30;
    private static final int NODE_GAP = 10;
    private static final int NODE_ROW_STEP = NODE_BUTTON_SIZE + NODE_GAP;
    private static final int NODE_FILL = 0xFF1E1B16;
    private static final int NODE_HIGHLIGHT = 0xFFF4F4F4;
    private static final long TRANSITION_DURATION_MS = 200L;
    private static final long NODE_FEEDBACK_DURATION_MS = 220L;

    private final List<AdvancementNode> nodes = new ArrayList<>();
    private final Map<AdvancementNode, NodeIconButton> nodeButtons = new HashMap<>();

    private AdvancementHolder selected;
    private EditBox searchBox;
    private Button allFilter;
    private Button lockedFilter;
    private Button unlockedFilter;
    private Button unlockButton;
    private Filter filter = Filter.ALL;

    private int panelX, panelY, panelWidth, panelHeight;
    private int toolbarY, canvasX, canvasY, canvasWidth, canvasHeight;
    private int detailX, detailY, detailWidth, detailHeight;
    private int nodeColumns = 1;
    private int scrollRowOffset;
    private int detailContentHeight;
    private int detailViewportHeight;
    private double detailScroll;
    private long openedAt;
    private long pulseAt;
    private boolean closing;
    private long closingAt;
    private AdvancementHolder pulseTarget;
    private AdvancementHolder pendingUnlockTarget;
    private long pendingUnlockAt;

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

        int toolbarWidth = panelWidth - 28;
        int searchWidth = Math.max(64, Math.min(190, (toolbarWidth - 30) / 4));
        searchBox = new EditBox(font, canvasX, toolbarY, searchWidth, 20,
                Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setResponder(value -> {
            scrollRowOffset = 0;
            updateNodeButtons();
        });
        addRenderableWidget(searchBox);

        int pillGap = 4;
        int pillWidth = Math.max(44, Math.min(78,
                (toolbarWidth - searchWidth - pillGap * 3) / 3));
        int x = canvasX + searchWidth + 6;
        allFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.ALL))
                .bounds(x, toolbarY, pillWidth, 20).build());
        lockedFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.LOCKED))
                .bounds(x + pillWidth + pillGap, toolbarY, pillWidth, 20).build());
        unlockedFilter = addRenderableWidget(Button.builder(Component.empty(), b -> setFilter(Filter.UNLOCKED))
                .bounds(x + (pillWidth + pillGap) * 2, toolbarY, pillWidth, 20).build());

        unlockButton = addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.unlock"),
                b -> requestSelectedUnlock()).bounds(detailX + 10, detailY + detailHeight - 22,
                Math.max(64, detailWidth - 20), 18).build());

        createNodeButtons();
        updateFilterButtons();
        updateNodeButtons();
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

        int availableWidth = Math.max(NODE_BUTTON_SIZE, canvasWidth - 28);
        nodeColumns = Math.max(1,
                (availableWidth + NODE_GAP) / (NODE_BUTTON_SIZE + NODE_GAP));
    }

    private void rebuildTalentNodes() {
        nodes.clear();
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;

        for (AdvancementNode node : connection.getAdvancements().tree().nodes()) {
            AdvancementHolder holder = node.holder();
            if ("arcanevault".equals(holder.id().getNamespace())
                    && TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) {
                nodes.add(node);
            }
        }
        nodes.sort(Comparator.comparing(node -> node.holder().id().toString()));

        if (selected == null || nodes.stream().noneMatch(node -> node.holder().equals(selected))) {
            selected = nodes.stream().map(AdvancementNode::holder).findFirst().orElse(null);
        }
    }

    private void createNodeButtons() {
        nodeButtons.clear();
        for (AdvancementNode node : nodes) {
            NodeIconButton button = addRenderableWidget(new NodeIconButton(node));
            nodeButtons.put(node, button);
        }
    }

    private void selectNode(AdvancementNode node) {
        if (node == null) return;
        selected = node.holder();
        detailScroll = 0.0D;
        pulseTarget = selected;
        pulseAt = System.currentTimeMillis();
        playUiClick(1.0F);
        updateNodeButtons();
        updateUnlockButton();
    }

    private Component nodeTitle(AdvancementNode node) {
        return node.holder().value().display().map(display -> display.title())
                .orElse(Component.literal(node.holder().id().getPath().replace('_', ' ')));
    }

    /**
     * Small icon-only node control. It deliberately draws its own plate instead
     * of extracting the vanilla AbstractButton sprite.
     */
    private final class NodeIconButton extends AbstractButton {
        private final AdvancementNode node;
        private final ItemStack icon;

        private NodeIconButton(AdvancementNode node) {
            super(canvasX + 12, canvasY + 12, NODE_BUTTON_SIZE, NODE_BUTTON_SIZE, nodeTitle(node));
            this.node = node;
            this.icon = node.holder().value().display()
                    .map(display -> display.icon().create())
                    .orElse(ItemStack.EMPTY);
            refreshTooltip();
        }

        private void refreshTooltip() {
            Component title = nodeTitle(node);
            setMessage(title);
            setTooltip(Tooltip.create(Component.empty()
                    .append(title)
                    .append(Component.literal("\n"))
                    .append(Component.translatable(statusKey(node)))));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            selectNode(node);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int right = x + NODE_BUTTON_SIZE;
            int bottom = y + NODE_BUTTON_SIZE;
            int border = statusColor(node);

            graphics.fill(x, y, right, bottom, NODE_FILL);
            graphics.fill(x, y, right, y + 2, border);
            graphics.fill(x, bottom - 2, right, bottom, border);
            graphics.fill(x, y + 2, x + 2, bottom - 2, border);
            graphics.fill(right - 2, y + 2, right, bottom - 2, border);

            if (isHovered() || node.holder().equals(selected)) {
                graphics.outline(x + 2, y + 2, NODE_BUTTON_SIZE - 4,
                        NODE_BUTTON_SIZE - 4, NODE_HIGHLIGHT);
            }

            if (!icon.isEmpty()) {
                graphics.item(icon, x + 7, y + 7);
            }
        }
    }

    private void updateNodeButtons() {
        if (nodeButtons.isEmpty()) return;
        List<AdvancementNode> filtered = nodes.stream().filter(this::matchesFilter).toList();
        int rows = (filtered.size() + nodeColumns - 1) / nodeColumns;
        int visibleRows = Math.max(1, (canvasHeight - 24) / NODE_ROW_STEP);
        int maxScrollRows = Math.max(0, rows - visibleRows);
        scrollRowOffset = Math.max(0, Math.min(maxScrollRows, scrollRowOffset));

        Map<AdvancementNode, Integer> visibleIndices = new HashMap<>();
        for (int i = 0; i < filtered.size(); i++) visibleIndices.put(filtered.get(i), i);

        for (AdvancementNode node : nodes) {
            NodeIconButton button = nodeButtons.get(node);
            if (button == null) continue;
            Integer index = visibleIndices.get(node);
            if (index == null) {
                button.visible = false;
                button.active = false;
                continue;
            }

            int row = index / nodeColumns;
            int column = index % nodeColumns;
            int x = canvasX + 12 + column * (NODE_BUTTON_SIZE + NODE_GAP);
            int y = canvasY + 12 + (row - scrollRowOffset) * NODE_ROW_STEP;
            button.setX(x);
            button.setY(y);
            boolean inViewport = row >= scrollRowOffset && row < scrollRowOffset + visibleRows;
            button.visible = inViewport;
            button.active = inViewport;
            button.refreshTooltip();
        }
    }

    private boolean matchesFilter(AdvancementNode node) {
        boolean unlocked = isUnlocked(node.holder());
        boolean filterMatch = switch (filter) {
            case ALL -> true;
            case LOCKED -> !unlocked;
            case UNLOCKED -> unlocked;
        };
        if (!filterMatch) return false;

        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return true;
        AdvancementHolder holder = node.holder();
        String title = holder.value().display().map(display -> display.title().getString()).orElse("");
        String description = holder.value().display().map(display -> display.description().getString()).orElse("");
        return title.toLowerCase(Locale.ROOT).contains(query)
                || description.toLowerCase(Locale.ROOT).contains(query)
                || holder.id().toString().toLowerCase(Locale.ROOT).contains(query);
    }

    private boolean isUnlocked(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        AdvancementProgress progress = connection.getAdvancements().progress().get(holder);
        return progress != null && progress.isDone();
    }

    private AdvancementNode findNode(AdvancementHolder holder) {
        return nodes.stream().filter(node -> node.holder().equals(holder)).findFirst().orElse(null);
    }

    private Component parentTitle(AdvancementNode node) {
        if (node.parent() == null) return null;
        AdvancementHolder parent = node.parent().holder();
        return parent.value().display().map(display -> display.title())
                .orElse(Component.literal(parent.id().getPath().replace('_', ' ')));
    }

    private TalentUnlockClientActions.RequirementStatus requirementStatus(AdvancementNode node) {
        boolean parentUnlocked = node.parent() == null || isUnlocked(node.parent().holder());
        return TalentUnlockClientActions.evaluate(node.holder(), parentUnlocked, parentTitle(node));
    }

    private boolean isAvailable(AdvancementNode node) {
        if (isUnlocked(node.holder())) return false;
        if (TalentUnlockClientActions.isManualUnlockNode(node.holder().id())) {
            return requirementStatus(node).canUnlock();
        }
        AdvancementNode parent = node.parent();
        return parent == null || isUnlocked(parent.holder());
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
        scrollRowOffset = 0;
        updateFilterButtons();
        updateNodeButtons();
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
        if (TalentUnlockClientActions.isManualUnlockNode(holder.id())) {
            AdvancementNode node = findNode(holder);
            return node == null ? 0 : requirementStatus(node).completed();
        }
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return 0;
        AdvancementProgress progress = connection.getAdvancements().progress().get(holder);
        if (progress == null) return 0;
        int completed = 0;
        for (String key : holder.value().criteria().keySet()) {
            var criterion = progress.getCriterion(key);
            if (criterion != null && criterion.isDone()) completed++;
        }
        return completed;
    }

    private int totalCriteria(AdvancementHolder holder) {
        if (TalentUnlockClientActions.isManualUnlockNode(holder.id())) {
            AdvancementNode node = findNode(holder);
            return node == null ? 0 : requirementStatus(node).total();
        }
        return holder.value().criteria().size();
    }

    private int progressPercent(AdvancementHolder holder) {
        if (isUnlocked(holder)) return 100;
        int total = totalCriteria(holder);
        return total <= 0 ? 0 : Math.round(completedCriteria(holder) * 100.0F / total);
    }

    private AdvancementProgress currentProgress(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getAdvancements().progress().get(holder);
    }

    private void updateUnlockButton() {
        if (unlockButton == null) return;
        if (selected == null) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.translatable("gui.arcanevault.talents.progress_only"));
            return;
        }
        if (isUnlocked(selected)) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.translatable("gui.arcanevault.talents.unlocked_status"));
            return;
        }

        AdvancementNode node = findNode(selected);
        if (node == null || !TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.translatable("gui.arcanevault.talents.progress_only"));
            return;
        }

        TalentUnlockClientActions.RequirementStatus requirements = requirementStatus(node);
        boolean awaitingServer = pendingUnlockTarget != null;
        unlockButton.active = requirements.canUnlock() && !awaitingServer;
        unlockButton.setMessage(Component.translatable(awaitingServer
                ? "gui.arcanevault.talents.button_sending"
                : requirements.canUnlock() ? "gui.arcanevault.talents.unlock"
                : "gui.arcanevault.talents.button_missing"));
    }

    private void requestSelectedUnlock() {
        if (selected == null || pendingUnlockTarget != null || isUnlocked(selected)) return;
        AdvancementNode node = findNode(selected);
        if (node == null || !TalentUnlockClientActions.isManualUnlockNode(selected.id())
                || !requirementStatus(node).canUnlock()) return;
        if (!TalentUnlockClientActions.request(selected)) return;

        playUiClick(1.0F);
        pendingUnlockTarget = selected;
        pendingUnlockAt = System.currentTimeMillis();
        updateUnlockButton();
        updateNodeButtons();
    }

    private void playUiClick(float pitch) {
        if (minecraft.player != null) {
            minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.28F, pitch);
        }
    }

    private void playUnlockChime() {
        if (minecraft.player != null) {
            minecraft.player.playSound(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, 0.24F, 1.25F);
        }
    }

    private float transitionProgress(long now) {
        long start = closing ? closingAt : openedAt;
        return Math.max(0.0F, Math.min(1.0F, (now - start) / (float) TRANSITION_DURATION_MS));
    }

    private float easeOut(float progress) {
        float inverse = 1.0F - progress;
        return 1.0F - inverse * inverse * inverse;
    }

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
            graphics.text(Minecraft.getInstance().font, Component.translatable("gui.arcanevault.talents"),
                    panelX + 14, panelY + 8, GOLD, false);
            extractNodeViewport(graphics);
            extractDetails(graphics);
            extractNodeScrollbar(graphics);
            extractChromeOverlay(graphics);
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        } finally {
            popPanelTransition(graphics);
        }

        int overlayAlpha = closing ? Math.round(eased * 150.0F) : Math.round((1.0F - eased) * 120.0F);
        if (overlayAlpha > 0) graphics.fill(0, 0, width, height, (overlayAlpha << 24));
    }

    private void extractNodeViewport(GuiGraphicsExtractor graphics) {
        graphics.text(Minecraft.getInstance().font,
                Component.translatable("gui.arcanevault.talents.nodes", nodes.size()),
                canvasX + 10, canvasY + 4, MUTED, false);
        graphics.enableScissor(canvasX + 1, canvasY + 1,
                canvasX + canvasWidth - 1, canvasY + canvasHeight - 1);
        try {
            int lineTop = canvasY + 32;
            int lineBottom = canvasY + canvasHeight - 8;
            for (int y = lineTop; y < lineBottom; y += NODE_ROW_STEP) {
                graphics.horizontalLine(canvasX + 8, canvasX + canvasWidth - 8, y, 0xFF1A1E28);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    private void extractNodeScrollbar(GuiGraphicsExtractor graphics) {
        List<AdvancementNode> filtered = nodes.stream().filter(this::matchesFilter).toList();
        int rows = (filtered.size() + nodeColumns - 1) / nodeColumns;
        int visibleRows = Math.max(1, (canvasHeight - 24) / NODE_ROW_STEP);
        if (rows <= visibleRows) return;

        int trackX = canvasX + canvasWidth - 5;
        int trackTop = canvasY + 8;
        int trackHeight = Math.max(1, canvasHeight - 16);
        int thumbHeight = Math.max(12, trackHeight * visibleRows / rows);
        int travel = trackHeight - thumbHeight;
        int maxScrollRows = rows - visibleRows;
        int thumbY = trackTop + travel * scrollRowOffset / maxScrollRows;
        graphics.fill(trackX, trackTop, trackX + 2, trackTop + trackHeight, 0xAA000000);
        graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, 0xFFD0D4E0);
    }

    private void extractDetails(GuiGraphicsExtractor graphics) {
        Font f = Minecraft.getInstance().font;
        graphics.text(f, Component.translatable("gui.arcanevault.talents.details"),
                detailX + 12, detailY + 9, GOLD, false);
        graphics.horizontalLine(detailX + 10, detailX + detailWidth - 10, detailY + 25, 0xFF343B47);
        if (selected == null) {
            graphics.text(f, Component.translatable("gui.arcanevault.talents.no_selection"),
                    detailX + 12, detailY + 40, MUTED, false);
            return;
        }

        AdvancementNode selectedNode = nodes.stream().filter(node -> node.holder().equals(selected))
                .findFirst().orElse(null);
        if (selectedNode == null) return;

        ItemStack icon = selected.value().display().map(display -> display.icon().create())
                .orElse(ItemStack.EMPTY);
        if (!icon.isEmpty()) {
            graphics.pose().pushMatrix();
            graphics.pose().translate(detailX + 12, detailY + 32);
            graphics.pose().scale(2.0F, 2.0F);
            graphics.item(icon, 0, 0);
            graphics.pose().popMatrix();
        }

        Component title = selected.value().display().map(display -> display.title())
                .orElse(Component.translatable("gui.arcanevault.talents"));
        int titleX = detailX + 54;
        int titleWidth = Math.max(42, detailWidth - 66);
        int titleY = detailY + 33;
        List<FormattedCharSequence> titleLines = f.split(title, titleWidth);
        for (FormattedCharSequence line : titleLines) {
            graphics.text(f, line, titleX, titleY, TEXT, false);
            titleY += 10;
        }

        Component status = Component.translatable(statusKey(selectedNode));
        int pillWidth = Math.min(detailWidth - 24, f.width(status) + 14);
        int pillY = Math.max(detailY + 56, titleY + 2);
        graphics.fill(detailX + 12, pillY, detailX + 12 + pillWidth, pillY + 15, 0xFF202630);
        graphics.outline(detailX + 12, pillY, pillWidth, 15, statusColor(selectedNode));
        graphics.centeredText(f, status, detailX + 12 + pillWidth / 2, pillY + 4,
                statusColor(selectedNode));

        int dividerY = pillY + 22;
        graphics.horizontalLine(detailX + 10, detailX + detailWidth - 10, dividerY, 0xFF343B47);
        int contentTop = dividerY + 9;
        int barY = detailY + detailHeight - 50;
        int viewportHeight = Math.max(1, barY - contentTop - 9);

        List<Component> formatted = TalentNodeTooltipFormatter.formatPanelContent(selected,
                currentProgress(selected));
        ArrayList<Component> content = new ArrayList<>(formatted);
        Component description = selected.value().display().map(display -> display.description())
                .filter(value -> !value.getString().isBlank())
                .orElse(Component.translatable("gui.arcanevault.talents.description_unavailable"));
        if (content.size() >= 2) content.set(1, description.copy().withStyle(ChatFormatting.GRAY));
        if (TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
            if (content.size() > 3) content.subList(3, content.size()).clear();
            TalentUnlockClientActions.RequirementStatus requirements = requirementStatus(selectedNode);
            content.addAll(requirements.lines());
            content.add(Component.translatable(isUnlocked(selected)
                    ? "gui.arcanevault.talents.footer_unlocked"
                    : requirements.canUnlock() ? "gui.arcanevault.talents.footer_ready"
                    : "gui.arcanevault.talents.footer_locked"));
        }

        ArrayList<FormattedCharSequence> lines = new ArrayList<>();
        ArrayList<Integer> lineColors = new ArrayList<>();
        int textWidth = Math.max(48, detailWidth - 26);
        for (int i = 0; i < content.size(); i++) {
            for (FormattedCharSequence line : f.split(content.get(i), textWidth)) {
                lines.add(line);
                lineColors.add(i == 0 || i == 2 ? GOLD : (i == 1 ? MUTED : TEXT));
            }
        }

        detailContentHeight = lines.size() * 10;
        detailViewportHeight = viewportHeight;
        detailScroll = Math.max(0.0D,
                Math.min(Math.max(0, detailContentHeight - detailViewportHeight), detailScroll));
        graphics.enableScissor(detailX + 8, contentTop,
                detailX + detailWidth - 8, contentTop + detailViewportHeight);
        try {
            int lineY = contentTop - (int) detailScroll;
            for (int i = 0; i < lines.size(); i++) {
                graphics.text(f, lines.get(i), detailX + 12, lineY, lineColors.get(i), false);
                lineY += 10;
            }
        } finally {
            graphics.disableScissor();
        }

        int total = totalCriteria(selected);
        int done = completedCriteria(selected);
        int percent = progressPercent(selected);
        graphics.fill(detailX + 12, barY, detailX + detailWidth - 12, barY + 7, 0xFF090B10);
        int fillWidth = Math.max(0, (detailWidth - 24) * percent / 100);
        if (fillWidth > 0) graphics.fill(detailX + 12, barY, detailX + 12 + fillWidth, barY + 7, GOLD);
        graphics.centeredText(f, Component.translatable("gui.arcanevault.talents.progress_percent",
                percent, done, total), detailX + detailWidth / 2, barY + 9, TEXT);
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
        updateNodeButtons();
        updateUnlockButton();

        if (pendingUnlockTarget != null) {
            if (isUnlocked(pendingUnlockTarget)) {
                pulseTarget = pendingUnlockTarget;
                pulseAt = now;
                playUnlockChime();
                pendingUnlockTarget = null;
                pendingUnlockAt = 0L;
                updateNodeButtons();
                updateUnlockButton();
            } else if (now - pendingUnlockAt >= 5_000L) {
                pendingUnlockTarget = null;
                pendingUnlockAt = 0L;
                updateUnlockButton();
            }
        }

        if (closing && now - closingAt >= TRANSITION_DURATION_MS) {
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);

        if (mouseX >= canvasX && mouseX < canvasX + canvasWidth
                && mouseY >= canvasY && mouseY < canvasY + canvasHeight) {
            scrollRowOffset = Math.max(0, scrollRowOffset - (int) Math.signum(scrollY));
            updateNodeButtons();
            return true;
        }

        if (mouseX >= detailX && mouseX < detailX + detailWidth
                && mouseY >= detailY && mouseY < detailY + detailHeight) {
            detailScroll = Math.max(0.0D, Math.min(
                    Math.max(0, detailContentHeight - detailViewportHeight),
                    detailScroll - scrollY * 18.0D));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        if (closing) return;
        closing = true;
        closingAt = System.currentTimeMillis();
    }

    @Override
    public void removed() {
        super.removed();
        pendingUnlockTarget = null;
        pendingUnlockAt = 0L;
    }
}
