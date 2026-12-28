package dev.scultech.machine;

import dev.scultech.SculTech;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.event.RegisterRecipePropertiesEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Thermal dynamo, flux conduit, die press, and the two parts everything is made of. */
public final class Machines {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SculTech.MODID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, SculTech.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, SculTech.MODID);

    public static final DeferredBlock<ThermalDynamoBlock> THERMAL_DYNAMO = BLOCKS.registerBlock("thermal_dynamo", ThermalDynamoBlock::new,
            () -> metal().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 11 : 0));
    public static final DeferredBlock<FluxConduitBlock> FLUX_CONDUIT = BLOCKS.registerBlock("flux_conduit", FluxConduitBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.6F, 3.0F).sound(BlockSoundSets.COPPER).noOcclusion());
    public static final DeferredBlock<SimpleMachineBlock> DIE_PRESS = BLOCKS.registerBlock("die_press", properties -> new SimpleMachineBlock(properties, Machines.DIE_PRESS_ENTITY),
            () -> metal().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 5 : 0));
    public static final DeferredBlock<SimpleMachineBlock> SYMBIOTE_GENERATOR = BLOCKS.registerBlock("symbiote_generator", properties -> new SimpleMachineBlock(properties, Machines.SYMBIOTE_GENERATOR_ENTITY),
            () -> sculk().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 7 : 0));
    public static final DeferredBlock<SimpleMachineBlock> LASER_FOCUSER = BLOCKS.registerBlock("laser_focuser", properties -> new SimpleMachineBlock(properties, Machines.LASER_FOCUSER_ENTITY),
            () -> metal().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 9 : 0));
    public static final DeferredBlock<SimpleMachineBlock> ICHOR_GEODE = BLOCKS.registerBlock("ichor_geode", properties -> new SimpleMachineBlock(properties, Machines.ICHOR_GEODE_ENTITY),
            () -> sculk().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 7 : 0));
    public static final DeferredBlock<SimpleMachineBlock> CORE_DRILL = BLOCKS.registerBlock("core_drill", properties -> new SimpleMachineBlock(properties, Machines.CORE_DRILL_ENTITY),
            () -> metal().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 5 : 0));
    public static final DeferredBlock<TankBlock> ICHOR_TANK = BLOCKS.registerBlock("ichor_tank", properties -> new TankBlock(properties, true), Machines::sculk);
    public static final DeferredBlock<TankBlock> FLUID_TANK = BLOCKS.registerBlock("fluid_tank", properties -> new TankBlock(properties, false), Machines::metal);

    public static final DeferredItem<BlockItem> THERMAL_DYNAMO_ITEM = ITEMS.registerSimpleBlockItem(THERMAL_DYNAMO);
    public static final DeferredItem<BlockItem> FLUX_CONDUIT_ITEM = ITEMS.registerSimpleBlockItem(FLUX_CONDUIT);
    public static final DeferredItem<BlockItem> DIE_PRESS_ITEM = ITEMS.registerSimpleBlockItem(DIE_PRESS);
    public static final DeferredItem<BlockItem> SYMBIOTE_GENERATOR_ITEM = ITEMS.registerSimpleBlockItem(SYMBIOTE_GENERATOR);
    public static final DeferredItem<BlockItem> LASER_FOCUSER_ITEM = ITEMS.registerSimpleBlockItem(LASER_FOCUSER);
    public static final DeferredItem<BlockItem> ICHOR_GEODE_ITEM = ITEMS.registerSimpleBlockItem(ICHOR_GEODE);
    public static final DeferredItem<BlockItem> CORE_DRILL_ITEM = ITEMS.registerSimpleBlockItem(CORE_DRILL);
    public static final DeferredItem<TankItem> ICHOR_TANK_ITEM = ITEMS.registerItem("ichor_tank", properties -> new TankItem(ICHOR_TANK.get(), properties), () -> new Item.Properties().useBlockDescriptionPrefix());
    public static final DeferredItem<TankItem> FLUID_TANK_ITEM = ITEMS.registerItem("fluid_tank", properties -> new TankItem(FLUID_TANK.get(), properties), () -> new Item.Properties().useBlockDescriptionPrefix());
    public static final DeferredItem<Item> IRON_PLATE = ITEMS.registerSimpleItem("iron_plate");
    public static final DeferredItem<Item> SPAWNER_HARVESTER = ITEMS.registerItem("spawner_harvester", HarvesterItem::new);
    public static final DeferredItem<Item> SERVO = ITEMS.registerSimpleItem("servo");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThermalDynamoBlockEntity>> THERMAL_DYNAMO_ENTITY = BLOCK_ENTITIES.register("thermal_dynamo",
            () -> new BlockEntityType<>(ThermalDynamoBlockEntity::new, THERMAL_DYNAMO.get()));
    public static final Supplier<BlockEntityType<FluxConduitBlockEntity>> FLUX_CONDUIT_ENTITY = BLOCK_ENTITIES.register("flux_conduit",
            () -> new BlockEntityType<>(FluxConduitBlockEntity::new, FLUX_CONDUIT.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiePressBlockEntity>> DIE_PRESS_ENTITY = BLOCK_ENTITIES.register("die_press",
            () -> new BlockEntityType<>(DiePressBlockEntity::new, DIE_PRESS.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SymbioteGeneratorBlockEntity>> SYMBIOTE_GENERATOR_ENTITY = BLOCK_ENTITIES.register("symbiote_generator",
            () -> new BlockEntityType<>(SymbioteGeneratorBlockEntity::new, SYMBIOTE_GENERATOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LaserFocuserBlockEntity>> LASER_FOCUSER_ENTITY = BLOCK_ENTITIES.register("laser_focuser",
            () -> new BlockEntityType<>(LaserFocuserBlockEntity::new, LASER_FOCUSER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IchorGeodeBlockEntity>> ICHOR_GEODE_ENTITY = BLOCK_ENTITIES.register("ichor_geode",
            () -> new BlockEntityType<>(IchorGeodeBlockEntity::new, ICHOR_GEODE.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoreDrillBlockEntity>> CORE_DRILL_ENTITY = BLOCK_ENTITIES.register("core_drill",
            () -> new BlockEntityType<>(CoreDrillBlockEntity::new, CORE_DRILL.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankBlockEntity>> TANK_ENTITY = BLOCK_ENTITIES.register("tank",
            () -> new BlockEntityType<>(TankBlockEntity::new, ICHOR_TANK.get(), FLUID_TANK.get()));
    /** What a broken tank held. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SimpleFluidContent>> TANK_CONTENT = COMPONENTS.registerComponentType("tank_content",
            b -> b.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    public static final DeferredHolder<MenuType<?>, MenuType<ThermalDynamoMenu>> THERMAL_DYNAMO_MENU = MENUS.register("thermal_dynamo",
            () -> new MenuType<>(ThermalDynamoMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<DiePressMenu>> DIE_PRESS_MENU = MENUS.register("die_press",
            () -> new MenuType<>(DiePressMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<SymbioteGeneratorMenu>> SYMBIOTE_GENERATOR_MENU = MENUS.register("symbiote_generator",
            () -> new MenuType<>(SymbioteGeneratorMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<LaserFocuserMenu>> LASER_FOCUSER_MENU = MENUS.register("laser_focuser",
            () -> new MenuType<>(LaserFocuserMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<IchorGeodeMenu>> ICHOR_GEODE_MENU = MENUS.register("ichor_geode",
            () -> new MenuType<>(IchorGeodeMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<MenuType<?>, MenuType<CoreDrillMenu>> CORE_DRILL_MENU = MENUS.register("core_drill",
            () -> new MenuType<>(CoreDrillMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final Supplier<RecipeType<PressingRecipe>> PRESSING = RECIPE_TYPES.register("pressing", RecipeType::simple);
    public static final Supplier<RecipeSerializer<PressingRecipe>> PRESSING_SERIALIZER = SERIALIZERS.register("pressing",
            () -> new RecipeSerializer<>(PressingRecipe.CODEC, PressingRecipe.STREAM_CODEC));
    public static final Supplier<RecipeType<FocusingRecipe>> FOCUSING = RECIPE_TYPES.register("focusing", RecipeType::simple);
    public static final Supplier<RecipeSerializer<FocusingRecipe>> FOCUSING_SERIALIZER = SERIALIZERS.register("focusing", () -> new RecipeSerializer<>(FocusingRecipe.CODEC, FocusingRecipe.STREAM_CODEC));
    public static final Supplier<RecipeType<CrystalRecipe>> CRYSTAL_GROWING = RECIPE_TYPES.register("crystal_growing", RecipeType::simple);
    public static final Supplier<RecipeSerializer<CrystalRecipe>> CRYSTAL_GROWING_SERIALIZER = SERIALIZERS.register("crystal_growing", () -> new RecipeSerializer<>(CrystalRecipe.CODEC, CrystalRecipe.STREAM_CODEC));
    public static final Supplier<RecipeType<DrillingRecipe>> DRILLING = RECIPE_TYPES.register("drilling", RecipeType::simple);
    public static final Supplier<RecipeSerializer<DrillingRecipe>> DRILLING_SERIALIZER = SERIALIZERS.register("drilling", () -> new RecipeSerializer<>(DrillingRecipe.CODEC, DrillingRecipe.STREAM_CODEC));
    /** Everything the press takes, known on both sides. */
    public static final ResourceKey<RecipePropertySet> PRESSABLE = ResourceKey.create(RecipePropertySet.TYPE_KEY, SculTech.id("pressable")), FOCUSABLE = ResourceKey.create(RecipePropertySet.TYPE_KEY, SculTech.id("focusable"));

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F).sound(BlockSoundSets.IRON).requiresCorrectToolForDrops().noOcclusion();
    }

    private static BlockBehaviour.Properties sculk() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(2.5F, 6.0F).sound(BlockSoundSets.BONE_BLOCK).noOcclusion();
    }

    public static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, BLOCK_ENTITIES, MENUS, RECIPE_TYPES, SERIALIZERS, COMPONENTS}) register.register(modBus);
        modBus.addListener(Machines::capabilities);
        modBus.addListener((RegisterRecipePropertiesEvent event) -> event.register(PRESSABLE,
                recipe -> recipe instanceof PressingRecipe pressing ? java.util.Optional.of(pressing.ingredient()) : java.util.Optional.empty()));
        modBus.addListener((RegisterRecipePropertiesEvent event) -> event.register(FOCUSABLE, recipe -> recipe instanceof FocusingRecipe focusing
                ? java.util.Optional.of(CompoundIngredient.of(focusing.ingredients().stream().map(SizedIngredient::ingredient).toArray(Ingredient[]::new))) : java.util.Optional.empty()));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.sendRecipes(PRESSING.get(), FOCUSING.get(), CRYSTAL_GROWING.get(), DRILLING.get())); // for JEI and the geode
        NeoForge.EVENT_BUS.addListener(ConduitNetwork::afterLevelTick);
        NeoForge.EVENT_BUS.addListener(ConduitNetwork::levelUnloaded);
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> PipeLine.afterLevelTick(event));
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload event) -> PipeLine.levelUnloaded(event));
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, THERMAL_DYNAMO_ENTITY.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, DIE_PRESS_ENTITY.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, FLUX_CONDUIT_ENTITY.get(), FluxConduitBlockEntity::port);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, SYMBIOTE_GENERATOR_ENTITY.get(), SymbioteGeneratorBlockEntity::energyAt);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, LASER_FOCUSER_ENTITY.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CORE_DRILL_ENTITY.get(), (be, side) -> be.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, LASER_FOCUSER_ENTITY.get(), MachineBlockEntity::itemsFor);
        event.registerBlockEntity(Capabilities.Item.BLOCK, ICHOR_GEODE_ENTITY.get(), MachineBlockEntity::itemsFor);
        event.registerBlockEntity(Capabilities.Item.BLOCK, CORE_DRILL_ENTITY.get(), MachineBlockEntity::itemsFor);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, SYMBIOTE_GENERATOR_ENTITY.get(), SymbioteGeneratorBlockEntity::ichorAt);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ICHOR_GEODE_ENTITY.get(), (be, side) -> be.ichor);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TANK_ENTITY.get(), (be, side) -> be.fluid);
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> {
            Harvester harvester = Harvester.on(entity);
            return harvester == null ? null : harvester.tank;
        }, net.minecraft.world.level.block.Blocks.SPAWNER);
        event.registerBlockEntity(Capabilities.Item.BLOCK, THERMAL_DYNAMO_ENTITY.get(), MachineBlockEntity::itemsFor);
        event.registerBlockEntity(Capabilities.Item.BLOCK, DIE_PRESS_ENTITY.get(), MachineBlockEntity::itemsFor);
    }

    private Machines() {}
}
