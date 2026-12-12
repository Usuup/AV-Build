package com.usuup.arcanevault.mixin;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.server.advancements.AdvancementVisibilityEvaluator;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementVisibilityEvaluator.class)
public abstract class TalentTreeVisibilityMixin {
    @Unique
    private static final Identifier ARCANEVAULT_TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");

    /**
     * Reveal every non-hidden node in ArcaneVault's Talent Tree without changing
     * completion state. All other advancement roots retain vanilla visibility rules.
     */
    @Inject(
            method = "evaluateVisibility(Lnet/minecraft/advancements/AdvancementNode;Ljava/util/function/Predicate;Lnet/minecraft/server/advancements/AdvancementVisibilityEvaluator$Output;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void arcanevault$revealTalentTree(
            AdvancementNode root,
            java.util.function.Predicate<AdvancementNode> isDone,
            AdvancementVisibilityEvaluator.Output output,
            CallbackInfo ci
    ) {
        if (!ARCANEVAULT_TALENT_ROOT.equals(root.root().holder().id())) {
            return;
        }

        arcanevault$applyTalentVisibility(root, output);
        ci.cancel();
    }

    @Unique
    private static void arcanevault$applyTalentVisibility(
            AdvancementNode node,
            AdvancementVisibilityEvaluator.Output output
    ) {
        boolean visible = node.advancement().display()
                .map(display -> !display.hidden())
                .orElse(false);

        output.accept(node, visible);

        for (AdvancementNode child : node.children()) {
            arcanevault$applyTalentVisibility(child, output);
        }
    }
}
