package dev.scultech.client.fusion;

import dev.scultech.SculTech;
import dev.scultech.fusion.Chamber;
import dev.scultech.fusion.HeartBlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Screen and renderer of the fusion chamber. Called from the client mod constructor. */
public final class ChamberClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SculTech.MODID);

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(Chamber.MENU, HeartScreen::new);
        SCREENS.register(modBus);
        RENDERERS.registerRenderer(Chamber.HEART_ENTITY, HeartRenderer::new);
        RENDERERS.register(modBus);
        HeartBlockEntity.onClient(ChamberEffects::tick, ChamberEffects::fitted);
    }

    private ChamberClient() {}
}
