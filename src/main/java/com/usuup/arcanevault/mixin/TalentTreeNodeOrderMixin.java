package com.usuup.arcanevault.mixin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.TreeNodePosition;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes the vanilla tidy-tree layout deterministic for ArcaneVault's Talent tree.
 *
 * AdvancementNode stores children in a ReferenceOpenHashSet in Minecraft 26.3.
 * TreeNodePosition iterates that set directly, so object hash iteration can change
 * sibling order between runs. Sorting only the iterable consumed by the layout
 * preserves vanilla positioning while leaving the underlying advancement tree intact.
 */
@Mixin(TreeNodePosition.class)
public abstract class TalentTreeNodeOrderMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final String TALENT_ROOT_ID = "arcanevault:talent_tree/root";
    private static final String ABILITY_ID = "arcanevault:talent_tree/ability";
    private static final String PASSIVE_ID = "arcanevault:talent_tree/passive";
    private static final String SKILL_ID = "arcanevault:talent_tree/skill";

    private static final List<String> CATEGORY_ORDER = List.of(
            "offensive",
            "defensive",
            "mobility",
            "support",
            "utility",
            "exploration",
            "resource"
    );

    @Redirect(
            method = {"<init>", "addChild"},
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/advancements/AdvancementNode;children()Ljava/lang/Iterable;"
            )
    )
    private Iterable<AdvancementNode> arcanevault$orderTalentChildren(AdvancementNode parent) {
        if (!TALENT_ROOT.equals(parent.root().holder().id())) {
            return parent.children();
        }

        List<AdvancementNode> ordered = new ArrayList<>();
        parent.children().forEach(ordered::add);

        String parentId = parent.holder().id().toString();
        ordered.sort(
                Comparator.comparingInt((AdvancementNode child) ->
                                arcanevault$childPriority(parentId, child.holder().id().toString()))
                        .thenComparing(child -> child.holder().id().toString())
        );
        return ordered;
    }

    private static int arcanevault$childPriority(String parentId, String childId) {
        if (TALENT_ROOT_ID.equals(parentId)) {
            return switch (childId) {
                case ABILITY_ID -> 0;
                case PASSIVE_ID -> 1;
                case SKILL_ID -> 2;
                default -> 100;
            };
        }

        if (ABILITY_ID.equals(parentId) || PASSIVE_ID.equals(parentId) || SKILL_ID.equals(parentId)) {
            String category = childId.substring(childId.lastIndexOf('/') + 1);
            int index = CATEGORY_ORDER.indexOf(category);
            return index >= 0 ? index : 100;
        }

        return 100;
    }
}
