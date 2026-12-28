package dev.scultech.client.gantry;

import com.mojang.serialization.MapCodec;
import dev.scultech.SculTech;
import dev.scultech.client.render.rivet.VisorLayer;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlockEntity;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Screens and renderers of the package gantry. Called from the client mod constructor. */
public final class GantryClient {
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SculTech.MODID);

    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);
    private static final DeferredRegister<MapCodec<? extends RangeSelectItemModelProperty>> PROPERTIES =
            DeferredRegister.create(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, SculTech.MODID);

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(Gantry.MENU, GantryScreen::new);
        SCREENS.register(modBus);
        PROPERTIES.register("suit_sections", () -> SuitSections.CODEC);
        PROPERTIES.register(modBus);
        RENDERERS.registerRenderer(Gantry.PAD_ENTITY, GantryPadRenderer::new);
        RENDERERS.registerRenderer(Gantry.ARM_ENTITY, context -> new GantryArmRenderer());
        RENDERERS.register(modBus);
        GantryPadBlockEntity.onClientTick(PadEffects::tick);
        GantryPadBlockEntity.onFitted(PadEffects::fitted);
        modBus.addListener((RegisterPictureInPictureRenderersEvent event) -> event.register(HologramPicture.State.class, HologramPicture::new));
        modBus.addListener((RegisterHudLayersEvent event) -> event.registerAboveAll(SculTech.id("visor"), VisorLayer::draw));
    }

    private GantryClient() {}
}
