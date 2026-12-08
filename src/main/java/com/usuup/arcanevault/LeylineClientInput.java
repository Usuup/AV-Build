package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public final class LeylineClientInput {
    private static boolean trackingRightClick;

    private LeylineClientInput() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register(LeylineClientInput::onUseBlock);
        ClientTickEvents.END_CLIENT_TICK.register(LeylineClientInput::tick);
    }

    private static InteractionResult onUseBlock(
            Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide()
                || hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !LeylineRepairService.isCandidate(player.getMainHandItem())
                || !LeylineRepairService.isAnvilState(level.getBlockState(hit.getBlockPos()))) {
            return InteractionResult.PASS;
        }

        // Shift qualifies only this initial interaction. From now on, the
        // right mouse button alone determines when the client sends release.
        trackingRightClick = true;
        return InteractionResult.SUCCESS;
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            trackingRightClick = false;
            return;
        }

        if (trackingRightClick && !client.mouseHandler.isRightPressed()) {
            trackingRightClick = false;
            if (ClientPlayNetworking.canSend(LeylineReleasePayload.TYPE)) {
                ClientPlayNetworking.send(new LeylineReleasePayload(true));
            }
        }
    }
}
