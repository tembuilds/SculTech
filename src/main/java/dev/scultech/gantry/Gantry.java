package dev.scultech.gantry;

import dev.scultech.SculTech;

import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import dev.scultech.registry.ModComponents;
import dev.scultech.silt.Silt;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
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
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.ItemAccessEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Gantry pad, gantry arm, and the suit they build. */
public final class Gantry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);

    public static final DeferredBlock<GantryPadBlock> PAD = BLOCKS.registerBlock("gantry_pad", GantryPadBlock::new,
            () -> metal().lightLevel(state -> new int[] {0, 5, 12}[state.getValue(GantryPadBlock.LIGHT)]));
    public static final DeferredBlock<GantryArmBlock> ARM = BLOCKS.registerBlock("gantry_arm", GantryArmBlock::new, Gantry::metal);
    public static final DeferredItem<BlockItem> PAD_ITEM = ITEMS.registerSimpleBlockItem(PAD);
    public static final DeferredItem<BlockItem> ARM_ITEM = ITEMS.registerSimpleBlockItem(ARM);

    /** Starts as a bare core with 0 of 4 sections. */
    public static final DeferredItem<Item> RIVET_SUIT = ITEMS.registerItem("rivet_suit", properties -> new SuitItem(properties, FormType.RIVET),
            () -> new Item.Properties().stacksTo(1).fireResistant().component(ModComponents.SUIT, SuitData.CORE));
    /** The same with 8 sections. */
    public static final DeferredItem<Item> STARLING_SUIT = ITEMS.registerItem("starling_suit", properties -> new SuitItem(properties, FormType.STARLING),
            () -> new Item.Properties().stacksTo(1).fireResistant().component(ModComponents.SUIT, SuitData.core(FormType.STARLING)));

    public static final Map<SuitModule, DeferredItem<ModuleItem>> MODULES = new EnumMap<>(SuitModule.class);

    static {
        for (SuitModule module : SuitModule.values()) {
            MODULES.put(module, ITEMS.registerItem(module.getSerializedName(), properties -> new ModuleItem(properties, module), () -> new Item.Properties().stacksTo(1)));
        }
    }

    /** In no tab and no recipe: only old worlds have it. */
    public static final DeferredItem<Item> OLD_NANOFORGE = ITEMS.registerItem(SuitModule.OLD_NANOFORGE, OldNanoforge::new, () -> new Item.Properties().stacksTo(1));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GantryPadBlockEntity>> PAD_ENTITY = BLOCK_ENTITIES.register("gantry_pad",
            () -> new BlockEntityType<>(GantryPadBlockEntity::new, PAD.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GantryArmBlockEntity>> ARM_ENTITY = BLOCK_ENTITIES.register("gantry_arm",
            () -> new BlockEntityType<>(GantryArmBlockEntity::new, ARM.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<GantryMenu>> MENU = MENUS.register("gantry_pad", () -> new MenuType<>(GantryMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(4F, 8F).sound(BlockSoundSets.COPPER).requiresCorrectToolForDrops()
                .noOcclusion().pushReaction(PushReaction.IMMOVEABLE);
    }

    /** Its paint, opaque, or 0 for bare metal. */
    public static int paint(ItemStack suit) {
        return DyedItemColor.getOrDefault(suit, 0);
    }

    public static SuitPaint colours(ItemStack suit) {
        SuitPaint.Accents accents = suit.getOrDefault(ModComponents.SUIT_COLOURS, SuitPaint.Accents.NONE);
        return new SuitPaint(paint(suit), accents.secondary(), accents.glow());
    }

    /** colour: 0 = as it was built. */
    public static void paint(ItemStack suit, SuitPaint.Channel channel, int colour) {
        SuitPaint now = colours(suit).with(channel, colour == 0 ? 0 : 0xFF000000 | colour);
        if (now.primary() == 0) suit.remove(DataComponents.DYED_COLOR);
        else suit.set(DataComponents.DYED_COLOR, new DyedItemColor(now.primary() & 0xFFFFFF));
        SuitPaint.Accents accents = new SuitPaint.Accents(now.secondary(), now.glow());
        if (accents.equals(SuitPaint.Accents.NONE)) suit.remove(ModComponents.SUIT_COLOURS);
        else suit.set(ModComponents.SUIT_COLOURS, accents);
    }

    /** The data of a suit item, never null. */
    public static SuitData data(ItemStack suit) {
        return suit.getOrDefault(ModComponents.SUIT, SuitData.CORE);
    }

    public static boolean isSuit(ItemStack stack) {
        return stack.getItem() instanceof SuitItem;
    }

    public static Item suit(FormType kind) {
        return switch (kind) {
            case STARLING -> STARLING_SUIT.get();
            case SILT -> Silt.IMPLANT.get();
            case SCULTECH -> Silt.SCULTECH.get();
            default -> RIVET_SUIT.get();
        };
    }

    /** The same without an id, for lists that are copied from: it gets its own when somebody puts it on. */
    public static ItemStack sample(FormType kind) {
        SuitData data = SuitData.whole(kind);
        ItemStack suit = new ItemStack(suit(kind));
        suit.set(ModComponents.SUIT, new SuitData(Optional.empty(), data.sections(), data.capacity(), data.modules(), kind, Optional.empty()));
        return suit;
    }

    /** Welded and full. */
    public static ItemStack charged(FormType kind) {
        SuitData data = SuitData.whole(kind);
        ItemStack suit = new ItemStack(suit(kind));
        suit.set(ModComponents.SUIT, data.withEnergy(data.capacity()));
        return suit;
    }

    /** Energy inside the suit item, stored in its SuitData. A bare core has nowhere to put any. */
    private static final class SuitEnergy extends ItemAccessEnergyHandler {
        SuitEnergy(ItemAccess access) {
            super(access, null, access.getResource().getOrDefault(ModComponents.SUIT.get(), SuitData.CORE).capacity(), 2_000); // the component is only used in the two methods below
        }

        @Override
        protected int getAmountFrom(ItemResource resource) {
            return resource.is(validItem) ? resource.getOrDefault(ModComponents.SUIT.get(), SuitData.CORE).energy() : 0;
        }

        @Override
        protected ItemResource update(ItemResource resource, int amount) {
            SuitData data = resource.getOrDefault(ModComponents.SUIT.get(), SuitData.CORE);
            return data.finished() ? resource.with(ModComponents.SUIT.get(), data.withEnergy(amount)) : ItemResource.EMPTY;
        }
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, PAD_ENTITY.get(), (pad, side) -> pad.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, PAD_ENTITY.get(), (pad, side) -> pad.supply);
        event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new SuitEnergy(access), RIVET_SUIT, STARLING_SUIT, Silt.IMPLANT, Silt.SCULTECH);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Gantry::capabilities);
    }

    private Gantry() {}
}
