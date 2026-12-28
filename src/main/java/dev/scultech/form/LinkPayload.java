package dev.scultech.form;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client to server: link with the Starling they have with them, or give up their link. */
public record LinkPayload(boolean link) implements CustomPacketPayload {
    public static final Type<LinkPayload> TYPE = new Type<>(SculTech.id("link"));
    public static final StreamCodec<ByteBuf, LinkPayload> STREAM_CODEC = ByteBufCodecs.BOOL.map(LinkPayload::new, LinkPayload::link);

    @Override
    public Type<LinkPayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = SculTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
                if (!(context.player() instanceof ServerPlayer player) || !player.isAlive()) return;
                if (payload.link) Calling.link(player);
                else Calling.unlink(player);
            });
        }
    }
}
