package dev.scultech.logistics;

import dev.scultech.SculTech;
import dev.scultech.machine.ResourcePipeBlock;
import dev.scultech.machine.ResourcePipeBlock.PipeItem;
import dev.scultech.machine.ResourcePipeBlockEntity;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The item pipe and the fluid pipe. How they work is in the machine package, next to the flux conduit. */
public final class Pipes {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);

    public static final DeferredBlock<ResourcePipeBlock> ITEM_PIPE = BLOCKS.registerBlock("item_pipe",
            properties -> new ResourcePipeBlock("item", Capabilities.Item.BLOCK, ResourcePipeBlockEntity::item, properties), () -> metal(MapColor.GOLD));
    public static final DeferredBlock<ResourcePipeBlock> FLUID_PIPE = BLOCKS.registerBlock("fluid_pipe",
            properties -> new ResourcePipeBlock("fluid", Capabilities.Fluid.BLOCK, ResourcePipeBlockEntity::fluid, properties), () -> metal(MapColor.COLOR_ORANGE));

    public static final DeferredItem<PipeItem> ITEM_PIPE_ITEM = ITEMS.registerItem("item_pipe", properties -> new PipeItem(ITEM_PIPE.get(), properties.useBlockDescriptionPrefix()));
    public static final DeferredItem<PipeItem> FLUID_PIPE_ITEM = ITEMS.registerItem("fluid_pipe", properties -> new PipeItem(FLUID_PIPE.get(), properties.useBlockDescriptionPrefix()));

    public static final Supplier<BlockEntityType<ResourcePipeBlockEntity<ItemResource>>> ITEM_PIPE_ENTITY = BLOCK_ENTITIES.register("item_pipe",
            () -> new BlockEntityType<>(ResourcePipeBlockEntity::item, ITEM_PIPE.get()));
    public static final Supplier<BlockEntityType<ResourcePipeBlockEntity<FluidResource>>> FLUID_PIPE_ENTITY = BLOCK_ENTITIES.register("fluid_pipe",
            () -> new BlockEntityType<>(ResourcePipeBlockEntity::fluid, FLUID_PIPE.get()));

    private static BlockBehaviour.Properties metal(MapColor colour) {
        return BlockBehaviour.Properties.of().mapColor(colour).strength(0.6F, 3.0F).sound(BlockSoundSets.COPPER).noOcclusion();
    }

    static void register(IEventBus modBus) {
        for (DeferredRegister<?> register : new DeferredRegister<?>[] {BLOCKS, ITEMS, BLOCK_ENTITIES}) register.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.Item.BLOCK, ITEM_PIPE_ENTITY.get(), ResourcePipeBlockEntity::port);
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, FLUID_PIPE_ENTITY.get(), ResourcePipeBlockEntity::port);
        });
    }

    private Pipes() {}
}
