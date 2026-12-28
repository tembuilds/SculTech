package dev.scultech.client.logistics;

import dev.scultech.SculTech;
import dev.scultech.logistics.Ichor;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.FogEnvironment;
import net.minecraft.client.resources.model.sprite.Material;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector4f;
import org.jspecify.annotations.Nullable;

/** How ichor looks, from outside and with the head in it. */
public final class IchorClient {
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterFluidModelsEvent event) -> event.register(Ichor.FLUID,
                new FluidModel.Unbaked(new Material(SculTech.id("block/ichor_still")), new Material(SculTech.id("block/ichor_flow")), null, null)));
        modBus.addListener((RegisterClientExtensionsEvent event) -> event.registerFluid(new Inside(), Ichor.FLUID.get()));
    }

    private static final class Inside implements IClientFluidExtensions {
        /** Always the same, day and night: it glows by itself. */
        @Override
        public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount, Vector4f colour) {
            colour.set(0.03F, 0.27F, 0.31F, 1F);
        }

        @Override
        public void modifyFogRender(Camera camera, @Nullable FogEnvironment environment, float renderDistance, float partialTick, FogData fog) {
            boolean spectator = camera.entity().isSpectator();
            fog.environmentalStart = spectator ? -8F : 0F;
            fog.environmentalEnd = spectator ? renderDistance * 8F : 7F;
            fog.skyEnd = fog.environmentalEnd;
            fog.cloudEnd = fog.environmentalEnd;
        }
    }

    private IchorClient() {}
}
