package dev.scultech.form;

import dev.scultech.SculTech;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client to server: The form key was held long enough. */
public record TogglePayload() implements CustomPacketPayload {
    public static final TogglePayload INSTANCE = new TogglePayload();
    public static final Type<TogglePayload> TYPE = new Type<>(SculTech.id("toggle_form"));
    public static final StreamCodec<ByteBuf, TogglePayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<TogglePayload> type() {
        return TYPE;
    }

    @EventBusSubscriber(modid = SculTech.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToServer(TYPE, STREAM_CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) Forms.toggle(player);
            });
        }
    }
}
