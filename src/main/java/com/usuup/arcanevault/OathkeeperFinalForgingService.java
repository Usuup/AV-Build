package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.UUID;

/** Server-authoritative, one-time Stage 4 final forging transaction. */
public final class OathkeeperFinalForgingService {
    private static final String FORGED_MARKER = "arcanevault:stage4_ascended";
    private static final String SIGIL_WEAPON = "OathboundWeaponUUID";
    private static final String SIGIL_OWNER = "OathboundOwnerUUID";
    private static final Set<net.minecraft.world.Container> FURNACE_CONTAINERS =
            Collections.newSetFromMap(new WeakHashMap<>());

    private OathkeeperFinalForgingService() {}

    public static void register() {
        // Register before Stage 3 so a valid Sigil takes priority over the old arena entry interaction.
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                    || !AlveusRepairService.isAnvilState(world.getBlockState(hit.getBlockPos()))
                    || !OathboundService.isOathbound(player.getMainHandItem())) {
                return InteractionResult.PASS;
            }
            if (world.isClientSide()) return InteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;

            ItemStack sword = serverPlayer.getMainHandItem();
            if (isStage4Forged(serverPlayer, sword)) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "This Oathbound Sword has already reached the pinnacle of its forging: Oathstrike V is permanent.")
                        .withStyle(ChatFormatting.GOLD));
                return InteractionResult.SUCCESS;
            }

            int sigilSlot = findBoundSigilSlot(serverPlayer, OathboundService.getWeaponUuid(sword),
                    serverPlayer.getUUID());
            if (sigilSlot < 0) {
                if (hasAnySigil(serverPlayer)) {
                    serverPlayer.sendSystemMessage(Component.literal(
                            "The Oathkeeper's Sigil does not belong to this sword and its registered owner.")
                            .withStyle(ChatFormatting.RED));
                    return InteractionResult.SUCCESS;
                }
                // No Sigil: preserve the Stage 3 Knight's Trial interaction.
                return InteractionResult.PASS;
            }

            performFinalForging(serverPlayer, sword, sigilSlot, hit.getBlockPos());
            return InteractionResult.SUCCESS;
        });
    }

    private static boolean performFinalForging(ServerPlayer player, ItemStack sword, int sigilSlot,
                                                 net.minecraft.core.BlockPos effectPos) {
        if (!OathboundService.isOwnedSword(player, sword)) {
            player.sendSystemMessage(Component.literal(
                    "Only the registered owner may perform the final forging of this Oathbound Sword.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        UUID weaponId = OathboundService.getWeaponUuid(sword);
        OathboundSavedData saved = OathboundSavedData.get(player.level().getServer());
        OathkeeperStage3SavedData stage3 = OathkeeperStage3SavedData.get(player.level().getServer());
        if (weaponId == null || !saved.isStage3Ready(weaponId) || !stage3.hasClaimedSigil(weaponId)) {
            player.sendSystemMessage(Component.literal(
                    "The five Stage 2 oaths and a completed Stage 3 victory must belong to this exact sword UUID.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (OathstrikeEnchantment.getLevel(sword) != OathstrikeEnchantment.MAX_LEVEL - 1) {
            player.sendSystemMessage(Component.literal(
                    "Final Forging requires Oathstrike IV on the registered Oathbound Sword.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (sigilSlot < 0 || sigilSlot >= player.getInventory().getContainerSize()
                || findBoundSigilSlot(player, weaponId, player.getUUID()) != sigilSlot) {
            player.sendSystemMessage(Component.literal(
                    "The Oathkeeper's Sigil does not belong to this sword and its registered owner.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        ItemStack consumed = player.getInventory().removeItem(sigilSlot, 1);
        if (consumed.isEmpty() || !isProtectedSigil(consumed)) {
            player.sendSystemMessage(Component.literal(
                    "The bound Sigil could not be consumed. The forging transaction was cancelled.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        if (!saved.markStage4Forged(player.getUUID(), weaponId)) {
            player.getInventory().setItem(sigilSlot, consumed);
            player.getInventory().setChanged();
            player.sendSystemMessage(Component.literal(
                    "This sword has already been ascended, or its owner record no longer matches.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                sword.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        enchantments.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());

        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean(FORGED_MARKER, true);
            tag.putString(OathboundService.WEAPON_STATE, "ascended");
        });
        applyAscendedLore(sword);
        player.getInventory().setChanged();

        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, effectPos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.4F, 0.75F);
        level.playSound(null, effectPos, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 0.8F, 1.25F);
        level.sendParticles(ParticleTypes.WAX_ON, effectPos.getX() + 0.5D, effectPos.getY() + 1.0D,
                effectPos.getZ() + 0.5D, 36, 0.65D, 0.45D, 0.65D, 0.08D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, effectPos.getX() + 0.5D, effectPos.getY() + 1.0D,
                effectPos.getZ() + 0.5D, 18, 0.45D, 0.35D, 0.45D, 0.025D);
        level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 1.0D,
                player.getZ(), 24, 0.5D, 0.7D, 0.5D, 0.12D);
        player.sendSystemMessage(Component.literal(
                "FINAL FORGING COMPLETE — Oathstrike V is now permanently ascended.")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        return true;
    }

    static boolean performFinalForgingForGameTest(ServerPlayer player, int sigilSlot) {
        return player != null && performFinalForging(player, player.getMainHandItem(), sigilSlot, player.blockPosition());
    }

    public static void registerFurnaceContainer(net.minecraft.world.Container container) {
        if (container != null) FURNACE_CONTAINERS.add(container);
    }

    public static boolean isFurnaceContainer(net.minecraft.world.Container container) {
        return container != null && FURNACE_CONTAINERS.contains(container);
    }

    public static boolean isProtectedSigil(ItemStack stack) {
        return OathkeeperStage3Service.isProtectedSigil(stack) && stack.is(Items.NETHER_STAR);
    }

    public static boolean containsProtectedSigil(net.minecraft.world.Container input) {
        if (input == null) return false;
        for (int slot = 0; slot < input.getContainerSize(); slot++) {
            if (isProtectedSigil(input.getItem(slot))) return true;
        }
        return false;
    }

    public static boolean isStage4Forged(ServerPlayer player, ItemStack sword) {
        if (player == null || sword == null || sword.isEmpty()) return false;
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        if (weaponId == null) return false;
        CustomData custom = sword.get(DataComponents.CUSTOM_DATA);
        boolean marked = custom != null && custom.copyTag().getBooleanOr(FORGED_MARKER, false);
        return marked || OathboundSavedData.get(player.level().getServer()).isStage4Forged(weaponId);
    }

    private static boolean hasAnySigil(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (OathkeeperStage3Service.isProtectedSigil(player.getInventory().getItem(slot))) return true;
        }
        return OathkeeperStage3Service.isProtectedSigil(player.getOffhandItem());
    }

    private static int findBoundSigilSlot(ServerPlayer player, UUID weaponId, UUID ownerId) {
        if (weaponId == null || ownerId == null) return -1;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!OathkeeperStage3Service.isProtectedSigil(stack) || !stack.is(Items.NETHER_STAR)) continue;
            CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
            if (custom == null) continue;
            var tag = custom.copyTag();
            String boundOwner = tag.getStringOr(SIGIL_OWNER, "");
            if (weaponId.toString().equals(tag.getStringOr(SIGIL_WEAPON, ""))
                    && (boundOwner.isEmpty() || ownerId.toString().equals(boundOwner))) return slot;
        }
        return -1;
    }

    private static void applyAscendedLore(ItemStack sword) {
        List<Component> lore = new ArrayList<>();
        ItemLore oldLore = sword.get(DataComponents.LORE);
        if (oldLore != null) {
            for (Component line : oldLore.lines()) {
                String plain = line.getString();
                if (!plain.startsWith("Oathbound (") && !plain.startsWith("Stage 4")
                        && !plain.startsWith("Oathstrike V —")) lore.add(line);
            }
        }
        lore.add(Component.literal("Oathbound (Stage 4 — Ascended)").withStyle(ChatFormatting.GOLD));
        lore.add(Component.literal("Oathstrike V — Permanent").withStyle(ChatFormatting.LIGHT_PURPLE));
        sword.set(DataComponents.LORE, new ItemLore(lore));
        sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }
}