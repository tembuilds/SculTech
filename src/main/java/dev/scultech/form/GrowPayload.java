package dev.scultech.form;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client to server: learn this, or use this one of the last upgrades. */
public record GrowPayload(Upgrade upgrade) implements CustomPacketPayload {
    public static final Type<GrowPayload> TYPE = new Type<>(SculTech.id("grow"));
    public static final StreamCodec<ByteBuf, GrowPayload> STREAM_CODEC = Upgrade.STREAM_CODEC.map(GrowPayload::new, GrowPayload::upgrade);

    @Override
    public Type<GrowPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = SculTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) Forms.grow(player, payload.upgrade);
            });
        }
    }
}
