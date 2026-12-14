package com.usuup.arcanevault;

import net.minecraft.resources.Identifier;

/** Client-only selection state shared by vanilla and Better Advancements screens. */
public final class SelectedTalentNode {
    private static Identifier selectedWellspringNode;

    private SelectedTalentNode() {
    }

    public static void selectWellspring(Identifier advancementId) {
        selectedWellspringNode = isWellspringNode(advancementId) ? advancementId : null;
    }

    public static Identifier getSelectedWellspring() {
        return selectedWellspringNode;
    }

    public static void clear() {
        selectedWellspringNode = null;
    }

    private static boolean isWellspringNode(Identifier id) {
        if (id == null || !ArcaneVault.MOD_ID.equals(id.getNamespace())) {
            return false;
        }
        return switch (id.getPath()) {
            case "talent_tree/passive/resource/wellspring_1",
                 "talent_tree/passive/resource/wellspring_2",
                 "talent_tree/passive/resource/wellspring_3" -> true;
            default -> false;
        };
    }
}
