package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Adds a rare Tailwind enchanted-book offer to a newly created Wandering Trader.
 *
 * The offer is rolled once per trader entity. The roll marker is stored as an
 * entity tag, while the offer itself is persisted by the vanilla merchant data.
 */
public final class TailwindTraderTrades {
    private static final ResourceKey<Enchantment> TAILWIND = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "tailwind")
    );

    private static final String ROLL_MARKER = "arcanevault:tailwind_offer_rolled";
    private static final float OFFER_CHANCE = 0.07F;
    private static final int OFFER_STOCK = 1;

    // Temporary balance value. The player-approved scope currently fixes
    // the 7% chance and one-stock offer, but not the final emerald price.
    private static final int PROVISIONAL_EMERALD_PRICE = 24;

    private TailwindTraderTrades() {
    }

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register(TailwindTraderTrades::onEntityLoad);
    }

    private static void onEntityLoad(Entity entity, ServerLevel level) {
        if (!(entity instanceof WanderingTrader trader) || entity.isLoadedFromDisk()) {
            return;
        }

        // Mark even failed rolls so an entity re-added during its lifetime
        // cannot receive repeated chances for the same offer.
        if (!trader.addTag(ROLL_MARKER)) {
            return;
        }

        if (level.getRandom().nextFloat() >= OFFER_CHANCE) {
            return;
        }

        addTailwindOffer(trader, level);
    }

    static float getOfferChance() {
        return OFFER_CHANCE;
    }

    private static void addTailwindOffer(WanderingTrader trader, ServerLevel level) {
        Holder<Enchantment> tailwind = level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(TAILWIND);

        ItemStack enchantedBook = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable storedEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        storedEnchantments.set(tailwind, 1);
        enchantedBook.set(DataComponents.STORED_ENCHANTMENTS, storedEnchantments.toImmutable());

        MerchantOffer offer = new MerchantOffer(
                new ItemCost(Items.EMERALD, PROVISIONAL_EMERALD_PRICE),
                enchantedBook,
                OFFER_STOCK,
                0,
                0.0F
        );

        // getOffers() initializes the vanilla offer list if it has not been
        // created yet. The list is saved by AbstractVillager with trader data.
        trader.getOffers().add(offer);
        ArcaneVault.LOGGER.debug("Added the Tailwind enchanted-book offer to a Wandering Trader.");
    }
}
