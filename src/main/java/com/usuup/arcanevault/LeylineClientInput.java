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
    private static boolean channelRequestSent;
    private static int heldTicks;
    private static int lastHeartbeatTick;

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
                || !AlveusRepairService.isCandidate(player.getMainHandItem())
                || !AlveusRepairService.isAnvilState(level.getBlockState(hit.getBlockPos()))) {
            return InteractionResult.PASS;
        }

        // Shift qualifies only this initial interaction. From now on, the
        // right mouse button alone determines when the client sends release.
        trackingRightClick = true;
        channelRequestSent = false;
        heldTicks = 0;
        lastHeartbeatTick = 0;
        return InteractionResult.SUCCESS;
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            sendRelease();
            return;
        }

        if (!trackingRightClick) {
            return;
        }

        // Both keys must remain physically held. A short tap is deliberately
        // not promoted to a channel session after the interaction callback.
        if (!client.options.keyUse.isDown() || !client.hasShiftDown()) {
            sendRelease();
            return;
        }

        heldTicks++;
        if (heldTicks >= 10 && (!channelRequestSent || heldTicks - lastHeartbeatTick >= 2)) {
            if (ClientPlayNetworking.canSend(LeylineReleasePayload.TYPE)) {
                ClientPlayNetworking.send(new LeylineReleasePayload(false));
                channelRequestSent = true;
                lastHeartbeatTick = heldTicks;
            }
        }
    }

    private static void sendRelease() {
        if (trackingRightClick && ClientPlayNetworking.canSend(LeylineReleasePayload.TYPE)) {
            ClientPlayNetworking.send(new LeylineReleasePayload(true));
        }
        trackingRightClick = false;
        channelRequestSent = false;
        heldTicks = 0;
        lastHeartbeatTick = 0;
    }
}
