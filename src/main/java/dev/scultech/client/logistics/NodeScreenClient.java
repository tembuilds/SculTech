package dev.scultech.client.logistics;

import dev.scultech.SculTech;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.NodeMenus;
import dev.scultech.logistics.SculkCoilMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** The screens of a node and of the coil. */
public final class NodeScreenClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(NodeMenus.MENU, NodeScreen::new);
        SCREENS.registerScreen(NodeMenus.COIL, SculkCoilScreen::new);
        SCREENS.register(modBus);
        modBus.addListener(RegisterClientPayloadHandlersEvent.class, event -> {
            event.register(NodeMenus.Update.TYPE, (update, context) -> {
                if (context.player().containerMenu instanceof NodeMenu menu && menu.containerId == update.container()) menu.apply(update);
            });
            event.register(SculkCoilMenu.Update.TYPE, (update, context) -> {
                if (context.player().containerMenu instanceof SculkCoilMenu menu && menu.containerId == update.container()) menu.apply(update);
            });
        });
    }

    private NodeScreenClient() {}
}
