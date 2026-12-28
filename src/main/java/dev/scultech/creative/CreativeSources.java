package dev.scultech.creative;

import dev.scultech.SculTech;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.InfiniteEnergyHandler;

/** Two blocks that never run dry, for creative mode: one gives energy, one gives ichor. */
public final class CreativeSources {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);

    public static final DeferredBlock<CreativeSourceBlock> ENERGY = BLOCKS.registerBlock("creative_energy_source", CreativeSourceBlock::new,
            () -> properties().mapColor(MapColor.METAL).sound(BlockSoundSets.IRON).lightLevel(state -> 10));
    public static final DeferredBlock<CreativeSourceBlock> ICHOR = BLOCKS.registerBlock("creative_ichor_source", CreativeSourceBlock::new,
            () -> properties().mapColor(MapColor.COLOR_BLACK).sound(BlockSoundSets.SCULK).lightLevel(state -> 7));

    public static final DeferredItem<BlockItem> ENERGY_ITEM = ITEMS.registerSimpleBlockItem(ENERGY, CreativeSources::epic);
    public static final DeferredItem<BlockItem> ICHOR_ITEM = ITEMS.registerSimpleBlockItem(ICHOR, CreativeSources::epic);

    public static final Supplier<BlockEntityType<CreativeSourceBlockEntity>> ENTITY = BLOCK_ENTITIES.register("creative_source",
            () -> new BlockEntityType<>(CreativeSourceBlockEntity::new, ENERGY.get(), ICHOR.get()));

    /** Drops nothing, like command blocks and spawners, so survival cannot get one. But it can be cleared away, only not blown up. */
    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().strength(4F, 3_600_000F).noLootTable();
    }

    private static Item.Properties epic(Item.Properties properties) {
        return properties.rarity(Rarity.EPIC);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        // For blocks that pull. Those that wait to be filled are filled by the block entity.
        modBus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) -> InfiniteEnergyHandler.INSTANCE, ENERGY.get());
            event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> entity instanceof CreativeSourceBlockEntity source ? source.ichor : null,
                    ICHOR.get());
        });
    }

    private CreativeSources() {}
}
