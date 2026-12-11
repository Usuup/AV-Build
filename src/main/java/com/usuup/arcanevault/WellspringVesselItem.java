package com.usuup.arcanevault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;

/**
 * The persistent, non-stackable Wellspring Vessel.
 *
 * It intentionally extends plain Item, not ExperienceBottleItem, so it inherits
 * no projectile/throw behavior when the player right-clicks with it.
 */
public final class WellspringVesselItem extends Item {
    public static final Identifier ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "wellspring_vessel");
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);

    public static final WellspringVesselItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM,
            ID,
            new WellspringVesselItem(new Item.Properties().setId(ITEM_KEY).stacksTo(1))
    );

    private WellspringVesselItem(Item.Properties properties) {
        super(properties);
    }

    /** Forces class initialization and item registration. */
    public static void register() {
        // Registration is performed by the static initializer.
    }
}
