package dev.scultech.logistics;

import dev.scultech.SculTech;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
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

/** Charges the players around it from an energy channel. */
public final class SculkCoil {
    /** What everybody can see on it. */
    public enum State implements StringRepresentable {
        /** On no channel, or nothing comes through it. */
        DISCONNECTED,
        /** There is energy, but nobody near needs any. */
        IDLE,
        ACTIVE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Whom it charges. */
    public enum Reach { NEAR, DIMENSION, EVERYWHERE }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);

    public static final DeferredBlock<SculkCoilBlock> BLOCK = BLOCKS.registerBlock("sculk_coil", SculkCoilBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3F, 6F).sound(BlockSoundSets.SCULK_CATALYST).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(state -> switch (state.getValue(SculkCoilBlock.STATE)) {
                        case DISCONNECTED -> 0;
                        case IDLE -> 4;
                        case ACTIVE -> 11;
                    }));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerItem("sculk_coil", CoilItem::new, () -> new Item.Properties().useBlockDescriptionPrefix());
    public static final Supplier<BlockEntityType<SculkCoilBlockEntity>> ENTITY = BLOCK_ENTITIES.register("sculk_coil",
            () -> new BlockEntityType<>(SculkCoilBlockEntity::new, BLOCK.get()));

    /** Share the one slot of the coil. The second one does all that the first does, in every dimension. */
    public static final DeferredItem<Item> INFINITE_RANGE_UPGRADE = ITEMS.registerItem("infinite_range_upgrade", properties -> new UpgradeItem(properties, "infinite_range_upgrade"));
    public static final DeferredItem<Item> DIMENSIONAL_UPGRADE = ITEMS.registerItem("dimensional_upgrade", properties -> new UpgradeItem(properties, "dimensional_upgrade"));

    public static boolean isUpgrade(ItemStack stack) {
        return stack.is(INFINITE_RANGE_UPGRADE) || stack.is(DIMENSIONAL_UPGRADE);
    }

    private static final class UpgradeItem extends Item {
        private final String name;

        UpgradeItem(Properties properties, String name) {
            super(properties);
            this.name = name;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            NodeThings.tooltip(name, lines);
        }
    }

    private static final class CoilItem extends BlockItem {
        CoilItem(Properties properties) {
            super(BLOCK.get(), properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
            NodeThings.tooltip("sculk_coil", lines);
        }
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        CoilChunks.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(Capabilities.Energy.BLOCK, ENTITY.get(), (coil, side) -> coil.energy));
    }

    private SculkCoil() {}
}
