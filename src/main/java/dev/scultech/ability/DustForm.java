package dev.scultech.ability;

import static dev.scultech.ability.Abilities.DUST_FORM;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.form.FormState;
import dev.scultech.registry.ModAttachments;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jspecify.annotations.Nullable;

/**
 * A SILT as a cloud of dust: flies through walls like a spectator, touches nothing and is touched by nothing. {@link FormState#dust} says who is one, and is saved,
 * so whoever comes back from a crash as dust is put right in their first tick. Only the server ends it; the player's own game moves them until then, see client.ability.Drive.
 */
@EventBusSubscriber(modid = SculTech.MODID)
public final class DustForm {
    private static final int SLACK = 4;
    /** Blocks around them that are searched for room. */
    private static final int SEARCH = 16;
    /** The nearest first. */
    private static final List<BlockPos> AROUND = StreamSupport.stream(BlockPos.betweenClosed(-SEARCH, -SEARCH, -SEARCH, SEARCH, SEARCH, SEARCH).spliterator(), false).map(BlockPos::immutable)
            .filter(pos -> pos.distSqr(BlockPos.ZERO) <= SEARCH * SEARCH).sorted(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO))).toList();

    /** The own player's game does not wait for the server. */
    private static Predicate<Player> foreseen = player -> false;

    /** For the client half of the mod. */
    public static void foresee(Predicate<Player> own) {
        foreseen = own;
    }

    /** Both sides. */
    public static boolean is(Player player) {
        return ModAttachments.form(player).dust() || player.level().isClientSide() && foreseen.test(player);
    }

    public static int ticks() {
        return Math.max(1, (int) Math.round(ModConfig.SYNCED.dustSeconds.get() * 20));
    }

    // ---- server ----

    static void begin(ServerPlayer player, Motion motion) {
        Cutter.hold(player, motion, false);
        NanoCombat.shield(player, false);
        player.stopUsingItem();
        // It is paid for; the wait begins when it ends.
        cooldown(player, 0);
        motion.dustUntil = player.level().getGameTime() + ticks();
        motion.dustSafe = player.position();
        ModAttachments.setForm(player, ModAttachments.form(player).withDust(true));
        player.noPhysics = true; // their next step may arrive before their next tick
        AbilityServer.carry(player, motion, SLACK);
        AbilityServer.show(player, Kind.DUST, Vec3.ZERO, ticks(), false);
    }

    static void tick(ServerPlayer player, Motion motion) {
        if (motion.dustUntil == 0) return;
        AbilityServer.carry(player, motion, SLACK);
        player.clearFire();
        if (player.level().getGameTime() >= motion.dustUntil || player.isPassenger()) end(player);
        else if (free(player, player.position())) motion.dustSafe = player.position();
    }

    /** Dust without a time to end: saved in the middle of it, or copied from somebody who died. */
    static void recover(ServerPlayer player) {
        Motion motion = player.getExistingDataOrNull(Abilities.MOTION);
        if (!ModAttachments.form(player).dust() || motion != null && motion.dustUntil > 0) return;
        if (player.level().isLoaded(player.blockPosition())) end(player);
    }

    static void end(ServerPlayer player) {
        if (!ModAttachments.form(player).dust()) return;
        Motion motion = AbilityServer.motion(player);
        Vec3 last = motion.dustSafe;
        motion.dustUntil = 0;
        motion.dustSafe = null;
        if (player.isAlive() && !player.isSpectator() && !free(player, player.position())) {
            Vec3 room = room(player);
            if (room == null && last != null && free(player, last)) room = last;
            if (room != null) player.teleportTo(room.x, room.y, room.z);
            else SculTech.LOGGER.warn("No room near {} for {} to reform", player.blockPosition(), player.getPlainTextName());
        }
        player.noPhysics = player.isSpectator();
        AbilityServer.carry(player, motion, SLACK);
        cooldown(player, Abilities.cooldown(player, DUST_FORM));
        ModAttachments.setForm(player, ModAttachments.form(player).withDust(false));
        AbilityServer.show(player, Kind.DUST, Vec3.ZERO, 0, true);
    }

    private static void cooldown(ServerPlayer player, int ticks) {
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withCooldown(DUST_FORM, player.level().getGameTime(), ticks));
    }

    /** They could stand there: no block, no lava, not under the world or beyond its border. */
    private static boolean free(ServerPlayer player, Vec3 feet) {
        ServerLevel level = player.level();
        AABB box = player.getDimensions(Pose.STANDING).makeBoundingBox(feet).deflate(1.0E-5);
        return feet.y >= level.getMinY() && level.getWorldBorder().isWithinBounds(box) && level.noBlockCollision(player, box)
                && BlockPos.betweenClosedStream(box).noneMatch(pos -> level.getFluidState(pos).is(FluidTags.LAVA));
    }

    private static @Nullable Vec3 room(ServerPlayer player) {
        ServerLevel level = player.level();
        BlockPos middle = player.blockPosition();
        double side = player.getDimensions(Pose.STANDING).width() / 2 + 1.0E-3;
        for (BlockPos step : AROUND) {
            BlockPos pos = middle.offset(step);
            if (pos.getY() < level.getMinY() || !level.isLoaded(pos)) continue;
            VoxelShape floor = level.getBlockState(pos).getCollisionShape(level, pos);
            double high = floor.isEmpty() ? 0 : floor.max(Direction.Axis.Y);
            if (high >= 1) continue;
            Vec3 feet = new Vec3(Math.clamp(player.getX(), pos.getX() + side, pos.getX() + 1 - side), pos.getY() + high, Math.clamp(player.getZ(), pos.getZ() + side, pos.getZ() + 1 - side));
            if (free(player, feet)) return feet;
        }
        return null;
    }

    /** Before they are saved. */
    @SubscribeEvent
    static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) end(player);
    }

    @SubscribeEvent
    static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !ModAttachments.form(player).dust()) return;
        AbilityServer.motion(player).dustSafe = null; // that was in the other one
        end(player);
    }

    // ---- nothing hits a cloud of dust, and it touches nothing ----

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void pass(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && is(player) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void strike(AttackEntityEvent event) {
        if (is(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void dig(PlayerInteractEvent.LeftClickBlock event) {
        if (is(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void dig(BreakBlockEvent event) {
        if (is(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void use(PlayerInteractEvent.RightClickBlock event) {
        if (is(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void use(PlayerInteractEvent.RightClickItem event) {
        if (is(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void use(PlayerInteractEvent.EntityInteract event) {
        if (is(event.getEntity())) event.setCanceled(true);
    }

    private DustForm() {}
}
