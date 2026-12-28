package dev.scultech.machine;

import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.logistics.Ichor;
import dev.scultech.logistics.NodeThings;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.ValueIOSerializable;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * The growth around a monster spawner. The spawner stays the vanilla block: this is only data on its block entity, and while it is there
 * BaseSpawnerMixin lets it tick instead of the spawner. Take it off and the spawner is as it was.
 */
public final class Harvester implements ValueIOSerializable {
    /** The tank looks this full to others, in steps: not every mB is sent. */
    public static final int STEPS = 16;

    private final SpawnerBlockEntity spawner;
    /** Only gives. */
    public final FluidStore tank;
    private final List<BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction>> around = new ArrayList<>(6);
    private int next, progress;
    private boolean working;
    /** What the clients were told, and on a client what it was told. */
    private int step;

    /** Clients only: how full it is drawn, now and a tick before. */
    private float fill = -1, fillBefore;

    public Harvester(IAttachmentHolder holder) {
        spawner = (SpawnerBlockEntity) holder;
        tank = new FluidStore(spawner, true, true, ModConfig.SYNCED.harvesterTank::get, spawner::setChanged) {
            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }

    public static @Nullable Harvester on(@Nullable BlockEntity entity) {
        return entity instanceof SpawnerBlockEntity spawner ? spawner.getExistingDataOrNull(ModAttachments.HARVESTER) : null;
    }

    public boolean working() {
        return working;
    }

    // ---- on and off. Server only.

    /** False if there already is one. */
    public static boolean attach(ServerLevel level, SpawnerBlockEntity spawner) {
        if (on(spawner) != null) return false;
        spawner.setData(ModAttachments.HARVESTER, new Harvester(spawner));
        changed(level, spawner);
        return true;
    }

    /** False if there was none: then somebody else has already got the item. */
    public static boolean detach(ServerLevel level, SpawnerBlockEntity spawner) {
        if (!remove(level, spawner)) return false;
        changed(level, spawner);
        return true;
    }

    private static boolean remove(ServerLevel level, SpawnerBlockEntity spawner) {
        Harvester harvester = spawner.removeData(ModAttachments.HARVESTER);
        if (harvester == null) return false;
        Cradle.spill(level, spawner.getBlockPos(), harvester.tank.amount());
        harvester.tank.set(FluidStack.EMPTY); // a pipe may still hold it
        return true;
    }

    /** The spawner is mined, blown up, lifted or replaced. See BlockEntityMixin. */
    public static void spawnerGone(SpawnerBlockEntity spawner) {
        if (spawner.getLevel() instanceof ServerLevel level && remove(level, spawner)) Block.popResource(level, spawner.getBlockPos(), new ItemStack(Machines.SPAWNER_HARVESTER.get()));
    }

    /** Pipes and nodes find a tank here, or no longer. */
    private static void changed(ServerLevel level, SpawnerBlockEntity spawner) {
        BlockPos pos = spawner.getBlockPos();
        BlockState state = spawner.getBlockState();
        level.invalidateCapabilities(pos);
        state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        level.updateNeighborsAt(pos, state.getBlock());
        NodeThings.lookAgain(level, pos);
    }

    // ---- every tick, instead of the spawner

    /** @param mob whether the spawner holds anything */
    public void serverTick(ServerLevel level, BlockPos pos, boolean mob) {
        int room = ModConfig.SYNCED.harvesterTank.get() - tank.amount();
        working = mob && room > 0;
        if (working && ++progress >= ModConfig.SYNCED.harvesterTicks.get()) {
            progress = 0;
            tank.set(new FluidStack(Ichor.FLUID.get(), tank.amount() + Math.min(room, ModConfig.SYNCED.harvesterIchor.get())));
        }
        if (tank.amount() > 0) push(level, pos);
        int now = step();
        if (now == step) return;
        step = now;
        spawner.syncData(ModAttachments.HARVESTER.get());
    }

    private int step() {
        return Math.min(STEPS, Math.ceilDiv(tank.amount() * STEPS, Math.max(1, ModConfig.SYNCED.harvesterTank.get()))) * 2 + (working ? 1 : 0);
    }

    /** Into whatever touches it and takes ichor, one side after the other. */
    private void push(ServerLevel level, BlockPos pos) {
        if (around.isEmpty()) {
            for (Direction side : Direction.values()) {
                around.add(BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, level, pos.relative(side), side.getOpposite(), () -> !spawner.isRemoved(), () -> {}));
            }
        }
        int first = next;
        for (int i = 0; i < 6 && tank.amount() > 0; i++) {
            int side = (first + i) % 6;
            if (ResourceHandlerUtil.move(tank, around.get(side).getCapability(), resource -> true, tank.amount(), null) > 0) next = (side + 1) % 6;
        }
    }

