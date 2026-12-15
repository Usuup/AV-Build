package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** World-persistent identity registry for all Oathbound weapon paths. */
public final class OathboundSavedData extends SavedData {
    private static final Codec<WeaponRecord> WEAPON_RECORD_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("weapon_type").forGetter(WeaponRecord::weaponType),
            Codec.STRING.fieldOf("state").forGetter(WeaponRecord::state),
            Codec.LONG.optionalFieldOf("created_at", 0L).forGetter(WeaponRecord::createdAt)
    ).apply(instance, WeaponRecord::new));

    private static final Codec<Map<String, WeaponRecord>> WEAPONS_CODEC =
            Codec.unboundedMap(Codec.STRING, WEAPON_RECORD_CODEC);
    private static final Codec<Map<String, List<ItemStack>>> PENDING_CODEC =
            Codec.unboundedMap(Codec.STRING, ItemStack.CODEC.listOf());

    private static final Codec<OathboundSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            WEAPONS_CODEC.optionalFieldOf("weapons", Map.of()).forGetter(data -> data.weapons),
            PENDING_CODEC.optionalFieldOf("pending_soulbound", Map.of()).forGetter(data -> data.pendingSoulbound)
    ).apply(instance, OathboundSavedData::new));

    public static final SavedDataType<OathboundSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathbound_registry"),
            OathboundSavedData::new,
            CODEC,
            null
    );

    private final Map<String, WeaponRecord> weapons;
    private final Map<String, List<ItemStack>> pendingSoulbound;

    public OathboundSavedData() {
        this(new HashMap<>(), new HashMap<>());
    }

    private OathboundSavedData(Map<String, WeaponRecord> weapons, Map<String, List<ItemStack>> pendingSoulbound) {
        this.weapons = new HashMap<>(weapons);
        this.pendingSoulbound = new HashMap<>();
        pendingSoulbound.forEach((key, stacks) -> this.pendingSoulbound.put(
                key, stacks.stream().filter(stack -> stack != null && !stack.isEmpty()).map(ItemStack::copy).toList()));
    }

    public static OathboundSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean registerWeapon(UUID id, String weaponType, long createdAt) {
        String key = id.toString();
        if (weapons.containsKey(key)) {
            return false;
        }
        weapons.put(key, new WeaponRecord(weaponType, "oathbound_unawakened", createdAt));
        setDirty();
        return true;
    }

    public boolean containsWeapon(UUID id) {
        return weapons.containsKey(id.toString());
    }

    public WeaponRecord getWeapon(UUID id) {
        return weapons.get(id.toString());
    }

    public int getWeaponCount() {
        return weapons.size();
    }

    public void queueSoulbound(UUID playerId, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        pendingSoulbound.computeIfAbsent(playerId.toString(), ignored -> new ArrayList<>()).add(stack.copy());
        setDirty();
    }

    public List<ItemStack> takePendingSoulbound(UUID playerId) {
        List<ItemStack> pending = pendingSoulbound.remove(playerId.toString());
        if (pending == null || pending.isEmpty()) {
            return List.of();
        }
        setDirty();
        return pending.stream().map(ItemStack::copy).toList();
    }

    public void markDirty() {
        setDirty();
    }

    public record WeaponRecord(String weaponType, String state, long createdAt) {
    }
}
