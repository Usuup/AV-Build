package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** English presentation model for the standalone Talent Tree details and hover UI. */
public final class TalentNodeTooltipFormatter {
    private static final int HIGHLIGHT_GOLD = 0xFFAA00;
    private static final int HIGHLIGHT_BLUE = 0x60A5FA;
    private static final int HIGHLIGHT_GREEN = 0x4ADE80;
    private static final int HIGHLIGHT_RED = 0xF87171;
    private static final int HIGHLIGHT_MUTED = 0x8E95B2;
    private static final int HIGHLIGHT_TEXT = 0xD4D8E8;
    private static final Pattern HIGHLIGHT_TOKEN = Pattern.compile(
            "(?i)(Shift\\s*\\+\\s*Right Click|Shift\\s*\\+\\s*Break|Ctrl\\s*\\+\\s*[A-Za-z0-9_]+|Right Click|Left Click|klik kanan|klik kiri|tekan B|tombol B|UNLOCK|\\d+(?:[.,]\\d+)?\\s*(?:XP|%|blok(?:s)?|blocks?|slot|detik|ticks?|charge(?:s)?|x|×)?)");

    private TalentNodeTooltipFormatter() {}

    /** Category nodes organize the tree; they are not gameplay unlock prerequisites. */
    public static boolean isStructuralCategoryPath(String path) {
        return path != null && path.startsWith("talent_tree/")
                && path.split("/").length <= 3;
    }

    /** Applies semantic highlight colors while preserving the original description wording. */
    public static Component highlightDescription(Component source) {
        String value = source == null ? "" : source.getString();
        if (value.isBlank()) return Component.literal("");
        MutableComponent result = Component.empty();
        String[] lines = value.split("\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) result.append(Component.literal("\n"));
            result.append(highlightDescriptionLine(lines[i]));
        }
        return result;
    }

    private static MutableComponent highlightDescriptionLine(String line) {
        int separator = line.indexOf(':');
        String label = separator < 0 ? "" : line.substring(0, separator).trim().toLowerCase(Locale.ROOT);
        int baseColor = switch (label) {
            case "efek", "effect", "manfaat" -> HIGHLIGHT_GREEN;
            case "syarat", "prasyarat", "batasan", "syarat aktivasi", "requirement", "requirements" -> HIGHLIGHT_RED;
            case "aktivasi", "cara membuka", "kontrol", "tombol", "keybind", "input" -> HIGHLIGHT_BLUE;
            case "biaya", "cost", "durasi", "cooldown", "jangkauan", "peluang",
                    "multiplier", "kapasitas", "tipe", "type" -> HIGHLIGHT_GOLD;
            default -> HIGHLIGHT_TEXT;
        };

        MutableComponent result = Component.empty();
        if (separator >= 0) {
            appendColored(result, line.substring(0, separator + 1), HIGHLIGHT_MUTED);
            appendHighlightedTokens(result, line.substring(separator + 1), baseColor);
        } else {
            appendHighlightedTokens(result, line, baseColor);
        }
        return result;
    }

    private static void appendHighlightedTokens(MutableComponent target, String value, int baseColor) {
        Matcher matcher = HIGHLIGHT_TOKEN.matcher(value);
        int cursor = 0;
        while (matcher.find()) {
            if (matcher.start() > cursor) {
                appendColored(target, value.substring(cursor, matcher.start()), baseColor);
            }
            String token = matcher.group();
            boolean action = token.matches("(?i).*(shift|ctrl|right click|left click|klik kanan|klik kiri|tekan B|tombol B|unlock).*");
            appendColored(target, token, action ? HIGHLIGHT_BLUE : HIGHLIGHT_GOLD);
            cursor = matcher.end();
        }
        if (cursor < value.length()) appendColored(target, value.substring(cursor), baseColor);
    }

    private static void appendColored(MutableComponent target, String value, int rgb) {
        if (!value.isEmpty()) {
            target.append(Component.literal(value).withStyle(style ->
                    style.withColor(TextColor.fromRgb(rgb))));
        }
    }

    /** Compatibility data composer used by pure GameTests and panel layout checks. */
    public static List<Component> composePanelContent(Component title, Component progress,
                                                       Component description, List<Component> requirements,
                                                       Component footerStatus) {
        ArrayList<Component> result = new ArrayList<>();
        result.add(title.copy());
        result.add(progress.copy());
        result.add(description.copy());
        result.add(Component.translatable("gui.arcanevault.talents.requirements").withStyle(ChatFormatting.GOLD));
        result.addAll(requirements);
        result.add(footerStatus.copy());
        return List.copyOf(result);
    }

    public static boolean isTalentNodePath(String path) {
        return path != null && path.startsWith("talent_tree/");
    }

