package com.usuup.arcanevault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The persistent, non-stackable vessel used by the Wellspring Talent. */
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

    /**
     * The Vessel deliberately remains a plain Item rather than an ExperienceBottleItem.
     * Right-clicking it must never launch it like a vanilla Experience Bottle.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }

    /** Forces class initialization and item registration. */
    public static void register() {
        // Registration is performed by the static initializer.
    }
}
