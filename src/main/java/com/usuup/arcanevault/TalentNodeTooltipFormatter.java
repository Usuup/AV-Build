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

    /** The floating node tooltip is deliberately identical for every Talent node. */
    public static List<Component> formatCompact(Component title) {
        return List.of(
                title.copy().withStyle(ChatFormatting.GOLD),
                Component.literal("[Left Shift] Deskripsi lengkap").withStyle(ChatFormatting.GRAY),
                Component.literal("[Left Ctrl] Persyaratan & progres").withStyle(ChatFormatting.DARK_GRAY)
        );
    }

    /** Returns the complete localized description from the advancement display data. */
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
            lines.add(Component.literal(criterionLabel(criterion) + ": "
                    + (done ? "1/1 — Terpenuhi" : "0/1 — Belum terpenuhi"))
                    .withStyle(done ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        return List.copyOf(lines);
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
