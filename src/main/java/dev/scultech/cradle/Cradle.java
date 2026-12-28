package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Incubation cradle, biopsy probe, spore, and a symbiote as an item. */
public final class Cradle {
    /** 1 XP point a player pours in is this much ichor. A kill gives more, see {@link #killIchor}. */
    public static final int MB_PER_XP = 20;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SculTech.MODID);

    public static final DeferredBlock<CradleBlock> INCUBATION_CRADLE = BLOCKS.registerBlock("incubation_cradle", CradleBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(2.5F, 6F).sound(BlockSoundSets.BONE_BLOCK).noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE).lightLevel(state -> state.getValue(CradleBlock.LIT) ? 7 : 0));
    public static final DeferredItem<BlockItem> INCUBATION_CRADLE_ITEM = ITEMS.registerSimpleBlockItem(INCUBATION_CRADLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CradleBlockEntity>> CRADLE_ENTITY = BLOCK_ENTITIES.register("incubation_cradle",
            () -> new BlockEntityType<>(CradleBlockEntity::new, INCUBATION_CRADLE.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<CradleMenu>> CRADLE_MENU = MENUS.register("incubation_cradle",
            () -> new MenuType<>(CradleMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** What a spore remembers from a cradle that was broken. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Culture>> CULTURE = COMPONENTS.registerComponentType("culture",
            b -> b.persistent(Culture.CODEC).networkSynchronized(Culture.STREAM_CODEC));

    public static final DeferredItem<Item> BIOPSY_PROBE = ITEMS.registerItem("biopsy_probe", ProbeItem::new, () -> new Item.Properties().stacksTo(1));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LiftedSpawner>> LIFTED_SPAWNER_DATA = COMPONENTS.registerComponentType("lifted_spawner",
            b -> b.persistent(LiftedSpawner.CODEC).networkSynchronized(LiftedSpawner.STREAM_CODEC));
    /** Always carries LIFTED_SPAWNER_DATA. */
    public static final DeferredItem<Item> LIFTED_SPAWNER = ITEMS.registerItem("lifted_spawner", LiftedSpawnerItem::new, () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> SYMBIOTE_SPORE = ITEMS.registerItem("symbiote_spore", SporeItem::new, () -> new Item.Properties().stacksTo(16));
    /** Always carries ModComponents.SYMBIOTE. */
    public static final DeferredItem<Item> SYMBIOTE = ITEMS.registerItem("symbiote", SymbioteItem::new, () -> new Item.Properties().stacksTo(1));

    /** mB a dead creature gives to cradles, all together. Tough ones that drop little experience count by their health. */
    public static int killIchor(LivingEntity dead, int xp) {
        double points = Math.min(ModConfig.SYNCED.killPoints.get(), Math.max(xp, dead.getMaxHealth() * ModConfig.SYNCED.killHealth.get()));
        return (int) Math.round(points * ModConfig.SYNCED.killIchor.get());
    }

    /**
     * Equal shares for all these cradles. What one has no room for goes to the others: the fullest is served first, so one round is enough.
     *
     * @return the mB that are left
     */
    public static int absorb(ServerLevel level, Vec3 at, int ichor, List<CradleBlockEntity> cradles) {
        int left = ichor, hungry = cradles.size();
        for (CradleBlockEntity cradle : cradles) {
            int share = Math.ceilDiv(left, hungry--);
            int drunk = share - cradle.fill(share);
            left -= drunk;
            if (drunk <= 0) continue;
            cradle.stream(at.add(0, 0.6, 0), Math.clamp(drunk / MB_PER_XP, 4, 16));
            BlockPos pos = cradle.getBlockPos();
            level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.35, 0.1, 0.35, 0.01);
            if (left + drunk == ichor) level.playSound(null, pos, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.BLOCKS, 1F, 0.8F + level.getRandom().nextFloat() * 0.3F);
        }
        return left;
    }

    /** Loaded cradles with room whose glass is within reach, the fullest first. */
    public static List<CradleBlockEntity> hungry(ServerLevel level, Vec3 at) {
        double reach = ModConfig.SYNCED.killRange.get();
        List<CradleBlockEntity> found = new ArrayList<>();
        for (int x = Mth.floor(at.x - reach) >> 4; x <= Mth.floor(at.x + reach) >> 4; x++) {
            for (int z = Mth.floor(at.z - reach) >> 4; z <= Mth.floor(at.z + reach) >> 4; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                chunk.getBlockEntities().values().forEach(entity -> {
                    if (entity instanceof CradleBlockEntity cradle && cradle.ichor() < CradleBlockEntity.CAPACITY && middle(cradle).closerThan(at, reach)) found.add(cradle);
                });
            }
        }
        found.sort(Comparator.comparingInt(cradle -> -cradle.ichor()));
        return found;
    }

    /** What was in a broken block turns into experience, at the rate of kills, or they would give twice their experience. */
    public static void spill(ServerLevel level, BlockPos pos, int ichor) {
        int points = ichor / Math.max(MB_PER_XP, ModConfig.SYNCED.killIchor.get());
        if (points > 0) ExperienceOrb.award(level, Vec3.atCenterOf(pos), points);
    }

    private static Vec3 middle(CradleBlockEntity cradle) {
        return Vec3.atBottomCenterOf(cradle.getBlockPos()).add(0, 1, 0);
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> {
            CradleBlockEntity cradle = CradleBlock.entity(level, pos, state);
            return cradle == null ? null : cradle.tank;
        }, INCUBATION_CRADLE.get()));
        NeoForge.EVENT_BUS.addListener(Cradle::pourWithSomethingInTheOtherHand);
    }

    /** Vanilla skips the block when someone sneaks with anything in either hand. An empty main hand is enough to pour. */
    private static void pourWithSomethingInTheOtherHand(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isSecondaryUseActive() && event.getEntity().getMainHandItem().isEmpty()
                && event.getLevel().getBlockState(event.getPos()).is(INCUBATION_CRADLE)) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    private Cradle() {}
}
