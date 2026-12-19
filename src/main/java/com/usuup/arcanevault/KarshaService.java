package com.usuup.arcanevault;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Server-authoritative Karsha balance commands and the initial Oathkeeper-only earning route. */
public final class KarshaService {
    private KarshaService() {}

    static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("karsha")
                        .executes(context -> showBalance(context.getSource()))
                        .then(Commands.literal("add")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                                .executes(context -> addBalance(context.getSource(),
                                                        EntityArgument.getPlayer(context, "player"),
                                                        LongArgumentType.getLong(context, "amount"))))))
                        .then(Commands.literal("set")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("amount", LongArgumentType.longArg(0L))
                                                .executes(context -> setBalance(context.getSource(),
                                                        EntityArgument.getPlayer(context, "player"),
                                                        LongArgumentType.getLong(context, "amount"))))));
    }

    private static int showBalance(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        long balance = KarshaSavedData.get(source.getServer()).getBalance(player.getUUID());
        source.sendSuccess(() -> Component.literal("Karsha balance: " + balance).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int addBalance(CommandSourceStack source, ServerPlayer target, long amount) {
        long balance = KarshaSavedData.get(source.getServer()).addBalance(target.getUUID(), amount);
        source.sendSuccess(() -> Component.literal("Added " + amount + " Karsha to "
                + target.getGameProfile().name() + ". New balance: " + balance + ".").withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int setBalance(CommandSourceStack source, ServerPlayer target, long amount) {
        long balance = KarshaSavedData.get(source.getServer()).setBalance(target.getUUID(), amount);
        source.sendSuccess(() -> Component.literal("Set " + target.getGameProfile().name()
                + "'s Karsha balance to " + balance + ".").withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    static void awardOathkeeperVictory(MinecraftServer server, ServerPlayer player, UUID playerId, UUID bossId) {
        if (server == null || playerId == null || bossId == null) return;
        KarshaSavedData data = KarshaSavedData.get(server);
        if (!data.claimOathkeeperVictory(bossId)) return;
        data.addBalance(playerId, 500L);
        OathboundService.deliverRewardItems(server, playerId, player, List.of(
                new ItemStack(Items.DIAMOND, 30),
                new ItemStack(Items.GOLD_BLOCK, 30),
                new ItemStack(Items.TOTEM_OF_UNDYING, 10)
        ));
        if (player != null) {
            player.giveExperienceLevels(100);
            player.sendSystemMessage(Component.literal("Victory reward: +100 XP levels, +500 Karsha, 30 Diamonds, 30 Gold Blocks, and 10 Totems.")
                    .withStyle(ChatFormatting.GOLD));
        } else {
            data.queuePendingExperienceLevels(playerId, 100);
        }
    }

    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return;
        int pending = KarshaSavedData.get(player.level().getServer())
                .takePendingExperienceLevels(player.getUUID());
        if (pending > 0) {
            player.giveExperienceLevels(pending);
            player.sendSystemMessage(Component.literal("Recovered " + pending
                    + " pending XP levels from The Fallen Oathkeeper victory.").withStyle(ChatFormatting.GOLD));
        }
    }
}
