package dev.scultech.advancement;

import dev.scultech.SculTech;
import net.minecraft.advancements.triggers.PlayerTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** What happens to players that vanilla has no trigger for. {@link FormWatch} calls all of them, nobody else has to. */
@EventBusSubscriber(modid = SculTech.MODID)
public final class ModTriggers {
    private static final PlayerTrigger FINISHED_SUIT = new PlayerTrigger(), DRESSED = new PlayerTrigger(), BONDED = new PlayerTrigger(), REFUSED = new PlayerTrigger();

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.TRIGGER_TYPE, helper -> {
            helper.register(SculTech.id("finished_suit"), FINISHED_SUIT);
            helper.register(SculTech.id("dressed"), DRESSED);
            helper.register(SculTech.id("bonded"), BONDED);
            helper.register(SculTech.id("refused"), REFUSED);
        });
    }

    /** The gantry has welded all four sections. */
    public static void finishedSuit(ServerPlayer player) {
        FINISHED_SUIT.trigger(player);
    }

    /** The gantry has put a suit on them, to the end. */
    public static void dressed(ServerPlayer player) {
        DRESSED.trigger(player);
    }

    /** A symbiote has moved in, to the end. */
    public static void bonded(ServerPlayer player) {
        BONDED.trigger(player);
    }

    /** They tried to have both. */
    public static void refused(ServerPlayer player) {
        REFUSED.trigger(player);
    }

    private ModTriggers() {}
}
