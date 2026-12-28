package dev.scultech.client.machine;

import com.mojang.serialization.MapCodec;
import dev.scultech.SculTech;
import dev.scultech.machine.Machines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Screens and renderers of the package machine. Called from the client mod constructor. */
public final class MachinesClient {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(SculTech.MODID);
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS = DependentDeferredRegister.createBlockEntityRenderers(SculTech.MODID);

    private static final DeferredRegister<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> SPECIAL = DeferredRegister.create(ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, SculTech.MODID);

    /** Moving parts are ordinary block models that no block state uses. */
    static final StandaloneModelKey<BlockStateModelPart> WHEEL = key("thermal_dynamo_wheel"), RAM = key("die_press_ram"), ROD = key("die_press_rod"), BIT = key("core_drill_bit"), SYMBIOTE_WHEEL = key("symbiote_generator_wheel");

    static {
        SCREENS.registerScreen(Machines.THERMAL_DYNAMO_MENU, ThermalDynamoScreen::new);
        SCREENS.registerScreen(Machines.DIE_PRESS_MENU, DiePressScreen::new);
        SCREENS.registerScreen(Machines.SYMBIOTE_GENERATOR_MENU, SymbioteGeneratorScreen::new);
        SCREENS.registerScreen(Machines.LASER_FOCUSER_MENU, LaserFocuserScreen::new);
        SCREENS.registerScreen(Machines.ICHOR_GEODE_MENU, IchorGeodeScreen::new);
        SCREENS.registerScreen(Machines.CORE_DRILL_MENU, CoreDrillScreen::new);
        RENDERERS.registerRenderer(Machines.THERMAL_DYNAMO_ENTITY, context -> new ThermalDynamoRenderer());
        RENDERERS.registerRenderer(Machines.DIE_PRESS_ENTITY, DiePressRenderer::new);
        RENDERERS.registerRenderer(Machines.SYMBIOTE_GENERATOR_ENTITY, SymbioteGeneratorRenderer::new);
        RENDERERS.registerRenderer(Machines.LASER_FOCUSER_ENTITY, LaserFocuserRenderer::new);
        RENDERERS.registerRenderer(Machines.ICHOR_GEODE_ENTITY, IchorGeodeRenderer::new);
        RENDERERS.registerRenderer(Machines.CORE_DRILL_ENTITY, CoreDrillRenderer::new);
        RENDERERS.registerRenderer(Machines.TANK_ENTITY, context -> new TankRenderer());
        SPECIAL.register("tank", () -> TankRenderer.Item.Unbaked.CODEC);
    }

    public static void register(IEventBus modBus) {
        HarvesterClient.register();
        SCREENS.register(modBus);
        RENDERERS.register(modBus);
        SPECIAL.register(modBus);
        modBus.addListener((ModelEvent.RegisterStandalone event) -> {
            for (StandaloneModelKey<BlockStateModelPart> key : java.util.List.of(WHEEL, RAM, ROD, BIT, SYMBIOTE_WHEEL)) {
                event.register(key, SimpleUnbakedStandaloneModel.simpleModelWrapper(SculTech.id("block/" + key.getName())));
            }
        });
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> name);
    }

    static BlockStateModelPart model(StandaloneModelKey<BlockStateModelPart> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    private MachinesClient() {}
}
