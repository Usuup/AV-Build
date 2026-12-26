package com.usuup.arcanevault.client;

import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import com.usuup.arcanevault.TalentNodeInfoPanelLayout;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Random;

/** Standalone Talent UI. Advancement progress and unlock authority remain vanilla/server-owned. */
public final class TalentInterfaceScreen extends Screen {
    private static final int BACKDROP = 0xA610131A;
    private static final int PANEL = 0xF0151820;
    private static final int CANVAS = 0xE6151820;
    private static final int CARD_FILL = 0xFF1B1E26;
    private static final int NODE_FILL = 0xFF1E1B16;
    private static final int BORDER = 0xFF3B4252;
    private static final int INNER_BORDER = 0xFF3B3120;
    private static final int DIVIDER = 0xFF7A6330;
    private static final int GOLD_DARK = 0xFF8C6D2E;
    private static final int GOLD = 0xFFE5B84B;
    private static final int TEXT = 0xFFE8EAF0;
    private static final int MUTED = 0xFF929AA8;
    private static final int STATUS_UNLOCKED = 0xFF4ADE80;
    private static final int STATUS_LOCKED = 0xFFF87171;
    private static final int STATUS_AVAILABLE = 0xFF60A5FA;
    private static final int NODE_BUTTON_SIZE = 26;
    private static final int NODE_GAP = 6;
    private static final int CARD_HEIGHT = 45;
    private static final int CARD_GAP = 6;
    private static final int VIEWPORT_INSET = 8;
    private static final Identifier PANEL_SPRITE = Identifier.withDefaultNamespace("popup/background");
    private static final Identifier CARD_SPRITE = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
    private static final long TRANSITION_DURATION_MS = 200L;

    private final List<AdvancementNode> nodes = new ArrayList<>();
    private final List<AdvancementNode> familyRoots = new ArrayList<>();
    private final List<TalentFamily> families = new ArrayList<>();
    private final Map<AdvancementNode, TalentFamily> familyByRoot = new HashMap<>();
    private final Map<AdvancementNode, NodeIconButton> nodeButtons = new HashMap<>();
    private final Map<AdvancementNode, List<TierPillButton>> tierButtons = new HashMap<>();
    private final List<MainTabButton> mainTabButtons = new ArrayList<>();
    private final List<SectionLayout> sectionLayouts = new ArrayList<>();

    private AdvancementHolder selected;
    private EditBox searchBox;
    private FilterButton allFilter;
    private FilterButton lockedFilter;
    private FilterButton unlockedFilter;
    private Button unlockButton;
    private Filter filter = Filter.ALL;
    private MainFilter mainFilter = MainFilter.ALL;

    private int panelX, panelY, panelWidth, panelHeight;
    private int canvasX, canvasY, canvasWidth, canvasHeight;
    private int detailX, detailY, detailWidth, detailHeight;
    private int toolbarY, viewportY, viewportHeight, cardWidth, contentHeight;
    private double targetScrollY;
    private double currentScrollY;
    private long lastScrollFrameNanos;
    private int detailContentHeight;
    private int detailViewportHeight;
    private double detailScroll;
    private long openedAt;
    private boolean closing;
    private long closingAt;
    private AdvancementHolder pendingUnlockTarget;
    private long pendingUnlockAt;
    private long rejectionStartedAt, successStartedAt;
    private AdvancementHolder rejectionTarget, successTarget;
    private double scrollVelocity;
    private long lastParticleFrameNanos;
    private final Random dustRandom = new Random();
    private final float[] dustX = new float[16], dustY = new float[16], dustSpeed = new float[16];
    private final float[] dustPhase = new float[16], dustAge = new float[16], dustLifetime = new float[16];
    private final int[] dustSize = new int[16];
    private static volatile Set<String> synchronizedUnlockedTalentIds = Set.of();

    private enum Filter { ALL, LOCKED, UNLOCKED }
    private enum MainFilter { ALL, SKILL, ABILITY, PASSIVE }
    private record TalentFamily(AdvancementNode root, AdvancementNode main, AdvancementNode sub,
                                String mainId, String title, List<AdvancementNode> tiers,
                                List<AdvancementNode> members) {}
    private record SectionLayout(AdvancementNode sub, int y) {}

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
        initializeDust();
        layout();
        rebuildTalentNodes();

        toolbarY = canvasY + 7;
        int toolbarInset = 8;
        int toolbarGap = 3;
        int toolbarWidth = Math.max(1, canvasWidth - toolbarInset * 2);
        int filterWidth = Math.min(78, Math.max(48, toolbarWidth / 5));
        int searchWidth = Math.max(1, toolbarWidth - filterWidth * 3 - toolbarGap * 3);
        searchBox = new EditBox(font, canvasX + toolbarInset, toolbarY, searchWidth, 20,
                Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.translatable("gui.arcanevault.talents.search"));
        searchBox.setResponder(value -> {
            resetNodeScroll();
            updateNodeButtons();
        });
        addRenderableWidget(searchBox);

        int filterX = canvasX + toolbarInset + searchWidth + toolbarGap;
        allFilter = addRenderableWidget(new FilterButton(filterX, toolbarY, filterWidth, Filter.ALL));
        lockedFilter = addRenderableWidget(new FilterButton(filterX + filterWidth + toolbarGap,
                toolbarY, filterWidth, Filter.LOCKED));
        unlockedFilter = addRenderableWidget(new FilterButton(filterX + (filterWidth + toolbarGap) * 2,
                toolbarY, filterWidth, Filter.UNLOCKED));

        int tabY = panelY + 34;
        int tabGap = 3;
        int tabWidth = Math.max(1, (canvasWidth - 16 - tabGap * 3) / 4);
        MainFilter[] tabs = MainFilter.values();
        for (int i = 0; i < tabs.length; i++) {
            MainTabButton button = addRenderableWidget(new MainTabButton(
                    canvasX + 8 + i * (tabWidth + tabGap), tabY, tabWidth, tabs[i]));
            mainTabButtons.add(button);
        }

        unlockButton = addRenderableWidget(Button.builder(Component.translatable("gui.arcanevault.talents.unlock"),
                b -> requestSelectedUnlock()).bounds(detailX + 10, detailY + detailHeight - 22,
                Math.max(64, detailWidth - 20), 18).build());

