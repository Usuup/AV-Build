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
    private static final int SELECTED_VIOLET = 0xFFC084FC;
    private static final int SELECTED_VIOLET_FILL = 0xFF22192E;
    private static final int SELECTED_VIOLET_ACCENT = 0xFFE9D5FF;
    private static final int LOCKED_BUTTON_FILL = 0xFF2A161D;
    private static final int LOCKED_BUTTON_BORDER = 0xFFE11D48;
    private static final int LOCKED_BUTTON_TEXT = 0xFFFDA4AF;
    private static final int NODE_BUTTON_SIZE = 26;
    private static final int NODE_GAP = 6;
    private static final int CARD_HEIGHT = 45;
    private static final int CARD_GAP = 6;
    private static final int VIEWPORT_INSET = 8;
    private static final Identifier PANEL_SPRITE = Identifier.withDefaultNamespace("popup/background");
    private static final Identifier CARD_SPRITE = Identifier.withDefaultNamespace("widget/button");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
    private static final long TRANSITION_DURATION_MS = 180L;

    private final List<AdvancementNode> nodes = new ArrayList<>();
    private final List<AdvancementNode> familyRoots = new ArrayList<>();
    private final List<TalentFamily> families = new ArrayList<>();
    private final Map<AdvancementNode, TalentFamily> familyByRoot = new HashMap<>();
    private final Map<AdvancementNode, NodeIconButton> nodeButtons = new HashMap<>();
    private final Map<AdvancementNode, List<TierPillButton>> tierButtons = new HashMap<>();
    private final Map<AdvancementNode, List<TierPillButton>> detailTierButtons = new HashMap<>();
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
    private int listX, listW, detailTierY;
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
    private long rejectionStartedAt, successStartedAt, detailAnimStartedAt;
    private AdvancementHolder rejectionTarget, rejectedPrerequisite, successTarget;
    private double targetProgress, displayProgress;
    private long lastProgressFrameNanos;
    private double scrollVelocity;
    private long lastParticleFrameNanos;
    private final Random dustRandom = new Random();
    private final float[] dustX = new float[36], dustY = new float[36], dustSpeed = new float[36];
    private final float[] dustPhase = new float[36], dustAge = new float[36], dustLifetime = new float[36];
    private final int[] dustSize = new int[36];
    private static volatile Set<String> synchronizedUnlockedTalentIds = Set.of();

    private enum Filter { ALL, LOCKED, UNLOCKED }
    private enum MainFilter { ALL, SKILL, ABILITY, PASSIVE }
    private enum NodeStatus { UNLOCKED, AVAILABLE, LOCKED }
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
        resetNodeScroll();
        detailScroll = 0.0D;
        openedAt = System.currentTimeMillis();
        detailAnimStartedAt = openedAt;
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
        detailY = panelY + 27;
        detailHeight = Math.max(1, panelY + panelHeight - 12 - detailY);
        detailTierY = detailY + 68;
        listX = canvasX + 8;
        listW = Math.max(1, canvasWidth - 16);
        viewportY = canvasY + 34;
        viewportHeight = Math.max(1, canvasY + canvasHeight - VIEWPORT_INSET - viewportY);
        int scrollbarReserve = 6;
        int columnGap = 6;
        int innerW = listW - scrollbarReserve - columnGap;
        cardWidth = Math.max(1, innerW / 2);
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
                List<AdvancementNode> descendants = collectDescendants(root, children);
                if (!descendants.isEmpty()) {
                    List<AdvancementNode> members = combine(root, descendants);
                    List<AdvancementNode> tierNodes = isNumberedTierChain(root, descendants) ? members : children.getOrDefault(root, List.of());
                    addFamily(root, main, sub, tierNodes, members);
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
        ArrayList<AdvancementNode> result = new ArrayList<>(); result.add(root); result.addAll(descendants); return List.copyOf(result);
    }
    private List<AdvancementNode> collectDescendants(AdvancementNode root, Map<AdvancementNode,List<AdvancementNode>> children) {
        ArrayList<AdvancementNode> result=new ArrayList<>(); AdvancementNode cursor=root; Set<AdvancementNode> visited=new HashSet<>();
        while(cursor!=null&&visited.add(cursor)){List<AdvancementNode> next=children.getOrDefault(cursor,List.of());
            if(next.size()!=1){for(AdvancementNode child:next)if(visited.add(child))result.add(child);break;}
            cursor=next.get(0);result.add(cursor);}
        return List.copyOf(result);
    }
    private boolean isNumberedTierChain(AdvancementNode root,List<AdvancementNode> descendants){
        String path=root.holder().id().getPath();if(numericSuffix(path)!=1||descendants.isEmpty())return false;
        String prefix=path.substring(0,path.lastIndexOf('_')+1);int expected=2;
        for(AdvancementNode tier:descendants){String p=tier.holder().id().getPath();if(!p.startsWith(prefix)||numericSuffix(p)!=expected++)return false;}
        return true;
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
        nodeButtons.clear(); tierButtons.clear(); detailTierButtons.clear();
        for (AdvancementNode node : familyRoots) {
            nodeButtons.put(node, addRenderableWidget(new NodeIconButton(node)));
            TalentFamily family=familyByRoot.get(node);
            if(!family.tiers().isEmpty()){
                ArrayList<TierPillButton> cards=new ArrayList<>(),details=new ArrayList<>();int count=family.tiers().size();
                Font font = Minecraft.getInstance().font;
                int maxStatusTextWidth = Math.max(
                        font.width(Component.translatable("gui.arcanevault.talents.status_unlocked")),
                        Math.max(font.width(Component.translatable("gui.arcanevault.talents.status_available")),
                                font.width(Component.translatable("gui.arcanevault.talents.status_locked"))));
                int tierSpace = Math.max(1, cardWidth - 40 - Math.round(maxStatusTextWidth * 0.70F) - 4);
                int cw=Math.max(1,Math.min(20,(tierSpace-(count-1)*3)/Math.max(1,count)));
                int dw=Math.max(18,Math.min(26,(detailWidth-24-(count-1)*3)/Math.max(1,count)));
                for(int i=0;i<count;i++){
                    cards.add(addRenderableWidget(new TierPillButton(family,family.tiers().get(i),i,cw,false)));
                    details.add(addRenderableWidget(new TierPillButton(family,family.tiers().get(i),i,dw,true)));
                }
                tierButtons.put(node,cards);detailTierButtons.put(node,details);
            }
        }
    }

    private void selectNode(AdvancementNode node) {
        if (node == null) return;
        selected = node.holder();
        detailScroll = 0.0D;
        detailAnimStartedAt = System.currentTimeMillis();
        targetProgress = progressRatio(selected);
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
        private float hoverAmount;
        private long lastHoverNanos;

        private NodeIconButton(AdvancementNode node) {
            super(listX, viewportY, cardWidth, CARD_HEIGHT, nodeTitle(node));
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
                    listX, viewportY, listW, viewportHeight, mouseX, mouseY);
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
            long hoverNow = System.nanoTime();
            float hoverDt = lastHoverNanos == 0L ? 0.0F : Math.min(0.05F, Math.max(0.0F, (hoverNow - lastHoverNanos) / 1_000_000_000.0F));
            lastHoverNanos = hoverNow;
            float hoverTarget = isMouseOver(mouseX, mouseY) ? 1.0F : 0.0F;
            hoverAmount += (hoverTarget - hoverAmount) * (1.0F - (float) Math.exp(-16.0F * hoverDt));
            graphics.enableScissor(listX, viewportY, listX + listW, viewportY + viewportHeight);
            try {
                int cardX = getX();
                int cardY = getY();
                int right = cardX + cardWidth;
                int cardRight = right;
                int bottom = cardY + CARD_HEIGHT;
                boolean selectedFamily = family.members().stream().anyMatch(member -> member.holder().equals(selected));
                NodeStatus cardStatus = selectedFamily ? selectedStatus() : familyStatus(family);
                int border = isSuccessActive(family) ? STATUS_UNLOCKED : selectedFamily ? SELECTED_VIOLET : statusColor(cardStatus);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CARD_SPRITE,
                        cardX, cardY, cardWidth, CARD_HEIGHT);
                graphics.fill(cardX, cardY, right, bottom, selectedFamily ? SELECTED_VIOLET_FILL : blendColor(CARD_FILL, 0xFF242A35, hoverAmount));
                graphics.outline(cardX, cardY, cardWidth, CARD_HEIGHT, BORDER);
                graphics.fill(cardX, cardY, right, cardY + 1, border);
                graphics.fill(cardX, bottom - 1, right, bottom, border);
                graphics.fill(cardX, cardY, cardX + 1, bottom, border);
                graphics.fill(right - 1, cardY, right, bottom, border);
                drawCardCornerAccents(graphics, cardX, cardY, cardWidth, CARD_HEIGHT, border);
                if (selectedFamily && !isSuccessActive(family)) drawCardCornerAccents(graphics, cardX, cardY, cardWidth, CARD_HEIGHT, selectedCornerPulseColor());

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
                int textStartX = cardX + 40;
                String title = family.title();
                float titleScale = 0.85f;
                int maxTitleUnscaled = (int) ((cardRight - textStartX - 2) / titleScale);
                if (f.width(title) > maxTitleUnscaled) {
                    title = f.plainSubstrByWidth(title, Math.max(0, maxTitleUnscaled - f.width("..."))) + "...";
                }
                graphics.pose().pushMatrix();
                graphics.pose().translate(textStartX, cardY + 5);
                graphics.pose().scale(titleScale, titleScale);
                try {
                    graphics.text(f, Component.literal(title), 0, 0, GOLD, false);
                } finally {
                    graphics.pose().popMatrix();
                }
                graphics.text(f, Component.literal(ellipsize(nodeSummary(family.root()), f, Math.max(1, cardWidth - 48))),
                        textStartX, cardY + 18, MUTED, false);

                String statusText = Component.translatable(statusKey(cardStatus)).getString();
                int statusBadgeX = cardRight - Math.round(f.width(statusText) * 0.70f);
                int statusBadgeY = cardY + CARD_HEIGHT - 11;
                int statusColor = statusColor(cardStatus);
                graphics.fill(statusBadgeX - 3, statusBadgeY - 2, cardRight - 3, statusBadgeY + 9, 0xD0202630);
                graphics.outline(statusBadgeX - 3, statusBadgeY - 2,
                        cardRight - statusBadgeX, 11, statusColor);
                graphics.pose().pushMatrix();
                graphics.pose().translate(statusBadgeX, 0.0F);
                graphics.pose().scale(0.70f, 0.70f);
                try {
                    graphics.text(f, Component.literal(statusText), 0, statusBadgeY, statusColor, false);
                } finally {
                    graphics.pose().popMatrix();
                }
            } finally {
                graphics.disableScissor();
            }
        }
    }

    private final class TierPillButton extends AbstractButton {
        private final TalentFamily family; private final AdvancementNode tier; private final String label;
        private final int pillWidth; private final boolean detailsPill;
        private TierPillButton(TalentFamily family,AdvancementNode tier,int index,int pillWidth,boolean detailsPill){
            super(detailsPill?detailX+12:listX+40,detailsPill?detailTierY:viewportY+30,pillWidth,13,Component.literal(tierLabel(index)));
            this.family=family;this.tier=tier;this.label=tierLabel(index);this.pillWidth=pillWidth;this.detailsPill=detailsPill;
            setTooltip(Tooltip.create(nodeTitle(tier).copy().append(Component.literal("\n"))
                    .append(Component.translatable(statusKey(tier)).withStyle(st->st.withColor(statusColor(tier))))));
        }
        @Override public boolean isMouseOver(double mx,double my){if(!active)return false;
            return detailsPill?mx>=detailX+8&&mx<detailX+detailWidth-8&&my>=detailTierY&&my<detailTierY+16
                    :TalentNodeInfoPanelLayout.containsIntersection(getX(),getY(),getWidth(),getHeight(),listX,viewportY,listW,viewportHeight,mx,my);}
        @Override protected void extractTooltipForNextRenderPass(GuiGraphicsExtractor g,int mx,int my){if(isMouseOver(mx,my))super.extractTooltipForNextRenderPass(g,mx,my);}
        @Override public void onPress(InputWithModifiers input){selectNode(tier);}
        @Override protected void updateWidgetNarration(NarrationElementOutput out){defaultButtonNarrationText(out);}
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float partialTick){
            int x=getX(),y=getY();boolean selectedTier=tier.holder().equals(selected);
            boolean prerequisite=rejectedPrerequisite!=null&&rejectedPrerequisite.equals(tier.holder())&&rejectionTarget!=null&&System.currentTimeMillis()-rejectionStartedAt<220L;
            int color=prerequisite?STATUS_LOCKED:selectedTier?SELECTED_VIOLET:statusColor(tier);
            if(detailsPill)g.enableScissor(detailX+8,detailTierY,detailX+detailWidth-8,detailTierY+16);
            else g.enableScissor(listX,viewportY,listX+listW,viewportY+viewportHeight);
            try{g.fill(x,y,x+pillWidth,y+13,selectedTier?SELECTED_VIOLET_FILL:0xFF10141D);g.outline(x,y,pillWidth,13,color);
                g.fill(x+1,y+1,x+4,y+2,selectedTier?SELECTED_VIOLET_ACCENT:color);
                if(selectedTier)g.fill(x+pillWidth-4,y+11,x+pillWidth-1,y+12,SELECTED_VIOLET_ACCENT);
                drawScaledCenteredText(g,Component.literal(label),x+pillWidth/2,y+3,Math.max(1,pillWidth-3),selectedTier?SELECTED_VIOLET_ACCENT:TEXT);
            }finally{g.disableScissor();}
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
            drawScaledCenteredText(graphics, Component.literal(target.name()), x + width / 2, y + 6, Math.max(1, width - 4), active ? TEXT : color);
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
                int x = listX + column * (cardWidth + CARD_GAP);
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
            int pillX = position[0] + 40;
            int pillRightLimit = position[0] + cardWidth - 4;
            if (!pills.isEmpty()) {
                Font f = Minecraft.getInstance().font;
                int maxStatusWidth = Math.max(
                        f.width(Component.translatable("gui.arcanevault.talents.status_unlocked")),
                        Math.max(f.width(Component.translatable("gui.arcanevault.talents.status_available")),
                                f.width(Component.translatable("gui.arcanevault.talents.status_locked"))));
                pillRightLimit -= Math.round(maxStatusWidth * 0.70F);
            }
            int pillY = position[1] + 30;
            for (TierPillButton pill : pills) {
                pill.setX(pillX);
                pill.setY(pillY);
                pillX += pill.pillWidth + 3;
                pill.visible = intersectsViewport; pill.active = intersectsViewport;
            }
        }
        TalentFamily selectedFamily = selectedFamily();
        for (Map.Entry<AdvancementNode,List<TierPillButton>> entry : detailTierButtons.entrySet()) {
            boolean visible=selectedFamily!=null&&selectedFamily.root().equals(entry.getKey());int x=detailX+12;
            for(TierPillButton pill:entry.getValue()){pill.setX(x);pill.setY(detailTierY);x+=pill.pillWidth+3;pill.visible=visible;pill.active=visible;}
        }
    }
    private TalentFamily selectedFamily(){
        if(selected==null)return null;for(TalentFamily family:families)if(family.members().stream().anyMatch(m->m.holder().equals(selected)))return family;return null;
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
        allFilter.setMessage(Component.literal("ALL"));
        lockedFilter.setMessage(Component.literal("LOCKED"));
        unlockedFilter.setMessage(Component.literal("UNLOCKED"));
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

    private NodeStatus effectiveStatus(AdvancementNode node) {
        if (node == null) return NodeStatus.LOCKED;
        if (isUnlocked(node.holder())) return NodeStatus.UNLOCKED;
        if (TalentUnlockClientActions.isManualUnlockNode(node.holder().id())
                && requirementStatus(node).canUnlock()) return NodeStatus.AVAILABLE;
        return NodeStatus.LOCKED;
    }

    private NodeStatus selectedStatus() {
        return selected == null ? NodeStatus.LOCKED : effectiveStatus(findNode(selected));
    }

    private String statusKey(NodeStatus status) {
        return switch (status) {
            case UNLOCKED -> "gui.arcanevault.talents.status_unlocked";
            case AVAILABLE -> "gui.arcanevault.talents.status_available";
            case LOCKED -> "gui.arcanevault.talents.status_locked";
        };
    }

    private int statusColor(NodeStatus status) {
        return switch (status) {
            case UNLOCKED -> STATUS_UNLOCKED;
            case AVAILABLE -> STATUS_AVAILABLE;
            case LOCKED -> STATUS_LOCKED;
        };
    }

    private String statusKey(AdvancementNode node) {
        return statusKey(effectiveStatus(node));
    }

    private int statusColor(AdvancementNode node) {
        return statusColor(effectiveStatus(node));
    }

    private NodeStatus familyStatus(TalentFamily family) {
        if (family.members().stream().anyMatch(member -> effectiveStatus(member) == NodeStatus.UNLOCKED)) {
            return NodeStatus.UNLOCKED;
        }
        if (family.members().stream().anyMatch(member -> effectiveStatus(member) == NodeStatus.AVAILABLE)) {
            return NodeStatus.AVAILABLE;
        }
        return NodeStatus.LOCKED;
    }

    private String familyStatusKey(TalentFamily family) {
        return statusKey(familyStatus(family));
    }

    private int familyStatusColor(TalentFamily family) {
        return statusColor(familyStatus(family));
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
        int total = Math.max(1, totalCriteria(holder));
        int completed = isUnlocked(holder) ? total : Math.min(total, completedCriteria(holder));
        return Math.max(0, Math.min(100, Math.round(completed * 100.0F / total)));
    }

    private double progressRatio(AdvancementHolder holder) {
        int total = Math.max(1, totalCriteria(holder));
        int completed = isUnlocked(holder) ? total : Math.min(total, completedCriteria(holder));
        return Math.max(0.0D, Math.min(1.0D, completed / (double) total));
    }

    private void advanceProgressAnimation() {
        long now = System.nanoTime();
        if (lastProgressFrameNanos == 0L) lastProgressFrameNanos = now;
        float dt = Math.min(0.05F, Math.max(0.0F, (now - lastProgressFrameNanos) / 1_000_000_000.0F));
        lastProgressFrameNanos = now;
        if (selected != null) targetProgress = progressRatio(selected);
        displayProgress += (targetProgress - displayProgress) * (1.0D - Math.exp(-10.0D * dt));
        displayProgress = Math.max(0.0D, Math.min(1.0D, displayProgress));
    }

    private AdvancementProgress currentProgress(AdvancementHolder holder) {
        var connection = Minecraft.getInstance().getConnection();
        return connection == null ? null : connection.getAdvancements().progress().get(holder);
    }

    private void updateUnlockButton() {
        if (unlockButton == null) return;
        if (selected == null) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.literal("LOCKED"));
            return;
        }
        if (isUnlocked(selected)) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.literal("UNLOCKED"));
            return;
        }

        AdvancementNode node = findNode(selected);
        if (node == null || !TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
            unlockButton.active = false;
            unlockButton.setMessage(Component.literal("LOCKED"));
            return;
        }

        NodeStatus effectiveStatus = effectiveStatus(node);
        boolean awaitingServer = pendingUnlockTarget != null;
        unlockButton.active = !awaitingServer && effectiveStatus == NodeStatus.AVAILABLE;
        unlockButton.setMessage(Component.literal(awaitingServer ? "UNLOCKING..."
                : effectiveStatus == NodeStatus.AVAILABLE ? "UNLOCK"
                : effectiveStatus == NodeStatus.UNLOCKED ? "UNLOCKED" : "LOCKED"));
    }

    private void requestSelectedUnlock() {
        if (selected == null || pendingUnlockTarget != null || isUnlocked(selected)) return;
        AdvancementNode node = findNode(selected);
        if (node == null || effectiveStatus(node) != NodeStatus.AVAILABLE
                || !TalentUnlockClientActions.isManualUnlockNode(selected.id())) {
            if (node != null && effectiveStatus(node) == NodeStatus.LOCKED) triggerRejectedUnlock();
            return;
        }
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
        for (int i = 0; i < 8; i++) {
            int inset = i * 12, alpha = 0x08 + i * 2;
            graphics.fill(inset, inset, width - inset, inset + 1, alpha << 24);
            graphics.fill(inset, height - inset - 1, width - inset, height - inset, alpha << 24);
            graphics.fill(inset, inset, inset + 1, height - inset, alpha << 24);
            graphics.fill(width - inset - 1, inset, width - inset, height - inset, alpha << 24);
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
        graphics.enableScissor(listX, viewportY, listX + listW, viewportY + viewportHeight);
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
        int trackX = listX + listW - 3;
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
        Font f=Minecraft.getInstance().font;AdvancementNode node=selected==null?null:findNode(selected);
        graphics.text(f,Component.translatable("gui.arcanevault.talents.details"),detailX+12,detailY+7,GOLD,false);
        graphics.horizontalLine(detailX+10,detailX+detailWidth-10,detailY+22,GOLD_DARK);
        if(selected==null||node==null){graphics.text(f,Component.translatable("gui.arcanevault.talents.no_selection"),detailX+12,detailY+34,MUTED,false);return;}
        float t=Math.min(1.0F,Math.max(0.0F,(System.currentTimeMillis()-detailAnimStartedAt)/150.0F));
        graphics.pose().pushMatrix();graphics.pose().translate(4.0F*(1.0F-easeOut(t)),0.0F);
        try{
            NodeStatus effectiveStatus = effectiveStatus(node);
            Component status=Component.translatable(statusKey(effectiveStatus));int sw=Math.min(Math.max(54,f.width(status)+14),Math.max(54,detailWidth-28));
            int sx=detailX+detailWidth-sw-12,sy=detailY+5;graphics.fill(sx,sy,sx+sw,sy+15,0xFF202630);
            graphics.outline(sx,sy,sw,15,statusColor(effectiveStatus));graphics.centeredText(f,status,sx+sw/2,sy+4,statusColor(effectiveStatus));
            ItemStack icon=selected.value().display().map(d->d.icon().create()).orElse(ItemStack.EMPTY);int ix=detailX+12,iy=detailY+28;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,SLOT_SPRITE,ix,iy,36,36);graphics.fill(ix+1,iy+1,ix+35,iy+35,NODE_FILL);
            graphics.outline(ix,iy,36,36,statusColor(node));if(!icon.isEmpty())graphics.item(icon,ix+10,iy+10);
            int ty=detailY+32;for(FormattedCharSequence line:f.split(nodeTitle(node),Math.max(24,detailWidth-80)).stream().limit(2).toList()){
                graphics.text(f,line,detailX+56,ty,GOLD,false);ty+=10;
            }
            int bx=detailX+10,bw=detailWidth-20,descY=detailY+90,progressH=34;
            int descH=Math.max(64,detailHeight-90-progressH-6-28-8),progressY=descY+descH+6;
            graphics.fill(bx,descY,bx+bw,descY+descH,0xFF10141D);graphics.outline(bx,descY,bw,descH,0xFF2B3344);
            Component description=selected.value().display().map(d->d.description()).filter(v->!v.getString().isBlank())
                    .orElse(Component.translatable("gui.arcanevault.talents.description_unavailable"));
            List<Component> blocks=List.of(Component.literal("TYPE: "+nodeType(node)).withStyle(net.minecraft.ChatFormatting.GOLD),
                    Component.translatable("gui.arcanevault.talents.description").withStyle(net.minecraft.ChatFormatting.GOLD),
                    TalentNodeTooltipFormatter.highlightDescription(description));
            ArrayList<FormattedCharSequence> lines=new ArrayList<>();ArrayList<Integer> colors=new ArrayList<>();
            for(int i=0;i<blocks.size();i++)for(FormattedCharSequence line:f.split(blocks.get(i),Math.max(40,bw-22))){lines.add(line);colors.add(i<2?GOLD:TEXT);}
            int extraSpacing=(lines.size()>0?5:0)+(lines.size()>1?5:0);
            detailContentHeight=lines.size()*10+extraSpacing+8;
            detailViewportHeight=Math.max(1,(int)((descH-12)/0.81F));
            detailScroll=Math.max(0.0D,Math.min(Math.max(0,detailContentHeight-detailViewportHeight),detailScroll));
            int descTrackX=bx+bw-5,descTrackY=descY+6,descTrackH=Math.max(1,descH-12);
            graphics.enableScissor(bx+6,descY+6,bx+bw-9,descY+descH-6);
            graphics.pose().pushMatrix();graphics.pose().translate(bx+6,descY+6);graphics.pose().scale(0.81F,0.81F);
            try{int y=-(int)detailScroll;for(int i=0;i<lines.size();i++){graphics.text(f,lines.get(i),0,y,colors.get(i),false);y+=10;if(i==0||i==lines.size()-2)y+=5;}}
            finally{graphics.pose().popMatrix();graphics.disableScissor();}
            if(detailContentHeight>detailViewportHeight){
                int thumbH=Math.max(10,descTrackH*detailViewportHeight/Math.max(1,detailContentHeight));
                int travel=Math.max(0,descTrackH-thumbH),maxDetailScroll=Math.max(1,detailContentHeight-detailViewportHeight);
                int thumbY=descTrackY+(int)Math.round(travel*detailScroll/maxDetailScroll);
                graphics.fill(descTrackX,descTrackY,descTrackX+2,descTrackY+descTrackH,0xAA000000);
                graphics.fill(descTrackX,thumbY,descTrackX+2,thumbY+thumbH,GOLD_DARK);
            }
            graphics.fill(bx,progressY,bx+bw,progressY+progressH,0xFF10141D);graphics.outline(bx,progressY,bw,progressH,0xFF2B3344);
            advanceProgressAnimation();
            TalentUnlockClientActions.RequirementStatus requirementStatus=node!=null&&TalentUnlockClientActions.isManualUnlockNode(selected.id())?requirementStatus(node):null;
            int requiredCount=requirementStatus==null?totalCriteria(selected):requirementStatus.total();
            int requirementSize=requirementStatus==null?requiredCount:requirementStatus.lines().size();
            int total=Math.max(1,Math.max(requirementSize,requiredCount));
            int done=isUnlocked(selected)?total:Math.min(total,requirementStatus==null?completedCriteria(selected):requirementStatus.completed());
            int percent=(int)Math.round(displayProgress*100.0D);
            int textY=progressY+4,barX=bx+6,barY=progressY+28,barW=bw-12;
            Component progressText=Component.literal(percent+"% ("+done+"/"+total+")");
            graphics.pose().pushMatrix();graphics.pose().translate(bx+6,textY);graphics.pose().scale(0.80F,0.80F);
            try{graphics.text(f,Component.literal("REQUIREMENTS & PROGRESS"),0,0,GOLD,false);}
            finally{graphics.pose().popMatrix();}
            graphics.pose().pushMatrix();graphics.pose().translate(bx+bw-6,textY);graphics.pose().scale(0.80F,0.80F);
            try{graphics.text(f,progressText,-f.width(progressText),0,TEXT,false);}
            finally{graphics.pose().popMatrix();}
            if(!isUnlocked(selected)){
                Component reason=Component.literal("Requires listed conditions").withStyle(net.minecraft.ChatFormatting.RED);
                if(requirementStatus!=null){
                    if(requirementStatus.canUnlock())reason=Component.literal("Requirements met").withStyle(net.minecraft.ChatFormatting.GREEN);
                    else if(!requirementStatus.lines().isEmpty())reason=requirementStatus.lines().stream().filter(v->v.getString().startsWith("✗")).findFirst().orElse(requirementStatus.lines().get(0));
                }else if(node!=null&&node.parent()!=null&&!isStructuralCategory(node.parent())&&!isUnlocked(node.parent().holder())){
                    reason=Component.literal("Unlock "+nodeTitle(node.parent()).getString()+" first").withStyle(net.minecraft.ChatFormatting.RED);
                }
                graphics.pose().pushMatrix();graphics.pose().translate(bx+6,progressY+14);graphics.pose().scale(0.78F,0.78F);
                try{graphics.text(f,Component.literal(ellipsize(reason.getString(),f,Math.max(1,(int)((bw-18)/0.78F)))).withStyle(reason.getStyle()),0,0,reason.getStyle().getColor()==null?STATUS_LOCKED:reason.getStyle().getColor().getValue(),false);}
                finally{graphics.pose().popMatrix();}
            }
            graphics.fill(barX,barY,barX+barW,barY+4,0xFF2A303C);
            int fillW=Math.max(0,Math.min(barW,Math.round(barW*(float)displayProgress)));
            if(fillW>0)graphics.fill(barX,barY,barX+fillW,barY+4,displayProgress>=0.999F?STATUS_UNLOCKED:GOLD);
        }finally{graphics.pose().popMatrix();}
    }

        private void extractChromeOverlay(GuiGraphicsExtractor graphics) {
        drawFrameOrnaments(graphics,panelX,panelY,panelWidth,panelHeight);
        if(unlockButton==null)return;
        NodeStatus effectiveStatus = selectedStatus();
        boolean unlocked = effectiveStatus == NodeStatus.UNLOCKED;
        boolean locked = effectiveStatus == NodeStatus.LOCKED;
        int x=unlockButton.getX()+unlockButtonShakeOffset(),y=unlockButton.getY();
        int fill=locked?(unlockButton.isHovered()?0xFF351B24:LOCKED_BUTTON_FILL):unlocked?0xFF14291E:0xFF202719;
        int border=isRejectionActiveForSelected()?0xFFFB7185:isSuccessActiveForSelected()||unlocked?STATUS_UNLOCKED:locked?LOCKED_BUTTON_BORDER:STATUS_AVAILABLE;
        int text=locked?LOCKED_BUTTON_TEXT:unlocked?STATUS_UNLOCKED:GOLD;
        graphics.fill(x,y,x+unlockButton.getWidth(),y+unlockButton.getHeight(),fill);graphics.outline(x,y,unlockButton.getWidth(),unlockButton.getHeight(),border);
        drawScaledCenteredText(graphics,unlockButton.getMessage(),x+unlockButton.getWidth()/2,y+5,unlockButton.getWidth()-10,text);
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
        targetProgress = selected == null ? 0.0D : progressRatio(selected);
        updateFilterButtons(); updateNodeButtons(); updateUnlockButton(); detailScroll = 0.0D;
    }
    private void beginUnlockSuccess(AdvancementHolder holder) {
        successTarget = holder;
        successStartedAt = System.currentTimeMillis();
        playUnlockChime();
    }
    private void triggerRejectedUnlock() {
        rejectionTarget = selected;
        AdvancementNode node = findNode(selected);
        rejectedPrerequisite = node != null && node.parent() != null && !isStructuralCategory(node.parent())
                && !isUnlocked(node.parent().holder()) ? node.parent().holder() : null;
        rejectionStartedAt = System.currentTimeMillis(); updateNodeButtons(); updateUnlockButton();
    }
    private int unlockButtonShakeOffset() {
        if (!isRejectionActiveForSelected()) return 0;
        double t = Math.min(1.0D, (System.currentTimeMillis() - rejectionStartedAt) / 220.0D);
        return (int) Math.round(Math.sin(t * Math.PI * 6.0D) * 4.0D * (1.0D - t));
    }
    private boolean isRejectionActiveForSelected() {
        return rejectionTarget != null && rejectionTarget.equals(selected)
                && System.currentTimeMillis() - rejectionStartedAt < 220L;
    }
    private boolean isSuccessActive(TalentFamily family) {
        return successTarget != null && family.members().stream().anyMatch(n -> n.holder().equals(successTarget)) && System.currentTimeMillis() - successStartedAt < 240L;
    }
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
    private int selectedCornerPulseColor() {
        float pulse = 0.5F + 0.5F * (float) Math.sin(System.nanoTime() / 1_000_000_000.0D * 1.35D);
        int alpha = 0x50 + Math.round(0x70 * pulse);
        return (alpha << 24) | 0x00E9D5FF;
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
            int alpha = Math.max(0, Math.min(210, Math.round(210.0F * fade)));
            if (alpha > 0) {
                int x = Math.round(dustX[i]), y = Math.round(dustY[i]);
                int bloomAlpha = Math.round(0x20 * fade);
                int outerAlpha = dustSize[i] == 2 ? Math.round(0x14 * fade) : 0;
                if (outerAlpha > 0) graphics.fill(x - 3, y - 3, x + dustSize[i] + 3, y + dustSize[i] + 3,
                        (outerAlpha << 24) | 0x00E5B84B);
                graphics.fill(x - 2, y - 2, x + dustSize[i] + 2, y + dustSize[i] + 2,
                        (bloomAlpha << 24) | 0x00E5B84B);
                graphics.fill(x, y, x + dustSize[i], y + dustSize[i], (alpha << 24) | 0x00E5B84B);
            }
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
