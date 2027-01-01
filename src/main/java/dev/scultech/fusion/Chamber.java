package dev.scultech.fusion;

import dev.scultech.SculTech;
import dev.scultech.fusion.ChamberShape.Look;
import dev.scultech.fusion.ChamberShape.Part;
import dev.scultech.silt.FabricatorItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The fusion chamber, in which a SculTech suit is made, and the two parts that only it needs. */
public final class Chamber {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);

    public static final DeferredBlock<PartBlock> CASING = part("fusion_casing", Part.CASING), FLUX_INJECTOR = part("flux_injector", Part.FLUX), ICHOR_INJECTOR = part("ichor_injector", Part.ICHOR);
    public static final DeferredBlock<HeartBlock> HEART = BLOCKS.registerBlock("fusion_heart", HeartBlock::new, () -> properties().lightLevel(state -> state.getValue(HeartBlock.LIT) ? 10 : 0));

    public static final DeferredItem<BlockItem> CASING_ITEM = ITEMS.registerSimpleBlockItem(CASING), FLUX_INJECTOR_ITEM = ITEMS.registerSimpleBlockItem(FLUX_INJECTOR), ICHOR_INJECTOR_ITEM = ITEMS.registerSimpleBlockItem(ICHOR_INJECTOR);
    public static final DeferredItem<FabricatorItem> HEART_ITEM = ITEMS.registerItem("fusion_heart", properties -> new FabricatorItem(HEART.get(), HeartBlockEntity.CAPACITY, properties),
            () -> new Item.Properties().useBlockDescriptionPrefix());
    public static final DeferredItem<Item> LIVING_CIRCUIT = ITEMS.registerSimpleItem("living_circuit", properties -> properties.fireResistant());
    public static final DeferredItem<Item> SEAM_CORE = ITEMS.registerSimpleItem("seam_core", properties -> properties.fireResistant());

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeartBlockEntity>> HEART_ENTITY = BLOCK_ENTITIES.register("fusion_heart", () -> new BlockEntityType<>(HeartBlockEntity::new, HEART.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<HeartMenu>> MENU = MENUS.register("fusion_heart", () -> new MenuType<>(HeartMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4F, 8F).sound(BlockSoundSets.COPPER).requiresCorrectToolForDrops().noOcclusion().pushReaction(PushReaction.IMMOVEABLE);
    }

    private static DeferredBlock<PartBlock> part(String name, Part part) {
        return BLOCKS.registerBlock(name, properties -> new PartBlock(part, properties), () -> properties().lightLevel(state -> state.getValue(PartBlock.LOOK) == Look.LOOSE ? 0 : 5));
    }

    /** Items at the heart, FE and ichor at their injectors, as soon as the chamber is whole. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, HEART_ENTITY.get(), (heart, side) -> heart.supply);
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) -> ChamberShape.heart(level, pos, Part.FLUX) instanceof HeartBlockEntity heart ? heart.energy : null, FLUX_INJECTOR.get());
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> ChamberShape.heart(level, pos, Part.ICHOR) instanceof HeartBlockEntity heart ? heart.ichor : null, ICHOR_INJECTOR.get());
    }

    public static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, BLOCK_ENTITIES, MENUS}) register.register(modBus);
        modBus.addListener(Chamber::capabilities);
    }

    private Chamber() {}
}
