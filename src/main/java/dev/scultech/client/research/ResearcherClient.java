package dev.scultech.client.research;

import dev.scultech.SculTech;
import dev.scultech.research.Researcher;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** The screen of the package research. Called from the client mod constructor. */
public final class ResearcherClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);

    static {
        SCREENS.registerScreen(Researcher.MENU, ResearcherScreen::new);
    }

    public static void register(IEventBus modBus) {
        SCREENS.register(modBus);
    }

    private ResearcherClient() {}
}
