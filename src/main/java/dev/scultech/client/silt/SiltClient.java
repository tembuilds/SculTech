package dev.scultech.client.silt;

import dev.scultech.SculTech;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.Silt;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Screen and renderer of the package silt. Called from the client mod constructor. */
public final class SiltClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SculTech.MODID);

    /** Moving parts are ordinary block models that no block state uses. */
    static final StandaloneModelKey<BlockStateModelPart> DRONE = new StandaloneModelKey<>(() -> "nanobot_drone"), CANISTER = new StandaloneModelKey<>(() -> "nanobot_canister");

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(Silt.MENU, FabricatorScreen::new);
        SCREENS.register(modBus);
        RENDERERS.registerRenderer(Silt.FABRICATOR_ENTITY, FabricatorRenderer::new);
        RENDERERS.register(modBus);
        FabricatorBlockEntity.onClient(FabricatorEffects::tick, FabricatorEffects::fitted);
        modBus.addListener((ModelEvent.RegisterStandalone event) -> {
            for (StandaloneModelKey<BlockStateModelPart> key : List.of(DRONE, CANISTER)) event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(SculTech.id("block/" + key.getName())));
        });
    }

    static BlockStateModelPart model(StandaloneModelKey<BlockStateModelPart> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    private SiltClient() {}
}
