package dev.scultech.silt;

import com.mojang.serialization.Codec;
import dev.scultech.SculTech;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.fusion.HeartBlockEntity;
import dev.scultech.registry.ModComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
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

/** The nanobot fabricator, what goes into it and what comes out. */
public final class Silt {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);

    public static final DeferredBlock<FabricatorBlock> FABRICATOR = BLOCKS.registerBlock("nanobot_fabricator", FabricatorBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4F, 8F).sound(BlockSoundSets.COPPER).requiresCorrectToolForDrops()
                    .noOcclusion().pushReaction(PushReaction.IMMOVEABLE).lightLevel(state -> new int[] {0, 5, 12}[state.getValue(FabricatorBlock.LIGHT)]));
    public static final DeferredItem<FabricatorItem> FABRICATOR_ITEM = ITEMS.registerItem("nanobot_fabricator", properties -> new FabricatorItem(FABRICATOR.get(), FabricatorBlockEntity.CAPACITY, properties),
            () -> new Item.Properties().useBlockDescriptionPrefix());

    public static final DeferredItem<Item> CORE = ITEMS.registerSimpleItem("silt_core", properties -> properties.fireResistant());
    public static final DeferredItem<Item> CANISTER = ITEMS.registerSimpleItem("nanobot_canister", properties -> properties.fireResistant());
    /** The suit while it lives in nobody. */
    public static final DeferredItem<ImplantItem> IMPLANT = ITEMS.registerItem("silt_implant", ImplantItem::new,
            () -> new Item.Properties().stacksTo(1).fireResistant().component(ModComponents.SUIT, SuitData.core(FormType.SILT)));

    /** Half suit, half symbiote, while it lives in nobody. */
    public static final DeferredItem<SculTechItem> SCULTECH = ITEMS.registerItem("scultech_suit", SculTechItem::new,
            () -> new Item.Properties().stacksTo(1).fireResistant().component(ModComponents.SUIT, SuitData.core(FormType.SCULTECH)));

    /** FE that a fabricator or the heart of a chamber still holds, taken up as an item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> STORED = ModComponents.TYPES.registerComponentType("stored_energy",
            b -> b.persistent(Codec.intRange(0, HeartBlockEntity.CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FabricatorBlockEntity>> FABRICATOR_ENTITY = BLOCK_ENTITIES.register("nanobot_fabricator",
            () -> new BlockEntityType<>(FabricatorBlockEntity::new, FABRICATOR.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<FabricatorMenu>> MENU = MENUS.register("nanobot_fabricator", () -> new MenuType<>(FabricatorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** Both halves are the same machine. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) -> FabricatorBlock.table(level, pos, state) instanceof FabricatorBlockEntity table ? table.energy : null, FABRICATOR.get());
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, entity, side) -> FabricatorBlock.table(level, pos, state) instanceof FabricatorBlockEntity table ? table.supply : null, FABRICATOR.get());
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Silt::capabilities);
    }

    private Silt() {}
}
