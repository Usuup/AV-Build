package com.usuup.arcanevault.mixin;

import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps Talent definitions/progress in ClientAdvancements but removes its tab from vanilla Advancements. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabTalentFilterMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");

    @Inject(
            method = "create(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/advancements/AdvancementsScreen;ILnet/minecraft/advancements/AdvancementNode;)Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void arcanevault$hideTalentRootTab(
            Minecraft minecraft, AdvancementsScreen screen, int index, AdvancementNode root,
            CallbackInfoReturnable<AdvancementTab> cir
    ) {
        if (TALENT_ROOT.equals(root.root().holder().id())) cir.setReturnValue(null);
    }

    @Inject(
            method = "create(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/gui/screens/advancements/AdvancementsScreen;IILnet/minecraft/advancements/AdvancementNode;)Lnet/minecraft/client/gui/screens/advancements/AdvancementTab;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void arcanevault$hideTalentRootTabPaged(
            Minecraft minecraft, AdvancementsScreen screen, int index, int page, AdvancementNode root,
            CallbackInfoReturnable<AdvancementTab> cir
    ) {
        if (TALENT_ROOT.equals(root.root().holder().id())) cir.setReturnValue(null);
    }
}
