package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Server-level Leyline item overrides.
 *
 * The data-driven Leyline item tag supplies the initial vanilla default set.
 * Operators can add any damageable non-block item, including items from other
 * mods, or disable entries. The chosen state is shared by the whole server save
 * and persists across restarts.
 */
public final class LeylineItemFlexData extends SavedData {
    private static final Codec<LeylineItemFlexData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.STRING.listOf().optionalFieldOf("added_items", List.of())
                            .forGetter(data -> List.copyOf(data.addedItems)),
                    Codec.STRING.listOf().optionalFieldOf("removed_items", List.of())
                            .forGetter(data -> List.copyOf(data.removedItems))
            ).apply(instance, LeylineItemFlexData::new));

    private static final SavedDataType<LeylineItemFlexData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_item_flex"),
            LeylineItemFlexData::new,
            CODEC,
            null
    );

    private final Set<String> addedItems = new HashSet<>();
    private final Set<String> removedItems = new HashSet<>();
    private transient boolean runtimeInitialized;

    public LeylineItemFlexData() {
    }

    private LeylineItemFlexData(List<String> addedItems, List<String> removedItems) {
        if (addedItems != null) {
            this.addedItems.addAll(addedItems);
        }
        if (removedItems != null) {
            this.removedItems.addAll(removedItems);
        }
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> get(server).refreshRuntime(server));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LeylineItemFlexState.clear());
    }

    public static LeylineItemFlexData get(MinecraftServer server) {
        LeylineItemFlexData data = server.getDataStorage().computeIfAbsent(TYPE);
        if (!data.runtimeInitialized) {
            data.refreshRuntime(server);
        }
        return data;
    }

    public boolean addItem(ItemStack stack, MinecraftServer server) {
        if (!isSafeAddableItem(stack)) {
            return false;
        }

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (LeylineItemFlexState.isSupportedItemId(itemId) && !removedItems.contains(itemId)) {
            return false;
        }

        boolean changed = removedItems.remove(itemId);
        changed |= addedItems.add(itemId);
        if (changed) {
            setDirty();
            refreshRuntime(server);
        }
        return changed;
    }

    public boolean removeItem(ItemStack stack, MinecraftServer server) {
        if (!isSafeAddableItem(stack)) {
            return false;
        }

        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (!LeylineItemFlexState.isSupportedItemId(itemId)) {
            return false;
        }

        boolean changed = addedItems.remove(itemId);
        changed |= removedItems.add(itemId);
        if (changed) {
            setDirty();
            refreshRuntime(server);
        }
        return changed;
    }

    public void refreshRuntime(MinecraftServer server) {
        Set<String> effectiveItems = new HashSet<>();
        var itemLookup = server.registryAccess().lookupOrThrow(Registries.ITEM);
        itemLookup.getOrThrow(LeylineEnchantment.SUPPORTED_ITEMS).stream()
                .map(Holder::value)
                .filter(item -> isSafeAddableItem(new ItemStack(item)))
                .map(BuiltInRegistries.ITEM::getKey)
                .map(Identifier::toString)
                .forEach(effectiveItems::add);

        for (String itemId : addedItems) {
            Identifier id = Identifier.tryParse(itemId);
            if (id != null) {
                BuiltInRegistries.ITEM.getOptional(id)
                        .filter(item -> isSafeAddableItem(new ItemStack(item)))
                        .ifPresent(item -> effectiveItems.add(itemId));
            }
        }
        effectiveItems.removeAll(removedItems);

        LeylineItemFlexState.update(effectiveItems);
        runtimeInitialized = true;
    }

    public List<String> getEffectiveItemIds() {
        return LeylineItemFlexState.snapshot();
    }

    /**
     * Accept every durability-bearing item except BlockItems.
     *
     * There is deliberately no category or tag allowlist here: vanilla swords,
     * armor, tools, utility equipment, and registered modded items all follow
     * the same eligibility rule. The static tag is only the default starting set.
     */
    public static boolean isSafeAddableItem(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && stack.isDamageableItem()
                && !(stack.getItem() instanceof BlockItem);
    }
}
