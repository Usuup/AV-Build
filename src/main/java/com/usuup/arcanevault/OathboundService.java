package com.usuup.arcanevault;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative Stage 1 Oathbound identity, forging, and Soulbound rules. */
public final class OathboundService {
    public static final int FIRST_FORGING_XP_COST = 200;

    public static final String HEIRLOOM_MARKER = "arcanevault:oathkeeper_heirloom";
    public static final String WEAPON_MARKER = "arcanevault:oathbound_weapon";
    public static final String WEAPON_UUID = "arcanevault:oathbound_uuid";
    public static final String WEAPON_STATE = "arcanevault:oathbound_state";

    private static final String OATHBOUND_STATE = "unawakened";

    private OathboundService() {
    }

    public static ItemStack createHeirloom() {
        return OathkeepersHeirloomItem.createStack();
    }

    public static boolean isMarkedHeirloom(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        if (stack.is(OathkeepersHeirloomItem.INSTANCE)) return true;
        if (!stack.is(Items.ECHO_SHARD)) return false;
        CustomData legacy = stack.get(DataComponents.CUSTOM_DATA);
        return legacy != null && legacy.copyTag().getBooleanOr(HEIRLOOM_MARKER, false);
    }

    public static boolean isEligibleSword(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.is(Items.DIAMOND_SWORD) || stack.is(Items.NETHERITE_SWORD));
    }

    public static boolean hasOathboundState(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        CompoundTag tag = data.copyTag();
        return tag.contains(WEAPON_MARKER) || tag.contains(WEAPON_UUID) || tag.contains(WEAPON_STATE);
    }

    public static boolean isOathbound(ItemStack stack) {
        if (!isEligibleSword(stack)) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        CompoundTag tag = data.copyTag();
        String state = tag.getStringOr(WEAPON_STATE, "");
        if (!tag.getBooleanOr(WEAPON_MARKER, false)
                || !(OATHBOUND_STATE.equals(state) || "ascended".equals(state))) {
            return false;
        }
        try {
            UUID.fromString(tag.getStringOr(WEAPON_UUID, ""));
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    public static UUID getWeaponUuid(ItemStack stack) {
        if (!isOathbound(stack)) {
            return null;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        try {
            return UUID.fromString(data.copyTag().getStringOr(WEAPON_UUID, ""));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * Privileged test/admin initialization. Only an unmarked Diamond or Netherite
     * Sword can receive a new identity; existing marked identities are never replaced.
     */
    public static UUID initializeOathboundForAdmin(ServerPlayer player) {
        if (player == null || player.isRemoved() || !isEligibleSword(player.getMainHandItem())) {
            return null;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        OathboundSavedData registry = OathboundSavedData.get(server);
        claimLegacyOathboundInInventory(player, registry);
        if (isOathbound(stack)) {
            UUID existing = getWeaponUuid(stack);
            OathboundSavedData.WeaponRecord record = registry.getWeapon(existing);
            return record != null && "sword".equals(record.weaponType())
                    && registry.claimLegacyWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, existing) ? existing
                    : registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, existing) ? existing : null;
        }
        if (hasOathboundState(stack)) {
            return null;
        }
        UUID weaponId;
        do {
            weaponId = UUID.randomUUID();
        } while (registry.containsWeapon(weaponId));
        if (!registry.registerWeapon(weaponId, OathboundSavedData.WeaponCategory.SWORD, player.getUUID(), player.level().getGameTime())) {
            return null;
        }
        final UUID assignedId = weaponId;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(WEAPON_MARKER, true);
            tag.putString(WEAPON_UUID, assignedId.toString());
            tag.putString(WEAPON_STATE, OATHBOUND_STATE);
        });
        applyOathboundVisual(stack, assignedId);
        registry.markDirty();
        return assignedId;
    }

 
    private static void claimLegacyOathboundInInventory(ServerPlayer player, OathboundSavedData registry) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            claimLegacySword(player, player.getInventory().getItem(slot), registry);
        }
        for (int slot = 0; slot < player.getEnderChestInventory().getContainerSize(); slot++) {
            claimLegacySword(player, player.getEnderChestInventory().getItem(slot), registry);
        }
    }

    private static void claimLegacySword(ServerPlayer player, ItemStack candidate, OathboundSavedData registry) {
        UUID id = getWeaponUuid(candidate);
        if (id == null) return;
        OathboundSavedData.WeaponRecord record = registry.getWeapon(id);
        if (record != null && "sword".equals(record.weaponType())) {
            registry.claimLegacyWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id);
        }
    }

    public static boolean isOwnedSword(ServerPlayer player, ItemStack stack) {
        if (player == null || player.isRemoved() || !isOathbound(stack)) return false;
        UUID id = getWeaponUuid(stack);
        if (id == null) return false;
        OathboundSavedData registry = OathboundSavedData.get(player.level().getServer());
        OathboundSavedData.WeaponRecord record = registry.getWeapon(id);
        if (record == null || !"sword".equals(record.weaponType())) return false;
        // Ownership is UUID-based, not hand/slot-based. This also validates stacks while
        // they are carried, moved through hotbar/offhand, or temporarily inside an Anvil menu.
        if (!registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id)
                && !registry.claimLegacyWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id)) return false;
        return registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id);
    }

    public static boolean hasOwnedSwordInInventory(ServerPlayer player, UUID weaponId) {
        if (player == null || weaponId == null) return false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (weaponId.equals(getWeaponUuid(stack)) && isOwnedSword(player, stack)) return true;
        }
        return false;
    }

    public static int resetForgeHistory(ServerPlayer player) {
        if (player == null || player.isRemoved()) return 0;
        OathboundSavedData registry = OathboundSavedData.get(player.level().getServer());
        claimLegacyOathboundInInventory(player, registry);
        Set<UUID> owned = new java.util.HashSet<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            UUID id = getWeaponUuid(stack);
            if (id != null && registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id)) {
                owned.add(id);
                stripOathboundIdentity(stack);
            }
        }
        for (int slot = 0; slot < player.getEnderChestInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getEnderChestInventory().getItem(slot);
            UUID id = getWeaponUuid(stack);
            if (id != null && registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, id)) {
                owned.add(id);
                stripOathboundIdentity(stack);
            }
        }
        int removed = registry.resetForgeHistory(player.getUUID());
        player.getInventory().setChanged();
        player.getEnderChestInventory().setChanged();
        return Math.max(removed, owned.size());
    }

    private static void stripOathboundIdentity(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove(WEAPON_MARKER);
            tag.remove(WEAPON_UUID);
            tag.remove(WEAPON_STATE);
        });
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        if (name != null && "Oathbound Sword".equals(name.getString())) stack.remove(DataComponents.CUSTOM_NAME);
        ItemLore oldLore = stack.get(DataComponents.LORE);
        if (oldLore != null) {
            List<Component> retained = oldLore.lines().stream()
                    .filter(line -> !line.getString().startsWith("Oathbound (Unawakened)")
                            && !line.getString().startsWith("UUID: "))
                    .toList();
            if (retained.isEmpty()) stack.remove(DataComponents.LORE);
            else stack.set(DataComponents.LORE, new ItemLore(retained));
        }
        stack.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
    }

    public static ItemStack createFirstForgingPreview(ItemStack target) {
        if (!isEligibleSword(target) || hasOathboundState(target)) {
            return ItemStack.EMPTY;
        }
        ItemStack preview = target.copy();
        applyOathboundVisual(preview, null);
        return preview;
    }

    public static boolean canTakeFirstForging(net.minecraft.world.entity.player.Player player,
                                               ItemStack target, ItemStack heirloom) {
        if (player == null || player.isRemoved() || player.isSpectator()
                || !isEligibleSword(target) || hasOathboundState(target)
                || !isMarkedHeirloom(heirloom)) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            MinecraftServer server = serverPlayer.level().getServer();
            if (server == null) return false;
            OathboundSavedData registry = OathboundSavedData.get(server);
            claimLegacyOathboundInInventory(serverPlayer, registry);
        }
        return player.getAbilities().instabuild || player.experienceLevel >= FIRST_FORGING_XP_COST;
    }

    /**
     * Commits the identity only after the Anvil result is actually taken.
     * Vanilla AnvilMenu.onTake subsequently charges XP and consumes the inputs.
     */
    public static boolean commitFirstForging(ServerPlayer player, ItemStack targetInput,
                                               ItemStack heirloomInput, ItemStack output) {
        if (!canTakeFirstForging(player, targetInput, heirloomInput)
                || output == null || output.isEmpty() || !isEligibleSword(output)
                || hasOathboundState(output)) {
            return false;
        }

        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }

        OathboundSavedData registry = OathboundSavedData.get(server);
        UUID weaponId;
        do {
            weaponId = UUID.randomUUID();
        } while (registry.containsWeapon(weaponId));

        if (!registry.registerWeapon(weaponId, OathboundSavedData.WeaponCategory.SWORD, player.getUUID(), player.level().getGameTime())) {
            return false;
        }

        final UUID committedWeaponId = weaponId;
        CustomData.update(DataComponents.CUSTOM_DATA, output, tag -> {
            tag.putBoolean(WEAPON_MARKER, true);
            tag.putString(WEAPON_UUID, committedWeaponId.toString());
            tag.putString(WEAPON_STATE, OATHBOUND_STATE);
        });
        applyOathboundVisual(output, committedWeaponId);

        // AnvilMenu.onTake performs the exact 200-level debit and consumes one
        // additional-slot item after this identity commit, preserving vanilla
        // Anvil durability, sound, and input-slot behavior.
        registry.markDirty();
        awardFirstVow(player);
        return true;
    }

    private static void applyOathboundVisual(ItemStack stack, UUID weaponId) {
        stack.set(DataComponents.CUSTOM_NAME,
                Component.literal("Oathbound Sword").withStyle(ChatFormatting.GOLD).withStyle(style -> style.withItalic(false)));

        List<Component> lore = new ArrayList<>();
        ItemLore oldLore = stack.get(DataComponents.LORE);
        if (oldLore != null) {
            for (Component line : oldLore.lines()) {
                String plain = line.getString();
                if (!plain.startsWith("Oathbound (Unawakened)") && !plain.startsWith("UUID:")) {
                    lore.add(line);
                }
            }
        }
        lore.add(Component.literal("Oathbound (Unawakened)").withStyle(ChatFormatting.GRAY));
        if (weaponId != null) {
            lore.add(Component.literal("UUID: " + weaponId).withStyle(ChatFormatting.DARK_GRAY));
        }
        stack.set(DataComponents.LORE, new ItemLore(lore));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
    }

    /** Preserve the Oathbound identity when a Diamond Sword is upgraded in a Smithing Table. */
    public static void copyIdentity(ItemStack source, ItemStack destination) {
        if (!isOathbound(source) || !isEligibleSword(destination)) {
            return;
        }
        CustomData data = source.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CustomData.update(DataComponents.CUSTOM_DATA, destination, tag -> tag.merge(data.copyTag()));
        }
        Component customName = source.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            destination.set(DataComponents.CUSTOM_NAME, customName);
        }
        ItemLore lore = source.get(DataComponents.LORE);
        if (lore != null) {
            destination.set(DataComponents.LORE, lore);
        }
        Boolean glint = source.get(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
        if (glint != null) {
            destination.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, glint);
        }
    }

    public static void captureSoulbound(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        Inventory inventory = player.getInventory();
        OathboundSavedData registry = OathboundSavedData.get(server);
        boolean changed = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (isOathbound(stack)) {
                registry.queueSoulbound(player.getUUID(), stack);
                inventory.setItem(slot, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            inventory.setChanged();
            registry.markDirty();
        }
    }

    public static void deliverRewardItems(MinecraftServer server, UUID playerId, ServerPlayer onlinePlayer, List<ItemStack> rewards) {
        if (server == null || playerId == null || rewards == null || rewards.isEmpty()) return;
        OathboundSavedData registry = OathboundSavedData.get(server);
        for (ItemStack reward : rewards) {
            if (reward == null || reward.isEmpty()) continue;
            ItemStack remaining = reward.copy();
            if (onlinePlayer != null && onlinePlayer.isAlive() && onlinePlayer.level().getServer() == server) {
                var inventory = onlinePlayer.getInventory();
                while (!remaining.isEmpty()) {
                    int emptySlot = -1;
                    for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                        if (inventory.getItem(slot).isEmpty()) {
                            emptySlot = slot;
                            break;
                        }
                    }
                    if (emptySlot < 0) break;
                    int moveCount = Math.min(remaining.getCount(), remaining.getMaxStackSize());
                    inventory.setItem(emptySlot, remaining.split(moveCount));
                }
                inventory.setChanged();
            }
            if (!remaining.isEmpty()) registry.queueSoulbound(playerId, remaining);
        }
    }

    public static void restoreSoulbound(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        OathboundSavedData registry = OathboundSavedData.get(server);
        List<ItemStack> pending = registry.takePendingSoulbound(player.getUUID());
        if (pending.isEmpty()) {
            return;
        }
        for (ItemStack stack : pending) {
            UUID weaponId = getWeaponUuid(stack);
            if (weaponId != null && hasWeaponUuidInInventory(player, weaponId)) {
                discardDuplicateWorldDrops(server, weaponId);
                continue;
            }
            if (!player.getInventory().add(stack.copy())) {
                registry.queueSoulbound(player.getUUID(), stack);
            } else if (weaponId != null) {
                discardDuplicateWorldDrops(server, weaponId);
            }
        }
        registry.markDirty();
    }

    public static boolean mayPickupOathbound(ServerPlayer player, ItemStack stack) {
        if (player == null || !isOathbound(stack)) return true;
        UUID weaponId = getWeaponUuid(stack);
        MinecraftServer server = player.level().getServer();
        if (weaponId == null || server == null) return true;
        UUID owner = OathboundSavedData.get(server).getWeaponOwner(weaponId);
        return owner == null || owner.equals(player.getUUID());
    }

    public static boolean hasWeaponUuidInInventory(ServerPlayer player, UUID weaponId) {
        if (player == null || weaponId == null) return false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (weaponId.equals(getWeaponUuid(player.getInventory().getItem(slot)))) return true;
        }
        return false;
    }

    private static void discardDuplicateWorldDrops(MinecraftServer server, UUID weaponId) {
        if (server == null || weaponId == null) return;
        for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
            for (net.minecraft.world.entity.Entity entity : level.getAllEntities()) {
                if (entity instanceof net.minecraft.world.entity.item.ItemEntity item
                        && weaponId.equals(getWeaponUuid(item.getItem()))) item.discard();
            }
        }
    }

    private static void awardFirstVow(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder advancement = server.getAdvancements().get(
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "the_first_vow"));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "first_forging_committed");
        }
    }
}
