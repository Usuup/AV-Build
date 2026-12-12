package com.usuup.arcanevault.mixin;

import java.util.Map;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.network.protocol.game.ClientboundUpdateAdvancementsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the complete ArcaneVault Talent Tree visible from its root.
 *
 * Vanilla intentionally limits how far unfinished advancements are shown.
 * That is useful for ordinary progression trees, but this tree is a navigable
 * talent catalogue: its locked nodes must remain discoverable before unlock.
 */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsTalentTreeVisibilityMixin {
    private static final Identifier ARCANEVault_TALENT_TREE_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");

    @Shadow
    @Final
    private Set<AdvancementHolder> visible;

    @Shadow
    @Final
    private Set<AdvancementHolder> progressChanged;

    @Shadow
    @Final
    private Map<AdvancementHolder, ?> progress;

    @Inject(
            method = "updateTreeVisibility",
            at = @At("RETURN")
    )
    private void arcanevault$showAllTalentTreeNodes(
            AdvancementNode root,
            Set<AdvancementNode> added,
            Set<Identifier> removed,
            CallbackInfo ci
    ) {
        if (!ARCANEVault_TALENT_TREE_ROOT.equals(root.holder().id())) {
            return;
        }

        arcanevault$collectVisibleNodes(root, added, removed);
    }

    private void arcanevault$collectVisibleNodes(
            AdvancementNode node,
            Set<AdvancementNode> added,
            Set<Identifier> removed
    ) {
        AdvancementHolder holder = node.holder();

        holder.value().display()
                .filter(display -> !display.hidden())
                .ifPresent(display -> {
                    if (visible.add(holder)) {
                        added.add(node);
                        if (progress.containsKey(holder)) {
                            progressChanged.add(holder);
                        }
                    }
                    // The vanilla evaluator may have queued this node for removal.
                    removed.remove(holder.id());
                });

        for (AdvancementNode child : node.children()) {
            arcanevault$collectVisibleNodes(child, added, removed);
        }
    }
}
