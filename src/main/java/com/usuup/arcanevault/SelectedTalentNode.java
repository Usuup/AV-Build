package com.usuup.arcanevault;

import net.minecraft.resources.Identifier;

public final class SelectedTalentNode {
    private static Identifier selectedWellspringNode;

    private SelectedTalentNode() {}

    public static void selectWellspring(Identifier advancementId) {
        if (!isWellspringNode(advancementId)) {
            ArcaneVault.LOGGER.info("[Talent selection] ignored id={}, stored={}", advancementId, selectedWellspringNode);
            return;
        }
        selectedWellspringNode = advancementId;
        ArcaneVault.LOGGER.info("[Talent selection] saved={}, stored={}", advancementId, selectedWellspringNode);
    }

    public static Identifier getSelectedWellspring() {
        return selectedWellspringNode;
    }

    public static void clear() {
        ArcaneVault.LOGGER.info("[Talent selection] cleared previous={}", selectedWellspringNode);
        selectedWellspringNode = null;
    }

    private static boolean isWellspringNode(Identifier id) {
        if (id == null || !ArcaneVault.MOD_ID.equals(id.getNamespace())) return false;
        return switch (id.getPath()) {
            case "talent_tree/passive/resource/wellspring_1",
                 "talent_tree/passive/resource/wellspring_2",
                 "talent_tree/passive/resource/wellspring_3" -> true;
            default -> false;
        };
    }
}