    // ---- clients

    /** All that were ticked on this client. Whoever draws them drops those that are gone. */
    public static final Set<SpawnerBlockEntity> SEEN = Collections.newSetFromMap(new WeakHashMap<>());

    public void clientTick(Level level, BlockPos pos) {
        SEEN.add(spawner);
        float now = (float) (step >> 1) / STEPS;
        if (fill < 0) fill = now;
        fillBefore = fill;
        fill += (now - fill) * 0.15F;
        if (!working) return;
        RandomSource random = level.getRandom();
        if (random.nextInt(12) == 0) {
            // Rises from the cage into the bulb.
            level.addParticle(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5 + random.triangle(0, 0.25), pos.getY() + 0.45, pos.getZ() + 0.5 + random.triangle(0, 0.25), 0, 0.04, 0);
        }
        if (random.nextInt(40) == 0) level.addParticle(ParticleTypes.SCULK_CHARGE_POP, pos.getX() + 0.5 + random.triangle(0, 0.6), pos.getY() + 1.15, pos.getZ() + 0.5 + random.triangle(0, 0.6), 0, 0.02, 0);
        // With the pulse that is drawn.
        int beat = Math.floorMod((int) level.getGameTime() + phase(pos), BEAT);
        if (beat == 0) level.playLocalSound(pos, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 0.18F, 1.5F, false);
        if (random.nextInt(160) == 0) level.playLocalSound(pos, SoundEvents.SCULK_CLICKING, SoundSource.BLOCKS, 0.3F, 0.7F, false);
    }

    /** Ticks from one beat to the next. */
    public static final int BEAT = 50;

    /** So that two of them do not beat as one. */
    public static int phase(BlockPos pos) {
        return (int) Math.floorMod(pos.asLong() * 31, (long) BEAT);
    }

    public float fill(float partial) {
        return Mth.lerp(partial, fillBefore, Math.max(0, fill));
    }

    // ---- saved and sent

    @Override
    public void serialize(ValueOutput output) {
        output.putInt("progress", progress);
        tank.serialize(output.child("tank"));
    }

    @Override
    public void deserialize(ValueInput input) {
        progress = input.getIntOr("progress", 0);
        tank.deserialize(input.childOrEmpty("tank"));
    }

    public static final AttachmentSyncHandler<Harvester> SYNC = new AttachmentSyncHandler<>() {
        @Override
        public void write(RegistryFriendlyByteBuf buf, Harvester harvester, boolean initialSync) {
            buf.writeByte(harvester.step());
        }

        @Override
        public Harvester read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, @Nullable Harvester before) {
            Harvester harvester = before == null ? new Harvester(holder) : before;
            harvester.step = buf.readByte();
            harvester.working = (harvester.step & 1) == 1;
            return harvester;
        }
    };

    /** What the wrench does. */
    public static void takeOff(ServerPlayer player, SpawnerBlockEntity spawner) {
        ServerLevel level = player.level();
        if (!detach(level, spawner)) return;
        if (!player.hasInfiniteMaterials()) NodeThings.give(player, new ItemStack(Machines.SPAWNER_HARVESTER.get()));
        HarvesterItem.burst(level, spawner.getBlockPos());
        level.playSound(null, spawner.getBlockPos(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 1F, 1.3F);
    }
}
