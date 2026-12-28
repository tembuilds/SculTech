package dev.scultech.client.cradle;

import com.mojang.serialization.MapCodec;
import dev.scultech.SculTech;
import dev.scultech.client.gantry.PaintTint;
import dev.scultech.cradle.Cradle;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Screens and renderers of the package cradle. Called from the client mod constructor. */
public final class CradleClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SculTech.MODID);
    private static final DeferredRegister<MapCodec<? extends ItemTintSource>> TINTS =
            DeferredRegister.create(ClientRegistries.ITEM_TINT_SOURCE_TYPE, SculTech.MODID);

    static {
        SCREENS.registerScreen(Cradle.CRADLE_MENU, CradleScreen::new);
        RENDERERS.registerRenderer(Cradle.CRADLE_ENTITY, CradleRenderer::new);
        TINTS.register("glow", () -> GlowTint.MAP_CODEC);
        TINTS.register("paint", () -> PaintTint.MAP_CODEC);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ExtractionScreen::handlers);
        SCREENS.register(modBus);
        RENDERERS.register(modBus);
        TINTS.register(modBus);
    }

    private CradleClient() {}
}
