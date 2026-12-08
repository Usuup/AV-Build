package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class LeylineItemFlexCommands {
    private LeylineItemFlexCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("leyline")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("add").executes(context -> add(context.getSource())))
                .then(Commands.literal("remove").executes(context -> remove(context.getSource())))
                .then(Commands.literal("reload").executes(context -> reload(context.getSource()))));
    }

    private static int list(CommandSourceStack source) {
        LeylineItemFlexData data = LeylineItemFlexData.get(source.getServer());
        List<String> itemIds = data.getEffectiveItemIds();
        source.sendSuccess(() -> Component.translatable(
                "message.arcanevault.leyline.flex.list",
                itemIds.isEmpty() ? "-" : String.join(", ", itemIds)), false);
        return itemIds.size();
    }

    private static int add(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack heldStack = player.getMainHandItem();
        if (!LeylineItemFlexData.isSafeAddableItem(heldStack)) {
            source.sendFailure(Component.translatable("message.arcanevault.leyline.flex.invalid_item"));
            return 0;
        }

        LeylineItemFlexData data = LeylineItemFlexData.get(source.getServer());
        boolean changed = data.addItem(heldStack, source.getServer());
        if (changed) {
            String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(heldStack.getItem()).toString();
            source.sendSuccess(() -> Component.translatable(
                    "message.arcanevault.leyline.flex.added", itemId), false);
            return 1;
        }

        source.sendFailure(Component.translatable("message.arcanevault.leyline.flex.already_added"));
        return 0;
    }

    private static int remove(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack heldStack = player.getMainHandItem();
        if (!LeylineItemFlexData.isSafeAddableItem(heldStack)) {
            source.sendFailure(Component.translatable("message.arcanevault.leyline.flex.invalid_item"));
            return 0;
        }

        LeylineItemFlexData data = LeylineItemFlexData.get(source.getServer());
        boolean changed = data.removeItem(heldStack, source.getServer());
        if (changed) {
            String itemId = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(heldStack.getItem()).toString();
            source.sendSuccess(() -> Component.translatable(
                    "message.arcanevault.leyline.flex.removed", itemId), false);
            return 1;
        }

        source.sendFailure(Component.translatable("message.arcanevault.leyline.flex.not_present"));
        return 0;
    }

    private static int reload(CommandSourceStack source) {
        LeylineItemFlexData.get(source.getServer()).refreshRuntime(source.getServer());
        source.sendSuccess(() -> Component.translatable(
                "message.arcanevault.leyline.flex.reloaded"), false);
        return 1;
    }
}
