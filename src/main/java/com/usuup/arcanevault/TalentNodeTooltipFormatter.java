package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Presentation-only formatter shared by every node in the ArcaneVault Talent tree. */
public final class TalentNodeTooltipFormatter {
    private TalentNodeTooltipFormatter() {}

    public static boolean isTalentNodePath(String path) {
        return path != null && path.startsWith("talent_tree/");
    }

    /** Full ordered panel model: title, progress, description, requirements, then footer status. */
    public static List<Component> composePanelContent(Component title, Component progress,
                                                       Component description, List<Component> requirements,
                                                       Component footerStatus) {
        ArrayList<Component> result = new ArrayList<>();
        result.add(title.copy());
        result.add(progress.copy());
        result.add(description.copy());
        result.add(Component.literal("Syarat & progres").withStyle(ChatFormatting.GOLD));
        result.addAll(requirements);
        result.add(footerStatus.copy());
        return List.copyOf(result);
    }

    public static List<Component> formatPanelContent(AdvancementHolder holder, AdvancementProgress progress) {
        if (holder == null) {
            return composePanelContent(Component.literal("Talent"),
                    Component.literal("Progres belum tersedia"),
                    Component.literal("Data node tidak tersedia."),
                    List.of(Component.literal("Persyaratan tidak tersedia.")),
                    Component.literal("Status: Tidak tersedia"));
        }

        String path = holder.id().getPath();
        int riftvaultLevel = parseRiftvaultLevel(path);
        boolean riftvault = riftvaultLevel > 0;
        boolean unlocked = progress != null && progress.isDone();
        Component summary = riftvault
                ? Component.literal(unlocked ? "Status: Terbuka"
                        : "Kapasitas setelah dibuka: " + (riftvaultLevel * 9) + " slot")
                        .withStyle(unlocked ? ChatFormatting.GREEN : ChatFormatting.YELLOW)
                : formatProgressSummary(holder, progress);

        Component description = fullDescription(holder);
        List<Component> requirements = riftvault
                ? formatRiftvaultRequirements(riftvaultLevel, unlocked)
                : formatCriteria(holder, progress);
        Component footer = unlocked
                ? Component.literal("Status: Terbuka").withStyle(ChatFormatting.GREEN)
                : Component.literal("Gunakan tombol Unlock pada panel detail").withStyle(ChatFormatting.YELLOW);
        return composePanelContent(holder.value().display().map(d -> d.title()).orElse(Component.literal("Talent")),
                summary, description, requirements, footer);
    }

    /** Three-line hover hint shared by all Talent Tree nodes. */
    public static List<Component> formatCompact(Component title) {
        return List.of(title.copy(),
                Component.literal("[Left Shift] Deskripsi lengkap"),
                Component.literal("[Left Ctrl] Persyaratan & progres"));
    }

    /** Returns the complete advancement description for the Shift information panel. */
    public static List<Component> formatDescription(AdvancementHolder holder) {
        if (holder == null || holder.value().display().isEmpty()) {
            return List.of(Component.literal("Tidak ada deskripsi tambahan."));
        }
        return List.of(holder.value().display().orElseThrow().description());
    }

    public static Component formatProgressSummary(AdvancementHolder holder, AdvancementProgress progress) {
        if (holder == null) return Component.literal("Progres belum tersedia").withStyle(ChatFormatting.GRAY);
        int total = holder.value().criteria().size();
        if (progress != null && progress.isDone()) {
            return Component.literal("Status: Terbuka").withStyle(ChatFormatting.GREEN);
        }
        int completed = 0;
        if (progress != null) {
            for (String criterion : holder.value().criteria().keySet()) {
                var criterionProgress = progress.getCriterion(criterion);
                if (criterionProgress != null && criterionProgress.isDone()) completed++;
            }
        }
        return Component.literal("Progres: " + completed + "/" + total).withStyle(ChatFormatting.YELLOW);
    }

