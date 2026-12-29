package com.palladiumgrab.dummy;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.grab.GrabSettings;
import com.palladiumgrab.grab.GrabStyle;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public class GrabDummyCommand {

    private static final int DEFAULT_PING = 120;

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(literal("grabdummy")
                .requires(source -> source.hasPermission(2))
                .then(literal("spawn")
                        .executes(context -> spawn(context, DEFAULT_PING))
                        .then(argument("ping", IntegerArgumentType.integer(0, 2000))
                                .executes(context -> spawn(context, IntegerArgumentType.getInteger(context, "ping")))))
                .then(literal("remove").executes(context -> {
                    if (LagDummy.remove()) {
                        context.getSource().sendSuccess(() -> Component.literal("Removed the test player"), false);
                        return 1;
                    }
                    context.getSource().sendFailure(Component.literal("There is no test player. Use /grabdummy spawn"));
                    return 0;
                }))
                .then(literal("walk").then(argument("on", BoolArgumentType.bool()).executes(context -> {
                    boolean on = BoolArgumentType.getBool(context, "on");
                    return edit(context, dummy -> dummy.walking = on, on ? "The test player now walks around" : "The test player now stands still");
                })))
                .then(literal("struggle").then(argument("on", BoolArgumentType.bool()).executes(context -> {
                    boolean on = BoolArgumentType.getBool(context, "on");
                    return edit(context, dummy -> dummy.struggling = on, on ? "The test player now tries to break free" : "The test player no longer tries to break free");
                })))
                .then(literal("grabme")
                        .executes(context -> grabMe(context, PalladiumGrab.id("one_hand"), GrabStyle.BODY, true))
                        .then(argument("animation", ResourceLocationArgument.id())
                                .executes(context -> grabMe(context, ResourceLocationArgument.getId(context, "animation"), GrabStyle.BODY, false))
                                .then(literal("body").executes(context -> grabMe(context, ResourceLocationArgument.getId(context, "animation"), GrabStyle.BODY, false)))
                                .then(literal("feet").executes(context -> grabMe(context, ResourceLocationArgument.getId(context, "animation"), GrabStyle.FEET, false)))
                                .then(literal("telekinesis").executes(context -> grabMe(context, ResourceLocationArgument.getId(context, "animation"), GrabStyle.TELEKINESIS, false)))))
                .then(literal("release").executes(context -> edit(context, dummy -> GrabManager.release(dummy.player()), "The test player let go")))
                .then(literal("ping").then(argument("ping", IntegerArgumentType.integer(0, 2000)).executes(context -> {
                    int ping = IntegerArgumentType.getInteger(context, "ping");
                    return edit(context, dummy -> dummy.setPing(ping), "The test player now has " + ping + " ping");
                })))));
    }

    /** The test player holds you, to see what that looks like. Without naming an animation, it also punches. */
    private static int grabMe(CommandContext<CommandSourceStack> context, ResourceLocation animation, GrabStyle style, boolean punching) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        if (LagDummy.get() == null) {
            spawn(context, DEFAULT_PING);
        }

        var settings = new GrabSettings();
        settings.animation = animation;
        settings.style = style;
        var dummy = LagDummy.get();
        var dummyPlayer = dummy.player();
        if (dummyPlayer.distanceToSqr(player) > 9D) {
            dummyPlayer.connection.teleport(player.getX(), player.getY(), player.getZ() + 1.5D, 180F, 0F);
        }
        dummy.punching = punching;
        if (dummy.grab(player, settings)) {
            return 1;
        }
        context.getSource().sendFailure(Component.literal("The test player couldn't grab you"));
        return 0;
    }

    private static int spawn(CommandContext<CommandSourceStack> context, int ping) throws CommandSyntaxException {
        var player = context.getSource().getPlayerOrException();
        var look = player.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 0.01D ? look.add(0, 0, 1) : look.normalize();
        LagDummy.spawn(player.serverLevel(), player.position().add(look.scale(3)), player.getYRot() + 180F, ping);
        context.getSource().sendSuccess(() -> Component.literal("Spawned a test player with " + ping + " ping"), false);
        return 1;
    }

    private static int edit(CommandContext<CommandSourceStack> context, Consumer<LagDummy> change, String message) {
        var dummy = LagDummy.get();
        if (dummy == null) {
            context.getSource().sendFailure(Component.literal("There is no test player. Use /grabdummy spawn"));
            return 0;
        }

        change.accept(dummy);
        context.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }
}
