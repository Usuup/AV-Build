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

    /** Legacy compact formatter remains available to regression tests; the live GUI draws a text label instead. */
    public static List<Component> formatCompact(Component title) {
        return List.of(
                title.copy().withStyle(ChatFormatting.GOLD),
                Component.literal("[Left Shift] Deskripsi lengkap").withStyle(ChatFormatting.GRAY),
                Component.literal("[Left Ctrl] Persyaratan & progres").withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    /** Full localized description retained for existing content-validation tests. */
    public static List<Component> formatDescription(AdvancementHolder holder) {
        if (holder == null || holder.value().display().isEmpty()) {
            return List.of(Component.literal("Tidak ada deskripsi tambahan."));
        }
        Component description = holder.value().display().orElseThrow().description();
        if (description.getString().isBlank()) {
            return List.of(Component.literal("Tidak ada deskripsi tambahan."));
        }
        return List.of(description.copy());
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

    public static List<Component> formatPanelContent(AdvancementHolder holder, AdvancementProgress progress,
                                                      HoardholdProgressPayload hoardholdProgress) {
        if (holder == null) {
            return composePanelContent(Component.literal("Talent"),
                    Component.literal("Progres belum tersedia"),
                    Component.literal("Data node tidak tersedia."),
                    List.of(Component.literal("Persyaratan tidak tersedia.")),
                    Component.literal("Status: Tidak tersedia"));
        }

        String path = holder.id().getPath();
        boolean hoardhold = path.startsWith("talent_tree/skill/utility/hoardhold_");
        int hoardholdLevel = hoardhold ? parseHoardholdLevel(path) : 0;
        boolean unlocked = hoardhold
                ? hoardholdProgress != null && hoardholdProgress.level() >= hoardholdLevel
                : progress != null && progress.isDone();

        Component summary;
        if (hoardhold && hoardholdProgress != null) {
            summary = unlocked
                    ? Component.literal("Status: Terbuka").withStyle(ChatFormatting.GREEN)
                    : Component.literal("Progres: " + hoardholdProgress.level() + "/7 level")
                            .withStyle(ChatFormatting.YELLOW);
        } else {
            summary = formatProgressSummary(holder, progress);
        }

        Component description = shortDescription(holder);
        List<Component> requirements = hoardhold
                ? formatHoardholdRequirements(hoardholdProgress)
                : formatCriteria(holder, progress);
        Component footer = unlocked
                ? Component.literal("Status: Terbuka").withStyle(ChatFormatting.GREEN)
                : Component.literal("Klik kanan node untuk membuka").withStyle(ChatFormatting.YELLOW);
        return composePanelContent(holder.value().display().map(d -> d.title()).orElse(Component.literal("Talent")),
                summary, description, requirements, footer);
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

    private static Component shortDescription(AdvancementHolder holder) {
        if (holder == null || holder.value().display().isEmpty()) {
            return Component.literal("Tidak ada deskripsi tambahan.").withStyle(ChatFormatting.GRAY);
        }
        String description = holder.value().display().orElseThrow().description().getString().trim();
        if (description.isEmpty()) return Component.literal("Tidak ada deskripsi tambahan.").withStyle(ChatFormatting.GRAY);
        int end = -1;
        for (int i = 0; i < description.length(); i++) {
            char c = description.charAt(i);
            if (c == '.' || c == '!' || c == '?') { end = i + 1; break; }
        }
        if (end > 0 && end < description.length()) description = description.substring(0, end);
        return Component.literal(description).withStyle(ChatFormatting.GRAY);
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
        List<String> criteria = holder.value().criteria().keySet().stream()
                .sorted(Comparator.naturalOrder()).toList();
        if (criteria.isEmpty()) return List.of(Component.literal("Tidak ada persyaratan tambahan."));

        int completed = 0;
        for (String criterion : criteria) {
            var criterionProgress = progress == null ? null : progress.getCriterion(criterion);
            if (criterionProgress != null && criterionProgress.isDone()) completed++;
        }

        ArrayList<Component> lines = new ArrayList<>();
        if (progress != null && progress.isDone()) {
            lines.add(Component.literal("Selesai — " + completed + "/" + criteria.size() + " kriteria terpenuhi")
                    .withStyle(ChatFormatting.GREEN));
        } else if (progress == null) {
            lines.add(Component.literal("Progres belum tersinkron — " + completed + "/" + criteria.size())
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            lines.add(Component.literal("Progres: " + completed + "/" + criteria.size() + " kriteria terpenuhi")
                    .withStyle(ChatFormatting.YELLOW));
        }

        for (String criterion : criteria) {
            var criterionProgress = progress == null ? null : progress.getCriterion(criterion);
            boolean done = criterionProgress != null && criterionProgress.isDone();
            lines.add(Component.literal((done ? "✓ " : "○ ") + criterionLabel(criterion) + ": "
                    + (done ? "1/1" : "0/1"))
                    .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        return List.copyOf(lines);
    }

    /** Hoardhold requirements are server-synchronized because its seven levels use custom click-to-unlock progression. */
    public static List<Component> formatHoardholdRequirements(HoardholdProgressPayload progress) {
        if (progress == null) return List.of(Component.literal("Progres Hoardhold belum tersinkron.")
                .withStyle(ChatFormatting.YELLOW));
        ArrayList<Component> lines = new ArrayList<>();
        lines.add(Component.literal("Level aktif: " + progress.level() + "/7").withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("Cadangan tersimpan: " + progress.storedItems() + " item")
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Kapasitas per item: " + (progress.level() + 1) + "x stack dasar")
                .withStyle(ChatFormatting.AQUA));
        if (progress.level() >= 7) {
            lines.add(Component.literal("Level maksimum tercapai.").withStyle(ChatFormatting.GREEN));
            return List.copyOf(lines);
        }
        int next = progress.level() + 1;
        lines.add(Component.literal("Persyaratan Level " + next + ":").withStyle(ChatFormatting.YELLOW));
        switch (next) {
            case 1 -> { addRequirement(lines, "Talent Utility terbuka", progress.utilityTalents(), 2); addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 128); }
            case 2 -> { addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 384); addRequirement(lines, "Memiliki Bundle", progress.bundle() ? 1 : 0, 1); }
            case 3 -> { addRequirement(lines, "Talent Utility terbuka", progress.utilityTalents(), 3); addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 768); }
            case 4 -> { addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 1536); addRequirement(lines, "Memiliki Chest", progress.chest() ? 1 : 0, 1); addRequirement(lines, "Memiliki Hopper", progress.hopper() ? 1 : 0, 1); }
            case 5 -> { addRequirement(lines, "Talent Utility terbuka", progress.utilityTalents(), 4); addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 2560); }
            case 6 -> { addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 4096); addRequirement(lines, "Memiliki Shulker Box", progress.shulkerBox() ? 1 : 0, 1); }
            case 7 -> { addRequirement(lines, "Talent Utility terbuka", progress.utilityTalents(), 5); addRequirement(lines, "Blok diproses dengan Talent Utility", progress.processedBlocks(), 6144); }
        }
        return List.copyOf(lines);
    }

    private static int parseHoardholdLevel(String path) {
        try { return Integer.parseInt(path.substring(path.lastIndexOf('_') + 1)); }
        catch (RuntimeException ignored) { return 0; }
    }

    private static void addRequirement(List<Component> lines, String label, int current, int required) {
        boolean complete = current >= required;
        lines.add(Component.literal((complete ? "✓ " : "○ ") + label + ": "
                + Math.min(current, required) + "/" + required)
                .withStyle(complete ? ChatFormatting.GREEN : ChatFormatting.GRAY));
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
