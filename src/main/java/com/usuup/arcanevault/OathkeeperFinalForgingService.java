package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Server-authoritative, one-time Stage 4 final forging transaction. */
public final class OathkeeperFinalForgingService {
    private static final String FORGED_MARKER = "arcanevault:stage4_ascended";
    private static final String SIGIL_WEAPON = "OathboundWeaponUUID";
    private static final String SIGIL_OWNER = "OathboundOwnerUUID";

    private OathkeeperFinalForgingService() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) ->
                tryHandleAnvilInteraction(player, world, hit.getBlockPos(), hand));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));
    }

    /** Shared by UseBlockCallback and the AnvilBlock mixin so modded block-use order cannot bypass forging. */
    public static InteractionResult tryHandleAnvilInteraction(Player player, Level world, BlockPos pos,
                                                               InteractionHand hand) {
        if (player == null || world == null || pos == null || hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown() || !AlveusRepairService.isAnvilState(world.getBlockState(pos))
                || !OathboundService.isOathbound(player.getMainHandItem())) return InteractionResult.PASS;
        if (world.isClientSide()) {
            if (isMarkedAscended(player.getMainHandItem()) || hasAnySigil(player)) return InteractionResult.SUCCESS;
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (isStage4Forged(serverPlayer, serverPlayer.getMainHandItem())) {
            serverPlayer.sendSystemMessage(Component.literal("This Oathbound Sword has already reached its pinnacle: Oathstrike V is permanent.").withStyle(ChatFormatting.GOLD));
            return InteractionResult.SUCCESS;
        }
        if (!hasAnySigil(serverPlayer)) return InteractionResult.PASS;
        handleForgeAttempt(serverPlayer, pos);
        return InteractionResult.SUCCESS;
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("forge")
                        .then(Commands.literal("final").executes(context -> forgeFinalCommand(context.getSource())))));
    }

    private static int forgeFinalCommand(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos anvil = findNearbyAnvil(player);
        if (anvil == null) {
            source.sendFailure(Component.literal("A vanilla Anvil must be within 5 blocks to perform Final Forging."));
            return 0;
        }
        return handleForgeAttempt(player, anvil) ? 1 : 0;
    }

    private static BlockPos findNearbyAnvil(ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        BlockPos best = null;
        double bestDistance = 25.0001D;
        for (int dx = -5; dx <= 5; dx++) for (int dy = -5; dy <= 5; dy++) for (int dz = -5; dz <= 5; dz++) {
            if (dx * dx + dy * dy + dz * dz > 25) continue;
            BlockPos pos = origin.offset(dx, dy, dz);
            if (!player.level().hasChunkAt(pos) || !AlveusRepairService.isAnvilState(player.level().getBlockState(pos))) continue;
            double distance = player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (distance <= 25.0D && distance < bestDistance) { best = pos; bestDistance = distance; }
        }
        return best;
    }

    private static boolean handleForgeAttempt(ServerPlayer player, BlockPos effectPos) {
        ItemStack sword = player.getMainHandItem();
        if (!OathboundService.isOwnedSword(player, sword)) {
            player.sendSystemMessage(Component.literal("Only the registered owner may perform the final forging of this Oathbound Sword.").withStyle(ChatFormatting.RED));
            return false;
        }
        if (isStage4Forged(player, sword)) {
            player.sendSystemMessage(Component.literal("This Oathbound Sword has already reached its pinnacle: Oathstrike V is permanent.").withStyle(ChatFormatting.GOLD));
            return false;
        }
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        int sigilSlot = findBoundSigilSlot(player, weaponId, player.getUUID());
        if (sigilSlot < 0) {
            player.sendSystemMessage(Component.literal(hasAnySigil(player)
                    ? "The Oathkeeper's Sigil does not match this sword UUID and registered owner."
                    : "A bound Oathkeeper's Sigil is required for Final Forging.").withStyle(ChatFormatting.RED));
            return false;
        }
        return performFinalForging(player, sword, sigilSlot, effectPos);
    }

    private static boolean performFinalForging(ServerPlayer player, ItemStack sword, int sigilSlot,
                                               BlockPos effectPos) {
        if (!OathboundService.isEligibleSword(sword) || !OathboundService.isOwnedSword(player, sword)) return false;
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        OathboundSavedData saved = OathboundSavedData.get(player.level().getServer());
        OathkeeperStage3SavedData stage3 = OathkeeperStage3SavedData.get(player.level().getServer());
        if (weaponId == null || !saved.isStage3Ready(weaponId) || !stage3.hasClaimedSigil(weaponId)) {
            player.sendSystemMessage(Component.literal("All five Stage 2 oaths and a Stage 3 victory must belong to this exact sword UUID.").withStyle(ChatFormatting.RED));
            return false;
        }
        if (OathstrikeEnchantment.getLevel(sword) != OathstrikeEnchantment.MAX_LEVEL - 1) {
            player.sendSystemMessage(Component.literal("Final Forging requires Oathstrike IV on the registered Oathbound Sword.").withStyle(ChatFormatting.RED));
            return false;
        }
        if (isStage4Forged(player, sword) || sigilSlot < 0 || sigilSlot >= player.getInventory().getContainerSize()
                || findBoundSigilSlot(player, weaponId, player.getUUID()) != sigilSlot) {
            player.sendSystemMessage(Component.literal("The Sigil or sword ownership validation failed; nothing was consumed.").withStyle(ChatFormatting.RED));
            return false;
        }

        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                sword.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        ItemStack consumed = player.getInventory().removeItem(sigilSlot, 1);
        if (consumed.isEmpty() || !isProtectedSigil(consumed)) {
            if (!consumed.isEmpty()) player.getInventory().setItem(sigilSlot, consumed);
            player.sendSystemMessage(Component.literal("The bound Sigil could not be consumed; forging was cancelled.").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!saved.markStage4Forged(player.getUUID(), weaponId)) {
            player.getInventory().setItem(sigilSlot, consumed);
            player.getInventory().setChanged();
            player.sendSystemMessage(Component.literal("This sword is already ascended or its owner record no longer matches.").withStyle(ChatFormatting.RED));
            return false;
        }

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
        player.sendSystemMessage(Component.literal("FINAL FORGING COMPLETE — Oathstrike V is now permanently ascended.")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        return true;
    }

    static boolean performFinalForgingForGameTest(ServerPlayer player, int sigilSlot) {
        return player != null && performFinalForging(player, player.getMainHandItem(), sigilSlot, player.blockPosition());
    }

    public static boolean isProtectedSigil(ItemStack stack) {
        if (OathkeepersSigilItem.isBoundSigil(stack)) return true;
        if (stack == null || stack.isEmpty() || !stack.is(net.minecraft.world.item.Items.NETHER_STAR)) return false;
        CustomData legacy = stack.get(DataComponents.CUSTOM_DATA);
        return legacy != null && legacy.copyTag().getBooleanOr(OathkeepersSigilItem.MARKER, false);
    }

    public static boolean containsProtectedSigil(net.minecraft.world.Container input) {
        if (input == null) return false;
        for (int slot = 0; slot < input.getContainerSize(); slot++) if (isProtectedSigil(input.getItem(slot))) return true;
        return false;
    }

    private static boolean isMarkedAscended(ItemStack sword) {
        if (sword == null || sword.isEmpty()) return false;
        CustomData custom = sword.get(DataComponents.CUSTOM_DATA);
        return custom != null && custom.copyTag().getBooleanOr(FORGED_MARKER, false);
    }

    public static boolean isStage4Forged(ServerPlayer player, ItemStack sword) {
        if (player == null || sword == null || sword.isEmpty()) return false;
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        if (weaponId == null) return false;
        CustomData custom = sword.get(DataComponents.CUSTOM_DATA);
        boolean marked = custom != null && custom.copyTag().getBooleanOr(FORGED_MARKER, false);
        return marked || OathboundSavedData.get(player.level().getServer()).isStage4Forged(weaponId);
    }

    private static boolean hasAnySigil(Player player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            if (isProtectedSigil(player.getInventory().getItem(slot))) return true;
        return isProtectedSigil(player.getOffhandItem());
    }

    private static int findBoundSigilSlot(ServerPlayer player, UUID weaponId, UUID ownerId) {
        if (weaponId == null || ownerId == null) return -1;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!isProtectedSigil(stack)) continue;
            CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
            if (custom == null) continue;
            var tag = custom.copyTag();
            if (weaponId.toString().equals(tag.getStringOr(SIGIL_WEAPON, ""))
                    && ownerId.toString().equals(tag.getStringOr(SIGIL_OWNER, ""))) return slot;
        }
        return -1;
    }

    private static void applyAscendedLore(ItemStack sword) {
        List<Component> lore = new ArrayList<>();
        ItemLore oldLore = sword.get(DataComponents.LORE);
        if (oldLore != null) for (Component line : oldLore.lines()) {
            String plain = line.getString();
            if (!plain.startsWith("Oathbound (") && !plain.startsWith("Stage 4") && !plain.startsWith("Oathstrike V —")) lore.add(line);
        }
        lore.add(Component.literal("Oathbound (Stage 4 — Ascended)").withStyle(ChatFormatting.GOLD));
        lore.add(Component.literal("Oathstrike V — Permanent").withStyle(ChatFormatting.LIGHT_PURPLE));
        sword.set(DataComponents.LORE, new ItemLore(lore));
        sword.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }
}