    private static Component fullDescription(AdvancementHolder holder) {
        if (holder == null || holder.value().display().isEmpty()) {
            return Component.literal("Tidak ada deskripsi tambahan.").withStyle(ChatFormatting.GRAY);
        }
        Component description = holder.value().display().orElseThrow().description();
        if (description.getString().isBlank()) {
            return Component.literal("Tidak ada deskripsi tambahan.").withStyle(ChatFormatting.GRAY);
        }
        String text = description.getString();
        String updated = text.replaceAll("(?i)klik kanan node(?: ini)?[^.]*\\.",
                "Gunakan tombol Unlock pada panel detail.");
        return updated.equals(text) ? description.copy().withStyle(ChatFormatting.GRAY)
                : Component.literal(updated).withStyle(ChatFormatting.GRAY);
    }

    private static List<Component> formatCriteria(AdvancementHolder holder, AdvancementProgress progress) {
        if (holder == null) return List.of(Component.literal("Data advancement tidak tersedia."));
        List<String> criteria = holder.value().criteria().keySet().stream()
                .sorted(Comparator.naturalOrder()).toList();
        if (criteria.isEmpty()) return List.of(Component.literal("Tidak ada persyaratan tambahan."));
        ArrayList<Component> lines = new ArrayList<>();
        for (String criterion : criteria) {
            var criterionProgress = progress == null ? null : progress.getCriterion(criterion);
            boolean done = criterionProgress != null && criterionProgress.isDone();
            lines.add(Component.literal((done ? "✓ " : "○ ") + criterionLabel(criterion) + ": "
                    + (done ? "1/1" : "0/1"))
                    .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        return List.copyOf(lines);
    }

    /** Each criterion is shown separately using the player's vanilla advancement progress. */
    public static List<Component> formatRequirements(AdvancementHolder holder, AdvancementProgress progress) {
        if (holder == null) return List.of(Component.literal("Data advancement tidak tersedia."));
        List<Component> criteria = formatCriteria(holder, progress);
        if (criteria.size() == 1 && criteria.get(0).getString().contains("Tidak ada")) return criteria;
        ArrayList<Component> result = new ArrayList<>();
        result.add(Component.literal("Syarat & progres").withStyle(ChatFormatting.GOLD));
        result.addAll(criteria);
        return List.copyOf(result);
    }

    /** Riftvault levels use vanilla advancement progress and expose their rows × 9 capacity. */
    public static List<Component> formatRiftvaultRequirements(int level, boolean unlocked) {
        if (level < 1 || level > 7) return List.of(Component.literal("Level Riftvault tidak valid."));
        ArrayList<Component> lines = new ArrayList<>();
        lines.add(Component.literal("Kapasitas: " + (level * 9) + " slot").withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Grid: " + level + " × 9").withStyle(ChatFormatting.AQUA));
        if (level > 1) lines.add(Component.literal("Syarat: Riftvault " + roman(level - 1) + " harus terbuka.")
                .withStyle(unlocked ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        else lines.add(Component.literal("Syarat: tidak ada; ini adalah level pertama.").withStyle(ChatFormatting.GRAY));
        return List.copyOf(lines);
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

    private static String criterionLabel(String criterion) {
        if (criterion.equals("has_iron_axe")) return "Memiliki Iron Axe atau tier lebih tinggi";
        if (criterion.equals("has_iron_pickaxe")) return "Memiliki Iron Pickaxe atau tier lebih tinggi";
        if (criterion.equals("has_tool")) return "Memiliki Pickaxe/Axe/Shovel/Hoe";
        if (criterion.equals("utility_talent_1")) return "Talent Utility pertama terbuka";
        if (criterion.equals("utility_talent_2")) return "Talent Utility kedua terbuka";
        if (criterion.startsWith("harvest_")) return "Panen tanaman matang dengan Hoe #" + criterion.substring(8);
        if (criterion.startsWith("smart_block_")) return "Gali blok SMS dengan tool sesuai #" + criterion.substring(12);
        if (criterion.startsWith("log_")) return "Tebang log dengan Axe #" + criterion.substring(4);
        if (criterion.startsWith("ore_")) return "Tambang ore dengan Pickaxe #" + criterion.substring(4);
        String words = criterion.replace('_', ' ');
        return words.isEmpty() ? criterion : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
