package dev.scultech.logistics;

import dev.scultech.SculTech;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.InfiniteResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Ichor as a real fluid: the fluid, its block in the world and its bucket. */
public final class Ichor {
    public static final TagKey<Fluid> TAG = TagKey.create(Registries.FLUID, SculTech.id("ichor"));
    public static final int LIGHT = 9;

    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, SculTech.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);

    /** In this game version one fluid is both still and flowing. */
    public static final DeferredHolder<Fluid, IchorFluid> FLUID = FLUIDS.register("ichor", () -> new IchorFluid(Fluid.Properties.of()
            .bucketItem(ResourceKey.create(Registries.ITEM, SculTech.id("ichor_bucket")))
            .soundEvent(SoundEvents.BUCKET_FILL_LAVA)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)
            .descriptionId("block.scultech.ichor")
            .explosionResistance(100F)
            .drag(0.6F)
            .fallDistanceMultiplier(0F)
            .fogType(FogType.WATER) // the colour and the distance come from IchorClient
            .useCameraPositionForFogDetection()
            .canDrown(false)
            .canExtinguish(true)
            .lightEmission(LIGHT)));
    public static final DeferredBlock<LiquidBlock> BLOCK = BLOCKS.registerBlock("ichor", properties -> new LiquidBlock(FLUID.get(), properties),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WARPED_WART_BLOCK).replaceable().noCollision().strength(100F).lightLevel(state -> LIGHT)
                    .pushReaction(PushReaction.POPPED).noLootTable().liquid().noSound());
    public static final DeferredItem<BucketItem> BUCKET = ITEMS.registerItem("ichor_bucket", properties -> new BucketItem(FLUID.get(), properties),
            () -> new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1).dispensed(DispenseBehaviorIds.FILLED_BUCKET));

    public static boolean is(FluidResource resource) {
        return resource.is(TAG);
    }

    public static FluidResource resource() {
        return FluidResource.of(FLUID.get());
    }

    /** Never runs dry and takes nothing back. */
    public static ResourceHandler<FluidResource> endless() {
        return new InfiniteResourceHandler<>(resource()) {
            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return 0;
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                return false;
            }
        };
    }

    static void register(IEventBus modBus) {
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }

    private Ichor() {}
}
