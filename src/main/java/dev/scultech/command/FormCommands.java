package dev.scultech.command;

import net.minecraft.commands.arguments.IntegerArgument;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Genome;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.HexColorArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** /scultech form, host and timeline: for testing and for pictures. Other players through "execute as". */
@EventBusSubscriber(modid = SculTech.MODID)
public final class FormCommands {
    private static final SimpleCommandExceptionType REFUSED = new SimpleCommandExceptionType(Component.translatable("commands.scultech.refused"));

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> form = Commands.literal("form").then(Commands.literal("none").executes(c -> form(c, null)));
        LiteralArgumentBuilder<CommandSourceStack> host = Commands.literal("host").then(Commands.literal("empty").executes(c -> host(c, null, 0)));
        for (FormType type : FormType.values()) {
            if (type.implanted()) host.then(Commands.literal(type.getSerializedName()).executes(c -> host(c, type, 0)));
            form.then(Commands.literal(type.getSerializedName()).executes(c -> form(c, type)));
            if (type.isTech()) continue;
            host.then(Commands.literal(type.getSerializedName()).executes(c -> host(c, type, Genome.DEFAULT_COLOUR))
                    .then(Commands.argument("colour", HexColorArgument.hexColor())
                            .executes(c -> host(c, type, HexColorArgument.getHexColor(c, "colour") & 0xFFFFFF))));
        }
        LiteralArgumentBuilder<CommandSourceStack> timeline = Commands.literal("timeline");
        for (SceneType type : SceneType.values()) {
            timeline.then(Commands.literal(type.getSerializedName())
                    .then(Commands.argument("tick", IntegerArgument.integer(0, type.length))
                            .executes(c -> timeline(c, type, IntegerArgument.getInteger(c, "tick"), 0F)))
                    .then(Commands.literal("play").executes(c -> timeline(c, type, frozenFrame(c.getSource().getPlayerOrException(), type), 1F)))
                    .then(Commands.literal("stop").executes(FormCommands::stop)));
        }
        event.getDispatcher().register(Commands.literal(SculTech.MODID).requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(form).then(host).then(timeline));
    }

    private static int form(CommandContext<CommandSourceStack> context, FormType type) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (type == null) Forms.clear(player); // "none" means none: the symbiote leaves too
        else if (!Forms.wear(player, type)) throw REFUSED.create();
        return done(context, "commands.scultech.form", type == null ? "none" : type.getSerializedName());
    }

    private static int host(CommandContext<CommandSourceStack> context, FormType type, int colour) throws CommandSyntaxException {
        if (!Forms.host(context.getSource().getPlayerOrException(), type, colour)) throw REFUSED.create();
        return done(context, "commands.scultech.host", type == null ? "none" : type.getSerializedName());
    }

    private static int timeline(CommandContext<CommandSourceStack> context, SceneType type, float frame, float rate) throws CommandSyntaxException {
        if (!Forms.rehearse(context.getSource().getPlayerOrException(), type, frame, rate)) throw REFUSED.create();
        return done(context, "commands.scultech.timeline", type.getSerializedName(), (int) frame, type.length);
    }

    private static int stop(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Forms.interrupt(context.getSource().getPlayerOrException());
        return done(context, "commands.scultech.stopped");
    }

    /** "play" goes on from where the scene was frozen, else from the start. */
    private static float frozenFrame(ServerPlayer player, SceneType type) {
        Scene scene = ModAttachments.form(player).scene().orElse(null);
        float frame = scene != null && scene.type() == type && scene.rate() == 0F ? scene.from() : 0F;
        return frame < type.length ? frame : 0F;
    }

    private static int done(CommandContext<CommandSourceStack> context, String key, Object... args) {
        context.getSource().sendSuccess(() -> Component.translatable(key, args), false);
        return 1;
    }

    private FormCommands() {}
}