    public static List<Component> formatPanelContent(AdvancementHolder holder, AdvancementProgress progress) {
        if (holder == null) return List.of(
                Component.translatable("gui.arcanevault.talents.description_unavailable"),
                Component.translatable("gui.arcanevault.talents.requirements"),
                Component.translatable("gui.arcanevault.talents.requirements_unavailable"));
        String path = holder.id().getPath();
        int level = parseRiftvaultLevel(path);
        boolean unlocked = progress != null && progress.isDone();
        Component description = holder.value().display().map(d -> d.description())
                .orElse(Component.translatable("gui.arcanevault.talents.description_unavailable"));
        if (description.getString().isBlank()) description = Component.translatable("gui.arcanevault.talents.description_unavailable");
        ArrayList<Component> result = new ArrayList<>();
        result.add(Component.translatable("gui.arcanevault.talents.description").withStyle(ChatFormatting.GOLD));
        result.add(description.copy().withStyle(ChatFormatting.GRAY));
        result.add(Component.translatable("gui.arcanevault.talents.requirements").withStyle(ChatFormatting.GOLD));
        if (level > 0) {
            result.add(Component.translatable("gui.arcanevault.talents.riftvault_capacity", level * 9));
            result.add(Component.translatable("gui.arcanevault.talents.riftvault_grid", level, 9));
            if (level > 1) result.add(Component.translatable("gui.arcanevault.talents.riftvault_previous", roman(level - 1)));
            else result.add(Component.translatable("gui.arcanevault.talents.no_prerequisites"));
        } else {
            result.addAll(formatCriteria(holder, progress));
        }
        result.add(Component.translatable(unlocked ? "gui.arcanevault.talents.footer_unlocked"
                : "gui.arcanevault.talents.footer_locked"));
        return List.copyOf(result);
    }

    public static List<Component> formatCompact(Component title) {
        return List.of(title.copy(),
                Component.translatable("gui.arcanevault.talents.tooltip_select"),
                Component.translatable("gui.arcanevault.talents.status_locked"));
    }

    public static List<Component> formatDescription(AdvancementHolder holder) {
        if (holder == null || holder.value().display().isEmpty()) {
            return List.of(Component.translatable("gui.arcanevault.talents.description_unavailable"));
        }
        return List.of(holder.value().display().orElseThrow().description());
    }

    public static List<Component> formatRequirements(AdvancementHolder holder, AdvancementProgress progress) {
        ArrayList<Component> result = new ArrayList<>();
        result.add(Component.translatable("gui.arcanevault.talents.requirements").withStyle(ChatFormatting.GOLD));
        result.addAll(holder == null
                ? List.of(Component.translatable("gui.arcanevault.talents.requirements_unavailable"))
                : formatCriteria(holder, progress));
        return List.copyOf(result);
    }

    private static List<Component> formatCriteria(AdvancementHolder holder, AdvancementProgress progress) {
        List<String> criteria = holder.value().criteria().keySet().stream().sorted(Comparator.naturalOrder()).toList();
        if (criteria.isEmpty()) return List.of(Component.translatable("gui.arcanevault.talents.no_prerequisites"));
        ArrayList<Component> lines = new ArrayList<>();
        for (String criterion : criteria) {
            var criterionProgress = progress == null ? null : progress.getCriterion(criterion);
            boolean done = criterionProgress != null && criterionProgress.isDone();
            lines.add(Component.translatable("gui.arcanevault.talents.criterion",
                    done ? "✓" : "○", criterionLabel(criterion), done ? 1 : 0)
                    .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        return List.copyOf(lines);
    }

    private static String criterionLabel(String criterion) {
        if (criterion.equals("has_iron_axe")) return Component.translatable("gui.arcanevault.talents.criteria.iron_axe").getString();
        if (criterion.equals("has_iron_pickaxe")) return Component.translatable("gui.arcanevault.talents.criteria.iron_pickaxe").getString();
        if (criterion.equals("has_tool")) return Component.translatable("gui.arcanevault.talents.criteria.tool").getString();
        if (criterion.equals("utility_talent_1")) return Component.translatable("gui.arcanevault.talents.criteria.utility_one").getString();
        if (criterion.equals("utility_talent_2")) return Component.translatable("gui.arcanevault.talents.criteria.utility_two").getString();
        if (criterion.startsWith("harvest_")) return Component.translatable("gui.arcanevault.talents.criteria.harvest", criterion.substring(8)).getString();
        if (criterion.startsWith("smart_block_")) return Component.translatable("gui.arcanevault.talents.criteria.smart_block", criterion.substring(12)).getString();
        if (criterion.startsWith("log_")) return Component.translatable("gui.arcanevault.talents.criteria.log", criterion.substring(4)).getString();
        if (criterion.startsWith("ore_")) return Component.translatable("gui.arcanevault.talents.criteria.ore", criterion.substring(4)).getString();
        String words = criterion.replace('_', ' ');
        return words.isEmpty() ? criterion : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static int parseRiftvaultLevel(String path) {
        String prefix = "talent_tree/skill/utility/riftvault_";
        if (path == null || !path.startsWith(prefix)) return 0;
        try {
            int level = Integer.parseInt(path.substring(prefix.length()));
            return level >= 1 && level <= 7 ? level : 0;
        } catch (NumberFormatException ignored) { return 0; }
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV";
            case 5 -> "V"; case 6 -> "VI"; case 7 -> "VII"; default -> "?";
        };
    }
}
