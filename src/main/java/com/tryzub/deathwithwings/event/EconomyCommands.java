package com.tryzub.deathwithwings.event;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.tryzub.deathwithwings.economy.EconomyService;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Collection;

public final class EconomyCommands {
    private EconomyCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("addpoint")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                .executes(context -> {
                                    Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
                                    int count = IntegerArgumentType.getInteger(context, "count");
                                    for (ServerPlayer player : targets) {
                                        EconomyService.addPoints(player, count);
                                    }
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "Added " + count + " point(s) to " + targets.size() + " player(s)."), true);
                                    return targets.size();
                                }))));

        event.getDispatcher().register(Commands.literal("addmoney")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("count", LongArgumentType.longArg(1L))
                                .executes(context -> {
                                    Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "targets");
                                    long count = LongArgumentType.getLong(context, "count");
                                    for (ServerPlayer player : targets) {
                                        EconomyService.addMoney(player, count);
                                    }
                                    context.getSource().sendSuccess(() -> Component.literal(
                                            "Added " + count + " money to " + targets.size() + " player(s)."), true);
                                    return targets.size();
                                }))));
    }
}