        createNodeButtons();
        updateFilterButtons();
        updateNodeButtons();
        updateUnlockButton();
    }

    private void layout() {
        panelWidth = Math.max(1, Math.round(width * 0.80F));
        panelHeight = Math.max(1, Math.round(height * 0.76F));
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;

        int innerX = panelX + 12;
        int innerWidth = panelWidth - 24;
        canvasWidth = Math.max(1, Math.round(innerWidth * 0.58F));
        detailWidth = Math.max(1, innerWidth - canvasWidth - 1);
        canvasX = innerX;
        canvasY = panelY + 58;
        canvasHeight = panelHeight - 70;
        detailX = canvasX + canvasWidth + 1;
        detailY = canvasY;
        detailHeight = canvasHeight;

        viewportY = canvasY + 34;
        viewportHeight = Math.max(1, canvasY + canvasHeight - VIEWPORT_INSET - viewportY);
        cardWidth = Math.max(90, (canvasWidth - 28) / 2);
    }

    private void rebuildTalentNodes() {
        nodes.clear();
        familyRoots.clear();
        families.clear();
        familyByRoot.clear();

        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;

        List<AdvancementNode> treeNodes = new ArrayList<>();
        for (AdvancementNode node : connection.getAdvancements().tree().nodes()) {
            AdvancementHolder holder = node.holder();
            if ("arcanevault".equals(holder.id().getNamespace())
                    && TalentNodeTooltipFormatter.isTalentNodePath(holder.id().getPath())) {
                treeNodes.add(node);
                if (pathDepth(holder) >= 4) nodes.add(node);
            }
        }
        treeNodes.sort(Comparator.comparing(node -> node.holder().id().toString()));
        nodes.sort(Comparator.comparing(node -> node.holder().id().toString()));

        Map<AdvancementNode, List<AdvancementNode>> children = new HashMap<>();
        for (AdvancementNode node : treeNodes) {
            if (node.parent() != null) {
                children.computeIfAbsent(node.parent(), ignored -> new ArrayList<>()).add(node);
            }
        }
        children.values().forEach(list -> list.sort(Comparator.comparing(
                node -> node.holder().id().toString())));

        List<AdvancementNode> subcategories = treeNodes.stream()
                .filter(node -> pathDepth(node.holder()) == 3)
                .sorted(Comparator.comparing(node -> node.holder().id().toString())).toList();
        for (AdvancementNode sub : subcategories) {
            AdvancementNode main = sub.parent();
            if (main == null) continue;
            List<AdvancementNode> direct = children.getOrDefault(sub, List.of());
            Set<String> processedNumericFamilies = new HashSet<>();

            for (AdvancementNode root : direct) {
                List<AdvancementNode> descendants = children.getOrDefault(root, List.of());
                if (!descendants.isEmpty()) {
                    addFamily(root, main, sub, descendants, combine(root, descendants));
                    continue;
                }

                String path = root.holder().id().getPath();
                String familyPath = path.replaceFirst("_\\d+$", "");
                if (!familyPath.equals(path)) {
                    if (!processedNumericFamilies.add(familyPath)) continue;
                    List<AdvancementNode> siblings = direct.stream()
                            .filter(candidate -> candidate.holder().id().getPath()
                                    .replaceFirst("_\\d+$", "").equals(familyPath))
                            .sorted(Comparator.comparingInt(candidate ->
                                    numericSuffix(candidate.holder().id().getPath()))).toList();
                    if (siblings.size() > 1) {
                        addFamily(siblings.get(0), main, sub, siblings, siblings);
                        continue;
                    }
                }
                addFamily(root, main, sub, List.of(), List.of(root));
            }
        }

        families.sort(Comparator
                .comparingInt((TalentFamily family) -> mainOrder(family.mainId()))
                .thenComparing(family -> family.sub().holder().id().getPath())
                .thenComparing(TalentFamily::title, String.CASE_INSENSITIVE_ORDER));
        if (selected == null || nodes.stream().noneMatch(node -> node.holder().equals(selected))) {
            selected = families.stream().map(family -> family.root().holder()).findFirst().orElse(null);
        }
    }

    private void addFamily(AdvancementNode root, AdvancementNode main, AdvancementNode sub,
                           List<AdvancementNode> tiers, List<AdvancementNode> members) {
        String title = nodeTitle(root).getString();
        if (tiers.size() > 1 && root == tiers.get(0)
                && root.parent() == sub) title = stripTierSuffix(title);
        TalentFamily family = new TalentFamily(root, main, sub,
                main.holder().id().getPath().substring("talent_tree/".length()),
                title, List.copyOf(tiers), List.copyOf(members));
        families.add(family);
        familyRoots.add(root);
        familyByRoot.put(root, family);
    }

    private List<AdvancementNode> combine(AdvancementNode root, List<AdvancementNode> descendants) {
        ArrayList<AdvancementNode> result = new ArrayList<>();
        result.add(root);
        result.addAll(descendants);
        return List.copyOf(result);
    }

    private int pathDepth(AdvancementHolder holder) {
        return holder.id().getPath().split("/").length;
    }

    private int numericSuffix(String path) {
        int underscore = path.lastIndexOf('_');
        if (underscore < 0) return Integer.MAX_VALUE;
        try {
            return Integer.parseInt(path.substring(underscore + 1));
        } catch (NumberFormatException ignored) {
            return Integer.MAX_VALUE;
        }
    }

    private int mainOrder(String mainId) {
        return switch (mainId) {
            case "skill" -> 0;
            case "ability" -> 1;
            case "passive" -> 2;
            default -> 3;
        };
    }

    private String stripTierSuffix(String title) {
        return title.replaceFirst("\\s+(?:I|II|III|IV|V|VI|VII|VIII|IX|X)$", "");
    }

    private void createNodeButtons() {
        nodeButtons.clear();
        tierButtons.clear();
        for (AdvancementNode node : familyRoots) {
            NodeIconButton button = addRenderableWidget(new NodeIconButton(node));
            nodeButtons.put(node, button);
            TalentFamily family = familyByRoot.get(node);
            if (!family.tiers().isEmpty()) {
                ArrayList<TierPillButton> pills = new ArrayList<>();
                int count = family.tiers().size();
                int pillWidth = Math.max(13, Math.min(20,
                        (cardWidth - 52 - (count - 1) * 2) / Math.max(1, count)));
                for (int i = 0; i < count; i++) {
                    pills.add(addRenderableWidget(new TierPillButton(
                            family, family.tiers().get(i), i, pillWidth)));
                }
                tierButtons.put(node, pills);
            }
        }
    }

    private void selectNode(AdvancementNode node) {
        if (node == null) return;
        selected = node.holder();
        detailScroll = 0.0D;
        playUiClick(1.0F);
        updateNodeButtons();
        updateUnlockButton();
    }

    private Component nodeTitle(AdvancementNode node) {
        return node.holder().value().display().map(display -> display.title())
                .orElse(Component.literal(node.holder().id().getPath().replace('_', ' ')));
    }

    private String tierLabel(int index) {
        return switch (index + 1) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV";
            case 5 -> "V"; case 6 -> "VI"; case 7 -> "VII";
            case 8 -> "VIII"; case 9 -> "IX"; case 10 -> "X";
            default -> Integer.toString(index + 1);
        };
    }

    private final class NodeIconButton extends AbstractButton {
        private final AdvancementNode node;
        private final TalentFamily family;
        private final ItemStack icon;

        private NodeIconButton(AdvancementNode node) {
            super(canvasX + 12, viewportY, cardWidth, CARD_HEIGHT, nodeTitle(node));
            this.node = node;
            this.family = familyByRoot.get(node);
            this.icon = family.root().holder().value().display()
                    .map(display -> display.icon().create()).orElse(ItemStack.EMPTY);
            refreshTooltip();
        }

        private void refreshTooltip() {
            Component title = Component.literal(family.title());
            Component status = Component.translatable(familyStatusKey(family))
                    .withStyle(style -> style.withColor(familyStatusColor(family)));
            setMessage(title);
            setTooltip(Tooltip.create(Component.empty()
                    .append(title)
                    .append(Component.literal("\n"))
                    .append(status)));
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return active && TalentNodeInfoPanelLayout.containsIntersection(
                    getX(), getY(), getWidth(), getHeight(),
                    canvasX + 1, viewportY, canvasWidth - 2, viewportHeight, mouseX, mouseY);
        }

        @Override
        protected void extractTooltipForNextRenderPass(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            if (isMouseOver(mouseX, mouseY)) super.extractTooltipForNextRenderPass(graphics, mouseX, mouseY);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            selectNode(family.root());
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            graphics.enableScissor(canvasX + 1, viewportY, canvasX + canvasWidth - 1,
                    viewportY + viewportHeight);
            try {
                int cardX = getX() + rejectionOffset(family);
                int cardY = getY();
                int right = cardX + cardWidth;
                int bottom = cardY + CARD_HEIGHT;
                boolean selectedFamily = family.members().stream().anyMatch(member -> member.holder().equals(selected));
                int border = selectedFamily ? (familyStatusColor(family) == STATUS_LOCKED ? STATUS_LOCKED : STATUS_AVAILABLE) : familyStatusColor(family);
                if (isRejectionActive(family)) border = STATUS_LOCKED;
                if (isSuccessActive(family)) border = STATUS_UNLOCKED;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CARD_SPRITE,
                        cardX, cardY, cardWidth, CARD_HEIGHT);
                graphics.fill(cardX, cardY, right, bottom, CARD_FILL);
                graphics.outline(cardX, cardY, cardWidth, CARD_HEIGHT, BORDER);
                graphics.fill(cardX, cardY, right, cardY + 1, border);
                graphics.fill(cardX, bottom - 1, right, bottom, border);
                graphics.fill(cardX, cardY, cardX + 1, bottom, border);
                graphics.fill(right - 1, cardY, right, bottom, border);
                drawCardCornerAccents(graphics, cardX, cardY, cardWidth, CARD_HEIGHT, border);

                if (isMouseOver(mouseX, mouseY) || family.members().stream()
                        .anyMatch(member -> member.holder().equals(selected))) {
                    graphics.outline(cardX + 2, cardY + 2, cardWidth - 4, CARD_HEIGHT - 4, border);
                }

                int x = cardX + 7;
                int y = cardY + 9;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE,
                        x, y, NODE_BUTTON_SIZE, NODE_BUTTON_SIZE);
                graphics.fill(x + 1, y + 1, x + NODE_BUTTON_SIZE - 1, y + NODE_BUTTON_SIZE - 1,
                        NODE_FILL);
                graphics.outline(x, y, NODE_BUTTON_SIZE, NODE_BUTTON_SIZE, border);
                graphics.outline(x + 2, y + 2, NODE_BUTTON_SIZE - 4, NODE_BUTTON_SIZE - 4, border);
                drawCardCornerAccents(graphics, x, y, NODE_BUTTON_SIZE, NODE_BUTTON_SIZE, border);
                if (!icon.isEmpty()) graphics.item(icon, x + 5, y + 5);

                Font f = Minecraft.getInstance().font;
                int textX = cardX + 40;
                int pillSpace = family.tiers().isEmpty() ? 0 : Math.min(cardWidth - 48, family.tiers().size() * 20 + 8);
                int textWidth = Math.max(1, cardWidth - 48 - pillSpace);
                graphics.text(f, Component.literal(ellipsize(family.title(), f, textWidth)), textX, cardY + 5, GOLD, false);
                graphics.text(f, Component.literal(ellipsize(nodeSummary(family.root()), f, Math.max(1, cardWidth - 48))),
                        textX, cardY + 18, MUTED, false);
                Component status = Component.translatable(familyStatusKey(family));
                int statusWidth = Math.min(Math.max(34, f.width(status) + 8), Math.max(34, cardWidth - 50));
                int statusX = cardX + cardWidth - statusWidth - 5, statusY = cardY + 31;
                graphics.fill(statusX, statusY, statusX + statusWidth, statusY + 11, 0xD0202630);
                graphics.outline(statusX, statusY, statusWidth, 11, border);
                drawScaledCenteredText(graphics, status, statusX + statusWidth / 2, statusY + 2,
                        Math.max(1, statusWidth - 3), border);
            } finally {
                graphics.disableScissor();
            }
        }
    }

    private final class TierPillButton extends AbstractButton {
        private final TalentFamily family;
        private final AdvancementNode tier;
        private final String label;
        private final int pillWidth;

        private TierPillButton(TalentFamily family, AdvancementNode tier, int index, int pillWidth) {
            super(canvasX + 54, viewportY + 39, pillWidth, 15, Component.literal("[" + tierLabel(index) + "]"));
            this.family = family;
            this.tier = tier;
            this.label = "[" + tierLabel(index) + "]";
            this.pillWidth = pillWidth;
            setTooltip(Tooltip.create(nodeTitle(tier).copy().append(Component.literal("\n"))
                    .append(Component.translatable(statusKey(tier))
                            .withStyle(style -> style.withColor(statusColor(tier))))));
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            return active && TalentNodeInfoPanelLayout.containsIntersection(
                    getX(), getY(), getWidth(), getHeight(),
                    canvasX + 1, viewportY, canvasWidth - 2, viewportHeight, mouseX, mouseY);
        }

        @Override
        protected void extractTooltipForNextRenderPass(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
            if (isMouseOver(mouseX, mouseY)) super.extractTooltipForNextRenderPass(graphics, mouseX, mouseY);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            selectNode(tier);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = getX();
            int y = getY();
            int color = statusColor(tier);
            graphics.enableScissor(canvasX + 1, viewportY, canvasX + canvasWidth - 1,
                    viewportY + viewportHeight);
            try {
                graphics.fill(x, y, x + pillWidth, 13, 0xFF10141D);
                graphics.outline(x, y, pillWidth, 13, color);
                graphics.fill(x + 2, y + 2, x + 5, y + 3, color);
                if (tier.holder().equals(selected)) {
                    graphics.outline(x - 1, y - 1, pillWidth + 2, 15, GOLD);
                    graphics.fill(x + 1, y + 1, x + pillWidth - 1, y + 2, 0xFFFFE7A3);
                }
                drawScaledCenteredText(graphics, Component.literal(label), x + pillWidth / 2,
                        y + 3, Math.max(1, pillWidth - 3), TEXT);
            } finally {
                graphics.disableScissor();
            }
        }
    }

    private final class FilterButton extends AbstractButton {
        private final Filter target;

        private FilterButton(int x, int y, int width, Filter target) {
            super(x, y, width, 20, Component.empty());
            this.target = target;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            setFilter(target);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean active = filter == target;
            int x = getX();
            int y = getY();
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    isHovered() ? Identifier.withDefaultNamespace("widget/button_highlighted") : CARD_SPRITE,
                    x, y, width, height);
            int color = target == Filter.ALL ? GOLD : target == Filter.LOCKED ? STATUS_LOCKED : STATUS_UNLOCKED;
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, active ? 0xFF2B2518 : 0xFF151922);
            graphics.outline(x, y, width, height, color);
            drawScaledCenteredText(graphics, getMessage(), x + width / 2, y + 6, Math.max(1, width - 4), active ? TEXT : color);
            if (active) graphics.fill(x + 2, y + height - 2, x + width - 2, y + height, GOLD);
        }
    }

    private final class MainTabButton extends AbstractButton {
        private final MainFilter tab;

        private MainTabButton(int x, int y, int width, MainFilter tab) {
            super(x, y, width, 20, Component.literal(tab.name()));
            this.tab = tab;
        }

        @Override
        public void onPress(InputWithModifiers input) {
            setMainFilter(tab);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean active = mainFilter == tab;
            int x = getX();
            int y = getY();
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    active ? Identifier.withDefaultNamespace("widget/button_highlighted") : CARD_SPRITE,
                    x, y, width, height);
            graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, active ? 0xFF2B2518 : 0xFF151922);
            graphics.outline(x, y, width, height, active ? GOLD : BORDER);
            drawScaledCenteredText(graphics, getMessage(), x + width / 2, y + 6, Math.max(1, width - 4), active ? TEXT : MUTED);
            if (active) graphics.fill(x + 2, y + height - 2, x + width - 2, y + height, GOLD);
        }
    }

    private void updateNodeButtons() {
        if (nodeButtons.isEmpty()) return;
        sectionLayouts.clear();
        Map<String, List<TalentFamily>> bySubcategory = new LinkedHashMap<>();
        for (TalentFamily family : families) {
            if (!matchesMainFilter(family) || !matchesFamilyFilter(family) || !matchesFamilySearch(family)) continue;
            bySubcategory.computeIfAbsent(family.sub().holder().id().getPath(), ignored -> new ArrayList<>())
                    .add(family);
        }

        int cursor = 0;
        for (Map.Entry<String, List<TalentFamily>> entry : bySubcategory.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            sectionLayouts.add(new SectionLayout(entry.getValue().get(0).sub(), cursor));
            cursor += 20;
            int rows = (entry.getValue().size() + 1) / 2;
            cursor += rows * (CARD_HEIGHT + CARD_GAP) + 10;
        }
        contentHeight = cursor;
        double maxScroll = Math.max(0, contentHeight - viewportHeight);
        targetScrollY = Math.max(0.0D, Math.min(maxScroll, targetScrollY));
        currentScrollY = Math.max(-2.5D, Math.min(maxScroll + 2.5D, currentScrollY));

        int sectionTop = 0;
        Map<AdvancementNode, int[]> cardPositions = new HashMap<>();
        for (List<TalentFamily> section : bySubcategory.values()) {
            if (section.isEmpty()) continue;
            sectionTop += 20;
            for (int i = 0; i < section.size(); i++) {
                int row = i / 2;
                int column = i % 2;
                int x = canvasX + 8 + column * (cardWidth + CARD_GAP);
                int y = viewportY + sectionTop + row * (CARD_HEIGHT + CARD_GAP) - (int) Math.round(currentScrollY);
                cardPositions.put(section.get(i).root(), new int[]{x, y});
            }
            sectionTop += ((section.size() + 1) / 2) * (CARD_HEIGHT + CARD_GAP) + 10;
        }

        for (AdvancementNode root : familyRoots) {
            NodeIconButton card = nodeButtons.get(root);
            int[] position = cardPositions.get(root);
            if (position == null) {
                card.visible = false;
                card.active = false;
                for (TierPillButton pill : tierButtons.getOrDefault(root, List.of())) {
                    pill.visible = false;
                    pill.active = false;
                }
                continue;
            }

            card.setX(position[0]);
            card.setY(position[1]);
            boolean intersectsViewport = position[1] + CARD_HEIGHT > viewportY
                    && position[1] < viewportY + viewportHeight;
            card.visible = intersectsViewport;
            card.active = intersectsViewport;
            card.refreshTooltip();

            List<TierPillButton> pills = tierButtons.getOrDefault(root, List.of());
            int pillWidth = pills.isEmpty() ? 0 : pills.get(0).pillWidth;
            int pillX = position[0] + cardWidth - (pills.size() * (pillWidth + 2)) - 5;
            int pillY = position[1] + 4;
            for (TierPillButton pill : pills) {
                pill.setX(pillX);
                pill.setY(pillY);
                pillX += pill.pillWidth + 3;
                pill.visible = intersectsViewport;
                pill.active = intersectsViewport;
            }
        }
    }

    private boolean matchesMainFilter(TalentFamily family) {
        return mainFilter == MainFilter.ALL || family.mainId().equalsIgnoreCase(mainFilter.name());
    }

    private boolean matchesFamilyFilter(TalentFamily family) {
        boolean unlocked = family.members().stream().anyMatch(member -> isUnlocked(member.holder()));
        return switch (filter) {
            case ALL -> true;
            case LOCKED -> !unlocked;
            case UNLOCKED -> unlocked;
        };
    }

    private boolean matchesFamilySearch(TalentFamily family) {
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return true;
        if (family.title().toLowerCase(Locale.ROOT).contains(query)) return true;
        return family.members().stream().anyMatch(node -> {
            String title = nodeTitle(node).getString().toLowerCase(Locale.ROOT);
            String description = node.holder().value().display()
                    .map(display -> display.description().getString()).orElse("").toLowerCase(Locale.ROOT);
            String id = node.holder().id().toString().toLowerCase(Locale.ROOT);
            return title.contains(query) || description.contains(query) || id.contains(query);
        });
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
        resetNodeScroll();
        updateFilterButtons();
        updateNodeButtons();
    }

    private void setMainFilter(MainFilter next) {
        playUiClick(1.0F);
        mainFilter = next;
        resetNodeScroll();
        updateNodeButtons();
    }

    private void updateFilterButtons() {
        if (allFilter == null) return;
        allFilter.setMessage(Component.translatable("gui.arcanevault.talents.all_count", count(Filter.ALL)));
        lockedFilter.setMessage(Component.translatable("gui.arcanevault.talents.locked_count", count(Filter.LOCKED)));
        unlockedFilter.setMessage(Component.translatable("gui.arcanevault.talents.unlocked_count", count(Filter.UNLOCKED)));
    }

    private boolean isUnlocked(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return false;
        AdvancementProgress progress = connection.getAdvancements().progress().get(holder);
        return synchronizedUnlockedTalentIds.contains(holder.id().toString()) || (progress != null && progress.isDone());
    }

    private AdvancementNode findNode(AdvancementHolder holder) {
        return nodes.stream().filter(node -> node.holder().equals(holder)).findFirst().orElse(null);
    }

    private boolean isStructuralCategory(AdvancementNode node) {
        return node != null && TalentNodeTooltipFormatter.isStructuralCategoryPath(
                node.holder().id().getPath());
    }

    private Component parentTitle(AdvancementNode node) {
        if (node.parent() == null || isStructuralCategory(node.parent())) return null;
        AdvancementHolder parent = node.parent().holder();
        return parent.value().display().map(display -> display.title())
                .orElse(Component.literal(parent.id().getPath().replace('_', ' ')));
    }

    private TalentUnlockClientActions.RequirementStatus requirementStatus(AdvancementNode node) {
        boolean parentUnlocked = node.parent() == null || isStructuralCategory(node.parent())
                || isUnlocked(node.parent().holder());
        return TalentUnlockClientActions.evaluate(node.holder(), parentUnlocked, parentTitle(node));
    }

    private boolean isAvailable(AdvancementNode node) {
        if (isUnlocked(node.holder())) return false;
        if (TalentUnlockClientActions.isManualUnlockNode(node.holder().id())) {
            return requirementStatus(node).canUnlock();
        }
        AdvancementNode parent = node.parent();
        return parent == null || isStructuralCategory(parent) || isUnlocked(parent.holder());
    }

    private String statusKey(AdvancementNode node) {
        if (isUnlocked(node.holder())) return "gui.arcanevault.talents.status_unlocked";
        if (isAvailable(node)) return "gui.arcanevault.talents.status_available";
        return "gui.arcanevault.talents.status_locked";
    }

    private int statusColor(AdvancementNode node) {
        if (isUnlocked(node.holder())) return STATUS_UNLOCKED;
        if (isAvailable(node)) return STATUS_AVAILABLE;
        return STATUS_LOCKED;
    }

    private String familyStatusKey(TalentFamily family) {
        if (family.members().stream().anyMatch(member -> isUnlocked(member.holder()))) {
            return "gui.arcanevault.talents.status_unlocked";
        }
        if (family.members().stream().anyMatch(this::isAvailable)) {
            return "gui.arcanevault.talents.status_available";
        }
        return "gui.arcanevault.talents.status_locked";
    }

    private int familyStatusColor(TalentFamily family) {
        if (family.members().stream().anyMatch(member -> isUnlocked(member.holder()))) return STATUS_UNLOCKED;
        if (family.members().stream().anyMatch(this::isAvailable)) return STATUS_AVAILABLE;
        return STATUS_LOCKED;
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
        if (total <= 0) return isUnlocked(holder) ? 100 : 0;
        return Math.max(0, Math.min(100, Math.round(completedCriteria(holder) * 100.0F / total)));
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
        unlockButton.active = !awaitingServer;
        unlockButton.setMessage(Component.translatable(awaitingServer
                ? "gui.arcanevault.talents.button_sending"
                : requirements.canUnlock() ? "gui.arcanevault.talents.unlock"
                : "gui.arcanevault.talents.button_missing"));
    }

    private void requestSelectedUnlock() {
        if (selected == null || pendingUnlockTarget != null || isUnlocked(selected)) return;
        AdvancementNode node = findNode(selected);
        if (node == null || !TalentUnlockClientActions.isManualUnlockNode(selected.id())) return;
        if (!requirementStatus(node).canUnlock()) { triggerRejectedUnlock(); return; }
        if (!TalentUnlockClientActions.request(selected)) { triggerRejectedUnlock(); return; }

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
        int px = Math.round((mouseX / (float) Math.max(1, width) - 0.5F) * 5.0F);
        int py = Math.round((mouseY / (float) Math.max(1, height) - 0.5F) * 5.0F);
        for (int i = 0; i < 4; i++) {
            int inset = i * 18, shade = (0x12 + i * 7) << 24;
            graphics.fill(inset, inset, width - inset, inset + 1, shade);
            graphics.fill(inset, height - inset - 1, width - inset, height - inset, shade);
            graphics.fill(inset, inset, inset + 1, height - inset, shade);
            graphics.fill(width - inset - 1, inset, width - inset, height - inset, shade);
        }
        for (int x = Math.floorMod(px, 28); x < width; x += 28) graphics.fill(x, 0, x + 1, height, 0x18E5B84B);
        for (int y = Math.floorMod(py, 28); y < height; y += 28) graphics.fill(0, y, width, y + 1, 0x18E5B84B);
        advanceAndDrawDust(graphics, mouseX);
        pushPanelTransition(graphics, System.currentTimeMillis());
        try {
            graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL);
            graphics.outline(panelX, panelY, panelWidth, panelHeight, 0xFFC9A145);
            graphics.outline(panelX + 2, panelY + 2, panelWidth - 4, panelHeight - 4, INNER_BORDER);
            graphics.fill(canvasX, canvasY, canvasX + canvasWidth, canvasY + canvasHeight, CANVAS);
            graphics.fill(detailX, detailY, detailX + detailWidth, detailY + detailHeight, PANEL);
            graphics.fill(detailX - 1, detailY, detailX, detailY + detailHeight, DIVIDER);
        } finally { popPanelTransition(graphics); }
    }
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        advanceSmoothScroll();
        long now = System.currentTimeMillis();
        float eased = easeOut(transitionProgress(now));
        pushPanelTransition(graphics, now);
        try {
            Font f = Minecraft.getInstance().font;
            Component title = Component.literal("TALENTS");
            int titleX = panelX + 30, titleY = panelY + 12;
            drawStar(graphics, panelX + 17, titleY + 3, GOLD); graphics.text(f, title, titleX, titleY, GOLD, false);
            Component nodeCount = Component.translatable("gui.arcanevault.talents.nodes", nodes.size());
            int countX = detailX + detailWidth - f.width(nodeCount) - 12;
            graphics.text(f, nodeCount, countX, titleY, 0xFFD1D5DB, false);
            graphics.fill(panelX + 10, panelY + 27, panelX + panelWidth - 10, panelY + 28, INNER_BORDER);

            extractNodeViewport(graphics);
            extractDetails(graphics);
            extractNodeScrollbar(graphics);
            super.extractRenderState(graphics, mouseX, mouseY, partialTick);
            extractChromeOverlay(graphics);
        } finally {
            popPanelTransition(graphics);
        }

        int overlayAlpha = closing ? Math.round(eased * 150.0F) : Math.round((1.0F - eased) * 120.0F);
        if (overlayAlpha > 0) graphics.fill(0, 0, width, height, (overlayAlpha << 24));
    }

    private void extractNodeViewport(GuiGraphicsExtractor graphics) {
        Font f = Minecraft.getInstance().font;
        graphics.enableScissor(canvasX + 1, viewportY, canvasX + canvasWidth - 1, viewportY + viewportHeight);
        try {
            for (SectionLayout section : sectionLayouts) {
                int y = viewportY + section.y() - (int) Math.round(currentScrollY);
                if (y >= viewportY - 18 && y < viewportY + viewportHeight) {
                    Component label = nodeTitle(section.sub());
                    graphics.text(f, label, canvasX + 10, y + 3, GOLD_DARK, false);
                    graphics.horizontalLine(canvasX + 10 + f.width(label) + 8, canvasX + canvasWidth - 10, y + 8, BORDER);
                }
            }
        } finally { graphics.disableScissor(); }
    }
    private void extractNodeScrollbar(GuiGraphicsExtractor graphics) {
        if (contentHeight <= viewportHeight) return;
        int trackX = canvasX + canvasWidth - 5;
        int trackTop = viewportY;
        int trackHeight = Math.max(1, viewportHeight);
        int thumbHeight = Math.max(14, trackHeight * viewportHeight / Math.max(1, contentHeight));
        int travel = trackHeight - thumbHeight;
        int maxScroll = Math.max(1, contentHeight - viewportHeight);
        int thumbY = trackTop + (int) Math.round(travel * currentScrollY / maxScroll);
        graphics.fill(trackX, trackTop, trackX + 2, trackTop + trackHeight, 0xAA000000);
        graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbHeight, GOLD_DARK);
    }

    private void extractDetails(GuiGraphicsExtractor graphics) {
        Font f = Minecraft.getInstance().font;
        AdvancementNode selectedNode = selected == null ? null : findNode(selected);
        int detailsColor = GOLD;
        graphics.text(f, Component.translatable("gui.arcanevault.talents.details"),
                detailX + 24, detailY + 9, detailsColor, false);
        graphics.horizontalLine(detailX + 20, detailX + detailWidth - 10, detailY + 25, GOLD_DARK);
        if (selected == null) {
            graphics.text(f, Component.translatable("gui.arcanevault.talents.no_selection"),
                    detailX + 12, detailY + 40, MUTED, false);
            return;
        }

        if (selectedNode == null) return;

        ItemStack icon = selected.value().display().map(display -> display.icon().create())
                .orElse(ItemStack.EMPTY);
        int iconX = detailX + 12;
        int iconY = detailY + 34;
        int iconSize = 36;
        int statusTint = statusColor(selectedNode);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE, iconX, iconY, iconSize, iconSize);
        graphics.fill(iconX + 1, iconY + 1, iconX + iconSize - 1, iconY + iconSize - 1, NODE_FILL);
        graphics.outline(iconX, iconY, iconSize, iconSize, statusTint);
        graphics.outline(iconX + 1, iconY + 1, iconSize - 2, iconSize - 2, statusTint);
        drawCardCornerAccents(graphics, iconX, iconY, iconSize, iconSize, statusTint);
        if (!icon.isEmpty()) graphics.item(icon, iconX + 10, iconY + 10);

        Component title = nodeTitle(selectedNode);
        Component status = Component.translatable(statusKey(selectedNode));
        int pillWidth = Math.min(Math.max(54, f.width(status) + 14), Math.max(54, detailWidth - 70));
        int titleX = detailX + 54;
        int titleY = detailY + 36;
        int titleWidth = Math.max(24, detailWidth - 70);
        List<FormattedCharSequence> titleLines = f.split(title, titleWidth);
        for (int i = 0; i < Math.min(2, titleLines.size()); i++) {
            graphics.text(f, titleLines.get(i), titleX, titleY + i * 10, TEXT, false);
        }
        int pillX = detailX + detailWidth - pillWidth - 12;
        int pillY = detailY + 7;
        graphics.fill(pillX, pillY, pillX + pillWidth, pillY + 15, 0xFF202630);
        graphics.outline(pillX, pillY, pillWidth, 15, statusColor(selectedNode));
        graphics.centeredText(f, status, pillX + pillWidth / 2, pillY + 4, statusColor(selectedNode));

        int dividerY = detailY + 78;
        graphics.horizontalLine(detailX + 10, detailX + detailWidth - 10, dividerY, GOLD_DARK);
        int contentTop = dividerY + 9;
        int barY = detailY + detailHeight - 50;
        int textViewportHeight = Math.max(1, barY - contentTop - 9);

        List<Component> formatted = TalentNodeTooltipFormatter.formatPanelContent(selected,
                currentProgress(selected));
        ArrayList<Component> content = new ArrayList<>(formatted);
        content.add(0, Component.literal("TYPE: " + nodeType(selectedNode)).withStyle(net.minecraft.ChatFormatting.GOLD));
        Component description = selected.value().display().map(display -> display.description())
                .filter(value -> !value.getString().isBlank())
                .orElse(Component.translatable("gui.arcanevault.talents.description_unavailable"));
        if (content.size() >= 3) content.set(2, TalentNodeTooltipFormatter.highlightDescription(description));
        if (TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
            if (content.size() > 4) content.subList(4, content.size()).clear();
            TalentUnlockClientActions.RequirementStatus requirements = requirementStatus(selectedNode);
            content.addAll(requirements.lines());
            content.add(Component.translatable(isUnlocked(selected)
                    ? "gui.arcanevault.talents.footer_unlocked"
                    : requirements.canUnlock() ? "gui.arcanevault.talents.footer_ready"
                    : "gui.arcanevault.talents.footer_locked"));
        }

        ArrayList<FormattedCharSequence> lines = new ArrayList<>();
        ArrayList<Integer> lineColors = new ArrayList<>();
        ArrayList<Boolean> paragraphEnds = new ArrayList<>();
        for (int i = 0; i < content.size(); i++) {
            List<FormattedCharSequence> wrapped = f.split(content.get(i), Math.max(48, detailWidth - 40));
            for (int j = 0; j < wrapped.size(); j++) {
                lines.add(wrapped.get(j)); lineColors.add(i == 0 || i == 1 || i == 3 ? GOLD : (i == 2 ? MUTED : TEXT));
                paragraphEnds.add(j == wrapped.size() - 1);
            }
        }

        detailContentHeight = lines.size() * 10;
        detailViewportHeight = textViewportHeight;
        detailScroll = Math.max(0.0D,
                Math.min(Math.max(0, detailContentHeight - detailViewportHeight), detailScroll));
        graphics.enableScissor(detailX + 8, contentTop,
                detailX + detailWidth - 8, contentTop + detailViewportHeight);
        try {
            int lineY = contentTop - (int) detailScroll;
            for (int i = 0; i < lines.size(); i++) {
                graphics.text(f, lines.get(i), detailX + 12, lineY, lineColors.get(i), false);
                lineY += 10;
                if (paragraphEnds.get(i)) lineY += 6;
            }
        } finally {
            graphics.disableScissor();
        }

        int total = totalCriteria(selected);
        int done = isUnlocked(selected) ? total : completedCriteria(selected);
        int percent = progressPercent(selected);
        graphics.fill(detailX + 12, barY, detailX + detailWidth - 12, barY + 4, 0xFF2A303C);
        int fillWidth = Math.max(0, (detailWidth - 24) * percent / 100);
        if (fillWidth > 0) graphics.fill(detailX + 12, barY, detailX + 12 + fillWidth, barY + 4,
                percent >= 100 ? STATUS_UNLOCKED : GOLD);
        graphics.text(f, Component.literal("REQUIREMENTS & PROGRESS"), detailX + 12, barY - 14, GOLD, false);
        graphics.centeredText(f, Component.translatable("gui.arcanevault.talents.progress_percent",
                percent, done, total), detailX + detailWidth / 2, barY + 6, TEXT);
    }

    private void extractChromeOverlay(GuiGraphicsExtractor graphics) {
        drawFrameOrnaments(graphics, panelX, panelY, panelWidth, panelHeight);
        if (unlockButton != null) {
            int color = isRejectionActiveForSelected() ? STATUS_LOCKED : isSuccessActiveForSelected() ? STATUS_UNLOCKED : GOLD;
            if (selected != null && !isUnlocked(selected) && TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
                AdvancementNode selectedNode = findNode(selected);
                if (selectedNode != null && !requirementStatus(selectedNode).canUnlock()) color = STATUS_LOCKED;
            }
            graphics.outline(unlockButton.getX() - 1, unlockButton.getY() - 1, unlockButton.getWidth() + 2, unlockButton.getHeight() + 2, color);
        }
    }
    private void drawFrameOrnaments(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        if (w < 8 || h < 8) return;
        drawCornerOrnament(graphics, x, y, false, false, w, h);
        drawCornerOrnament(graphics, x, y, true, false, w, h);
        drawCornerOrnament(graphics, x, y, false, true, w, h);
        drawCornerOrnament(graphics, x, y, true, true, w, h);
    }

    private void drawCornerOrnament(GuiGraphicsExtractor graphics, int x, int y,
                                    boolean right, boolean bottom, int frameWidth, int frameHeight) {
        int cornerX = right ? x + frameWidth - 7 : x;
        int cornerY = bottom ? y + frameHeight - 7 : y;
        drawOrnamentPixel(graphics, cornerX, cornerY, right, bottom, 0, 0, 6, 1, GOLD);
        drawOrnamentPixel(graphics, cornerX, cornerY, right, bottom, 0, 0, 1, 6, GOLD);
        drawOrnamentPixel(graphics, cornerX, cornerY, right, bottom, 2, 2, 4, 1, GOLD_DARK);
        drawOrnamentPixel(graphics, cornerX, cornerY, right, bottom, 2, 2, 1, 3, GOLD_DARK);
    }

    private void drawOrnamentPixel(GuiGraphicsExtractor graphics, int cornerX, int cornerY,
                                   boolean flipHorizontal, boolean flipVertical,
                                   int localX, int localY, int pixelWidth, int pixelHeight, int color) {
        int px = flipHorizontal ? cornerX + 6 - localX - pixelWidth : cornerX + localX;
        int py = flipVertical ? cornerY + 6 - localY - pixelHeight : cornerY + localY;
        graphics.fill(px, py, px + pixelWidth, py + pixelHeight, color);
    }

    private void drawTitleBrackets(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + 2, y + h, GOLD);
        graphics.fill(x, y, x + 7, y + 2, GOLD);
        graphics.fill(x + 3, y + 4, x + 5, y + 6, GOLD_DARK);
        graphics.fill(x + w - 2, y, x + w, y + h, GOLD);
        graphics.fill(x + w - 7, y, x + w, y + 2, GOLD);
        graphics.fill(x + w - 5, y + 4, x + w - 3, y + 6, GOLD_DARK);
    }

    private void drawCardCornerAccents(GuiGraphicsExtractor graphics, int x, int y,
                                       int w, int h, int color) {
        graphics.fill(x + 2, y + 2, x + 7, y + 3, color);
        graphics.fill(x + 2, y + 2, x + 3, y + 7, color);
        graphics.fill(x + w - 7, y + 2, x + w - 2, y + 3, color);
        graphics.fill(x + w - 3, y + 2, x + w - 2, y + 7, color);
        graphics.fill(x + 2, y + h - 3, x + 7, y + h - 2, color);
        graphics.fill(x + 2, y + h - 7, x + 3, y + h - 2, color);
        graphics.fill(x + w - 7, y + h - 3, x + w - 2, y + h - 2, color);
        graphics.fill(x + w - 3, y + h - 7, x + w - 2, y + h - 2, color);
    }

    private void drawScaledCenteredText(GuiGraphicsExtractor graphics, Component text, int centerX,
                                         int y, int maxWidth, int color) {
        Font f = Minecraft.getInstance().font;
        float scaleX = Math.min(1.0F, maxWidth / (float) Math.max(1, f.width(text)));
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX, 0.0F);
        graphics.pose().scale(scaleX, 1.0F);
        graphics.centeredText(f, text, 0, y, color);
        graphics.pose().popMatrix();
    }

    private void resetNodeScroll() {
        targetScrollY = 0.0D;
        currentScrollY = 0.0D;
        scrollVelocity = 0.0D;
        lastScrollFrameNanos = 0L;
    }

    private void advanceSmoothScroll() {
        long now = System.nanoTime();
        if (lastScrollFrameNanos == 0L) {
            lastScrollFrameNanos = now;
            return;
        }
        double deltaSeconds = Math.min(0.05D, Math.max(0.0D, (now - lastScrollFrameNanos) / 1_000_000_000.0D));
        lastScrollFrameNanos = now;
        if (deltaSeconds <= 0.0D) return;

        double error = targetScrollY - currentScrollY;
        scrollVelocity += error * 105.0D * deltaSeconds; scrollVelocity *= Math.exp(-17.0D * deltaSeconds);
        currentScrollY += scrollVelocity * deltaSeconds;
        double maxScroll = Math.max(0, contentHeight - viewportHeight);
        currentScrollY = Math.max(-2.5D, Math.min(maxScroll + 2.5D, currentScrollY));
        if (Math.abs(targetScrollY - currentScrollY) < 0.08D && Math.abs(scrollVelocity) < 0.15D) { currentScrollY = targetScrollY; scrollVelocity = 0.0D; }
        updateNodeButtons();
    }

    private int blendColor(int start, int end, float amount) {
        int a = (start >>> 24) & 255, r = (start >>> 16) & 255, g = (start >>> 8) & 255, b = start & 255;
        int ea = (end >>> 24) & 255, er = (end >>> 16) & 255, eg = (end >>> 8) & 255, eb = end & 255;
        int na = Math.round(a + (ea - a) * amount);
        int nr = Math.round(r + (er - r) * amount);
        int ng = Math.round(g + (eg - g) * amount);
        int nb = Math.round(b + (eb - b) * amount);
        return (na << 24) | (nr << 16) | (ng << 8) | nb;
    }

    public static void applyServerSync(List<String> unlockedIds) {
        synchronizedUnlockedTalentIds = Set.copyOf(unlockedIds);
        if (Minecraft.getInstance().gui.screen() instanceof TalentInterfaceScreen screen) screen.refreshFromServer();
    }
    public static void clearServerSync() { synchronizedUnlockedTalentIds = Set.of(); }
    private void refreshFromServer() {
        if (pendingUnlockTarget != null && isUnlocked(pendingUnlockTarget)) {
            successTarget = pendingUnlockTarget; successStartedAt = System.currentTimeMillis(); playUnlockChime();
            pendingUnlockTarget = null; pendingUnlockAt = 0L;
        }
        updateFilterButtons(); updateNodeButtons(); updateUnlockButton(); detailScroll = 0.0D;
    }
    private void beginUnlockSuccess(AdvancementHolder holder) {
        successTarget = holder;
        successStartedAt = System.currentTimeMillis();
        playUnlockChime();
    }
    private void triggerRejectedUnlock() {
        rejectionTarget = selected; rejectionStartedAt = System.currentTimeMillis(); updateNodeButtons(); updateUnlockButton();
    }
    private int rejectionOffset(TalentFamily family) {
        if (!isRejectionActive(family)) return 0;
        double t = Math.min(1.0D, (System.currentTimeMillis() - rejectionStartedAt) / 220.0D);
        return (int) Math.round(Math.sin(t * Math.PI * 6.0D) * 4.0D * (1.0D - t));
    }
    private boolean isRejectionActive(TalentFamily family) {
        return rejectionTarget != null && family.members().stream().anyMatch(n -> n.holder().equals(rejectionTarget)) && System.currentTimeMillis() - rejectionStartedAt < 220L;
    }
    private boolean isSuccessActive(TalentFamily family) {
        return successTarget != null && family.members().stream().anyMatch(n -> n.holder().equals(successTarget)) && System.currentTimeMillis() - successStartedAt < 240L;
    }
    private boolean isRejectionActiveForSelected() { return rejectionTarget != null && rejectionTarget.equals(selected) && System.currentTimeMillis() - rejectionStartedAt < 220L; }
    private boolean isSuccessActiveForSelected() { return successTarget != null && successTarget.equals(selected) && System.currentTimeMillis() - successStartedAt < 240L; }
    private String nodeType(AdvancementNode node) {
        AdvancementNode cursor = node; while (cursor.parent() != null && pathDepth(cursor.holder()) > 2) cursor = cursor.parent();
        String path = cursor.holder().id().getPath(); return path.substring(path.lastIndexOf('/') + 1).toUpperCase(Locale.ROOT);
    }
    private String nodeSummary(AdvancementNode node) {
        String description = node.holder().value().display().map(d -> d.description().getString()).orElse("");
        for (String line : description.split("\\n")) {
            String trimmed = line.trim(); int colon = trimmed.indexOf(':');
            String label = colon < 0 ? "" : trimmed.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (label.equals("efek") || label.equals("effect")) return colon < 0 ? trimmed : trimmed.substring(colon + 1).trim();
        }
        return description.replace('\n', ' ').trim();
    }
    private String ellipsize(String value, Font f, int maxWidth) {
        String original = value == null ? "" : value.replace('\n', ' ').trim(), result = value == null ? "" : original;
        while (!result.isEmpty() && f.width(Component.literal(result + "…")) > maxWidth) result = result.substring(0, result.length() - 1);
        return result.length() < original.length() ? result + "…" : result;
    }
    private void drawStar(GuiGraphicsExtractor graphics, int x, int y, int color) {
        graphics.fill(x + 2, y, x + 3, y + 5, color); graphics.fill(x, y + 2, x + 5, y + 3, color); graphics.fill(x + 1, y + 1, x + 4, y + 4, color);
    }
    private void initializeDust() {
        for (int i = 0; i < dustX.length; i++) {
            dustX[i] = dustRandom.nextFloat() * Math.max(1, width); dustY[i] = dustRandom.nextFloat() * Math.max(1, height);
            dustSpeed[i] = 7.0F + dustRandom.nextFloat() * 17.0F; dustPhase[i] = dustRandom.nextFloat() * (float) (Math.PI * 2.0D);
            dustAge[i] = dustRandom.nextFloat() * 2.0F; dustLifetime[i] = 2.5F + dustRandom.nextFloat() * 3.5F; dustSize[i] = dustRandom.nextBoolean() ? 1 : 2;
        }
        lastParticleFrameNanos = System.nanoTime();
    }
    private void advanceAndDrawDust(GuiGraphicsExtractor graphics, int mouseX) {
        long now = System.nanoTime(); float dt = Math.min(0.05F, Math.max(0.0F, (now - lastParticleFrameNanos) / 1_000_000_000.0F));
        lastParticleFrameNanos = now; float parallax = (mouseX / (float) Math.max(1, width) - 0.5F) * 1.4F; float time = now / 1_000_000_000.0F;
        for (int i = 0; i < dustX.length; i++) {
            dustAge[i] += dt; dustY[i] -= dustSpeed[i] * dt; dustX[i] += (float) Math.sin(time * 1.7F + dustPhase[i]) * 4.0F * dt + parallax * dt;
            if (dustY[i] < -3.0F || dustAge[i] >= dustLifetime[i]) {
                dustX[i] = dustRandom.nextFloat() * Math.max(1, width); dustY[i] = height + dustRandom.nextFloat() * 18.0F;
                dustSpeed[i] = 7.0F + dustRandom.nextFloat() * 17.0F; dustPhase[i] = dustRandom.nextFloat() * (float) (Math.PI * 2.0D);
                dustAge[i] = 0.0F; dustLifetime[i] = 2.5F + dustRandom.nextFloat() * 3.5F; dustSize[i] = dustRandom.nextBoolean() ? 1 : 2;
            }
            float fade = Math.min(Math.min(1.0F, dustAge[i] / 0.55F), Math.min(1.0F, (dustLifetime[i] - dustAge[i]) / 0.7F));
            int alpha = Math.max(0, Math.min(150, Math.round(150.0F * fade)));
            if (alpha > 0) { int color = (alpha << 24) | 0x00E5B84B, x = Math.round(dustX[i]), y = Math.round(dustY[i]); graphics.fill(x, y, x + dustSize[i], y + dustSize[i], color); }
        }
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
                beginUnlockSuccess(pendingUnlockTarget); pendingUnlockTarget = null; pendingUnlockAt = 0L; refreshFromServer();
            } else if (now - pendingUnlockAt >= 5_000L) {
                triggerRejectedUnlock(); pendingUnlockTarget = null; pendingUnlockAt = 0L; updateUnlockButton();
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
                && mouseY >= viewportY && mouseY < viewportY + viewportHeight) {
            double maxScroll = Math.max(0, contentHeight - viewportHeight);
            targetScrollY = Math.max(0.0D, Math.min(maxScroll, targetScrollY - scrollY * 32.0D));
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
