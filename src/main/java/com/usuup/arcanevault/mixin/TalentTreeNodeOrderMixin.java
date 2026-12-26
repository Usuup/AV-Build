package com.usuup.arcanevault.mixin;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Makes the vanilla tidy-tree layout deterministic for ArcaneVault's Talent tree.
 *
 * The underlying AdvancementNode child set is intentionally left untouched.
 * Only the iterable consumed by TreeNodePosition is sorted, and every other
 * advancement tree keeps vanilla iteration behavior.
 */
@Mixin(TreeNodePosition.class)
public abstract class TalentTreeNodeOrderMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");

    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/advancements/AdvancementNode;children()Ljava/lang/Iterable;"
            )
    )
    private Iterable<AdvancementNode> arcanevault$sortConstructorChildren(AdvancementNode parent) {
        return arcanevault$orderedChildren(parent);
    }

    @Redirect(
            method = "addChild",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/advancements/AdvancementNode;children()Ljava/lang/Iterable;"
            )
    )
    private Iterable<AdvancementNode> arcanevault$sortRecursiveChildren(AdvancementNode parent) {
        return arcanevault$orderedChildren(parent);
    }

    private static Iterable<AdvancementNode> arcanevault$orderedChildren(AdvancementNode parent) {
        if (!arcanevault$isTalentTree(parent)) {
            return parent.children();
        }

        List<AdvancementNode> ordered = new ArrayList<>();
        parent.children().forEach(ordered::add);
        ordered.sort(Comparator
                .comparingInt((AdvancementNode child) -> arcanevault$order(parent, child))
                .thenComparing(child -> child.holder().id().toString()));
        return ordered;
    }

    private static boolean arcanevault$isTalentTree(AdvancementNode node) {
        AdvancementNode root = node;
        while (root.parent() != null) {
            root = root.parent();
        }
        return TALENT_ROOT.equals(root.holder().id());
    }

    private static int arcanevault$order(AdvancementNode parent, AdvancementNode child) {
        String parentPath = parent.holder().id().getPath();
        String childPath = child.holder().id().getPath();

        if ("talent_tree/root".equals(parentPath)) {
            return switch (childPath) {
                case "talent_tree/ability" -> 0;
                case "talent_tree/passive" -> 1;
                case "talent_tree/skill" -> 2;
                default -> Integer.MAX_VALUE;
            };
        }

        if ("talent_tree/ability".equals(parentPath)
                || "talent_tree/passive".equals(parentPath)
                || "talent_tree/skill".equals(parentPath)) {
            String category = childPath.substring(childPath.lastIndexOf('/') + 1);
            return switch (category) {
                case "offensive" -> 0;
                case "defensive" -> 1;
                case "mobility" -> 2;
                case "support" -> 3;
                case "utility" -> 4;
                case "exploration" -> 5;
                case "resource" -> 6;
                case "global_passive" -> 7;
                default -> Integer.MAX_VALUE;
            };
        }

        return Integer.MAX_VALUE;
    }
}
