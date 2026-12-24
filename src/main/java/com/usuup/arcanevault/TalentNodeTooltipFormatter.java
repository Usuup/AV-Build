package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class TalentNodeTooltipFormatter {
    private TalentNodeTooltipFormatter() {}

    public static boolean isUtilityNode(String path) {
        return path != null && switch (path) {
            case "talent_tree/skill/utility/harvester",
                 "talent_tree/skill/utility/smart_mine_selector",
                 "talent_tree/skill/utility/timber",
                 "talent_tree/skill/utility/veinminer",
                 "talent_tree/skill/utility/broadwork" -> true;
            default -> false;
        };
    }

    public static List<Component> format(String path, Component title, Component fullDescription,
                                         UtilityTalentProgressClientState.Snapshot progress,
                                         boolean leftShiftDown, boolean leftControlDown) {
        ArrayList<Component> lines = new ArrayList<>();
        lines.add(title.copy().withStyle(ChatFormatting.GOLD));
        if (leftShiftDown) {
            lines.add(fullDescription.copy());
            return List.copyOf(lines);
        }
        if (leftControlDown) {
            lines.add(Component.literal("Persyaratan & progres").withStyle(ChatFormatting.YELLOW));
            if (progress == null || !progress.available()) {
                lines.add(Component.literal("Menunggu sinkronisasi server...").withStyle(ChatFormatting.DARK_GRAY));
                return List.copyOf(lines);
            }
            switch (path) {
                case "talent_tree/skill/utility/harvester" ->
                        lines.add(line("Panen tanaman matang manual memakai Hoe", progress.harvester(), 8));
                case "talent_tree/skill/utility/smart_mine_selector" ->
                        lines.add(line("Blok dari tag SMS dengan tool sesuai blok", progress.smartMineSelector(), 16));
                case "talent_tree/skill/utility/timber" -> {
                    lines.add(line("Log ditebang memakai Axe", progress.timber(), 24));
                    lines.add(status("Memiliki Iron Axe atau tier lebih tinggi", progress.ironAxe()));
                }
                case "talent_tree/skill/utility/veinminer" -> {
                    lines.add(line("Ore ditambang memakai Pickaxe", progress.veinminer(), 24));
                    lines.add(status("Memiliki Iron Pickaxe atau tier lebih tinggi", progress.ironPickaxe()));
                }
                case "talent_tree/skill/utility/broadwork" -> {
                    lines.add(line("Talent Utility lain terbuka", progress.broadworkTalents(), 2));
                    lines.add(status("Memiliki Pickaxe/Axe/Shovel/Hoe", progress.broadworkTool()));
                }
                default -> { }
            }
            return List.copyOf(lines);
        }

        String summary = switch (path) {
            case "talent_tree/skill/utility/harvester" -> "Panen tanaman matang yang terhubung memakai Hoe.";
            case "talent_tree/skill/utility/smart_mine_selector" -> "Pilih blok sisipan yang terhubung dengan tool yang sesuai.";
            case "talent_tree/skill/utility/timber" -> "Tebang jaringan log dan foliage dengan Axe.";
            case "talent_tree/skill/utility/veinminer" -> "Tambang ore sejenis yang saling terhubung.";
            case "talent_tree/skill/utility/broadwork" -> "Hancurkan bidang 3x3 dengan tool yang cocok.";
            default -> "";
        };
        lines.add(Component.literal(summary).withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Tahan Left Shift: deskripsi lengkap").withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.literal("Tahan Left Ctrl: persyaratan & progres").withStyle(ChatFormatting.DARK_GRAY));
        return List.copyOf(lines);
    }

    private static Component line(String label, int current, int total) {
        return Component.literal(label + ": " + Math.max(0, Math.min(current, total)) + "/" + total)
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component status(String label, boolean ready) {
        return Component.literal(label + ": " + (ready ? "Terpenuhi" : "Belum"))
                .withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.RED);
    }
}
