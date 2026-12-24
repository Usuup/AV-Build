package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.resources.Identifier;

public final class BroadworkClientInput {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork"));
    private static KeyMapping toggleKey;
    private static BlockPos lastMiningTarget;
    private static int missingTargetTicks;
    private static boolean wasMiningHeld;
    private BroadworkClientInput() {}

    public static void register() {
        // The KeyMapping object owns the live binding, including player remapping in Controls.
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.broadwork_toggle", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_LALT, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                if (client.player == null || client.level == null
                        || client.gui == null || client.gui.screen() != null) continue;
                boolean leftControlDown = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL);
                boolean rightControlDown = InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
                if (BroadworkService.shouldCycleOrientation(leftControlDown, rightControlDown)
                        && ClientPlayNetworking.canSend(BroadworkModeCyclePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkModeCyclePayload());
                } else if (!BroadworkService.shouldCycleOrientation(leftControlDown, rightControlDown)
                        && ClientPlayNetworking.canSend(BroadworkTogglePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkTogglePayload());
                }
            }

            boolean attackHeld = client.player != null && client.level != null
                    && client.gui != null && client.gui.screen() == null
                    && BroadworkClientState.isEnabled() && client.options.keyAttack.isDown();
            if (attackHeld && ClientPlayNetworking.canSend(BroadworkMiningHoldPayload.TYPE)) {
                if (client.hitResult instanceof BlockHitResult hit) {
                    BlockPos candidate = hit.getBlockPos().immutable();
                    if (lastMiningTarget == null || lastMiningTarget.equals(candidate)) {
                        lastMiningTarget = candidate;
                        missingTargetTicks = 0;
                    } else {
                        // Do not switch to an adjacent cell during vanilla's one-tick local
                        // break prediction; require a stable new target before resetting the plane.
                        missingTargetTicks++;
                        if (missingTargetTicks > 2) {
                            lastMiningTarget = candidate;
                            missingTargetTicks = 0;
                        }
                    }
                } else {
                    missingTargetTicks++;
                }
                // A one/two-tick grace handles vanilla's local single-block prediction while
                // the server sends the authoritative block correction after STOP_DESTROY_BLOCK.
                if (lastMiningTarget != null && missingTargetTicks <= 2) {
                    ClientPlayNetworking.send(new BroadworkMiningHoldPayload(true, lastMiningTarget));
                    wasMiningHeld = true;
                } else if (wasMiningHeld) {
                    sendMiningRelease();
                }
            } else if (wasMiningHeld) {
                sendMiningRelease();
            }
        });

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> clearMiningInputState());
    }

    private static void sendMiningRelease() {
        if (lastMiningTarget != null && ClientPlayNetworking.canSend(BroadworkMiningHoldPayload.TYPE)) {
            ClientPlayNetworking.send(new BroadworkMiningHoldPayload(false, lastMiningTarget));
        }
        clearMiningInputState();
    }

    private static void clearMiningInputState() {
        lastMiningTarget = null;
        missingTargetTicks = 0;
        wasMiningHeld = false;
    }
}
