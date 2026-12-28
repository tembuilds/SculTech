package dev.scultech.cradle;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.cradle.ExtractionPayloads.End;
import dev.scultech.cradle.ExtractionPayloads.Offer;
import dev.scultech.cradle.ExtractionPayloads.Outcome;
import dev.scultech.cradle.ExtractionPayloads.Round;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The game of skill that decides whether a spawner comes along or is destroyed. A pulse runs around a ring, and each time it is stopped on the node one root
 * is cut. The client says when it stopped the pulse, by its own clock, so that a slow connection costs nobody anything. Whether that hits is judged here.
 * Nothing is saved: after a disconnect or a restart the spawner stands there as before.
 */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Extraction {
    /** ms before the pulse starts: the first time, and after each cut. */
    private static final int FIRST = 1_100, NEXT = 650;
    /** ms a message may be late. */
    private static final int LAG = 3_000;
    /** Turns of the pulse before it counts as a miss. */
    private static final int TURNS = 2;
    /** ms a turn takes for the first root and for the last. */
    private static final int SLOW = 2_600, FAST = 1_550;
    /** Degrees the light is wide for the first root and for the last. */
    private static final float WIDE = 56F, NARROW = 34F;

    /** One per player. */
    private static final Map<UUID, Extraction> ALL = new HashMap<>();

    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos pos;
    private final SpawnerBlockEntity spawner;
    /** null while the player still reads the warning. */
    private Round round;
    private long sent;

    private Extraction(ServerPlayer player, BlockPos pos, SpawnerBlockEntity spawner) {
        this.player = player;
        this.level = player.level();
        this.pos = pos.immutable();
        this.spawner = spawner;
    }

    private static int roots() {
        return ModConfig.SYNCED.extractRoots.get();
    }

    /** Somebody is cutting it loose. It spawns nothing for as long, and nobody else can begin. */
    public static boolean busy(Level level, BlockPos pos) {
        if (ALL.isEmpty()) return false;
        for (Extraction any : ALL.values()) if (any.round != null && any.level == level && any.pos.equals(pos)) return true;
        return false;
    }

    /** Shows the warning. Costs nothing yet. */
    static void offer(ServerPlayer player, BlockPos pos, SpawnerBlockEntity spawner) {
        Extraction old = ALL.get(player.getUUID());
        if (old != null && old.round != null) return;
        ALL.put(player.getUUID(), new Extraction(player, pos, spawner));
        send(player, new Offer(roots(), ModConfig.SYNCED.extractMisses.get()));
    }

    private static void send(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload); // the players of the game tests have none
    }

    public static void begin(ServerPlayer player, long now) {
        Extraction game = ALL.get(player.getUUID());
        if (game == null || game.round != null) return;
        String refused = !game.stands() || !ProbeItem.allowed(player, game.pos) ? "" : busy(game.level, game.pos) ? "busy" : player.getInventory().getFreeSlot() < 0 ? "no_room" : null;
        if (refused != null) {
            if (!refused.isEmpty()) ProbeItem.refuse(player, game.pos, "message.scultech.probe." + refused, 0.6F);
            game.end(Outcome.OVER);
            return;
        }
        sound(game, SoundEvents.SCULK_CLICKING, 1F, 0.7F);
        game.next(0, 0, 0F, FIRST, now);
    }

    /** @param at ms since the pulse started, as the player saw it */
    public static void cut(ServerPlayer player, int number, int at, long now) {
        Extraction game = ALL.get(player.getUUID());
        if (game == null || game.round == null || game.round.number() != number || at < 0) return;
        long most = now - game.sent - game.round.lead();
        // Not from the future, and no older than a bad connection explains.
        game.judge((int) Math.clamp(at, Math.max(0, most - LAG), Math.max(0, most + 250)), now);
    }

    /** Closed the screen. While reading the warning that is free. */
    public static void leave(ServerPlayer player) {
        Extraction game = ALL.get(player.getUUID());
        if (game == null) return;
        if (game.round == null) ALL.remove(player.getUUID());
        else game.lose();
    }

    private void judge(int at, long now) {
        float angle = round.angle(at);
        if (at <= round.limit() && round.hits(at)) {
            int cut = round.cut() + 1;
            others(SoundEvents.SCULK_BLOCK_CHARGE, 1F, 0.8F + cut * 0.1F);
            level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.5, 0.2, 0.5, 0.02);
            if (cut >= round.roots()) win();
            else next(cut, round.misses(), angle, NEXT, now);
            return;
        }
        others(SoundEvents.SCULK_CLICKING_STOP, 1F, 0.6F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.01);
        if (round.misses() >= round.allowed()) lose();
        else next(round.cut(), round.misses() + 1, angle, NEXT, now);
    }

    /** The pulse goes on from where it stopped, the other way round, and the light is never right in front of it. */
    private void next(int cut, int misses, float from, int lead, long now) {
        RandomSource random = level.getRandom();
        int roots = round == null ? roots() : round.roots(), allowed = round == null ? ModConfig.SYNCED.extractMisses.get() : round.allowed(), number = round == null ? 0 : round.number() + 1;
        float hard = roots < 2 ? 0F : cut / (roots - 1F);
        float way = round == null ? 1F : -Math.signum(round.speed());
        float turn = (float) (Mth.lerp(hard, SLOW, FAST) / ModConfig.SYNCED.extractSpeed.get());
        float width = (float) Math.clamp(Mth.lerp(hard, WIDE, NARROW) * ModConfig.SYNCED.extractLight.get(), 4.0, 180.0);
        float light = from + way * (width / 2F + 70F + random.nextFloat() * (270F - width));
        round = new Round(number, roots, cut, misses, allowed, from, way * 360F / turn, Mth.wrapDegrees(light), width, lead, Math.round(turn * TURNS));
        sent = now;
        send(player, round);
    }

    private void win() {
        // Whoever protects land is asked once more, and a full inventory only means that it drops.
        end(ProbeItem.takeSpawner(player, pos) ? Outcome.WON : Outcome.OVER);
    }

    private void lose() {
        end(Outcome.LOST);
        if (level.getBlockEntity(pos) != spawner) return;
        level.destroyBlock(pos, false, player);
        level.sendParticles(ParticleTypes.SCULK_SOUL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.35, 0.35, 0.35, 0.04);
        sound(this, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.7F, 1.4F);
        player.sendOverlayMessage(Component.translatable("message.scultech.probe.destroyed"));
    }

    private void end(Outcome outcome) {
        ALL.remove(player.getUUID(), this);
        send(player, new End(outcome));
    }

    /** What the player did not do themself costs nothing: the spawner is gone, or they died or were taken away. */
    private boolean stands() {
        return player.isAlive() && !player.isRemoved() && player.level() == level && player.isWithinBlockInteractionRange(pos, 4.0) && level.isLoaded(pos) && level.getBlockEntity(pos) == spawner;
    }

    /** Heard by everybody but the player: their screen makes the same noise without waiting. */
    private void others(SoundEvent sound, float volume, float pitch) {
        level.playSound(player, pos, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void sound(Extraction game, SoundEvent sound, float volume, float pitch) {
        game.level.playSound(null, game.pos, sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void tick(long now) {
        if (ALL.isEmpty()) return;
        for (Extraction game : List.copyOf(ALL.values())) {
            if (!game.stands()) game.end(Outcome.OVER);
            // Nobody answers. The client says so itself when time is up, this is for those that do not.
            else if (game.round != null && now - game.sent > game.round.lead() + game.round.limit() + LAG) game.judge(game.round.limit() + 1, now);
        }
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        tick(Util.getMillis());
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        ALL.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        ALL.clear();
    }

    /** For tests: the round a player is in. */
    public static Round round(ServerPlayer player) {
        Extraction game = ALL.get(player.getUUID());
        return game == null ? null : game.round;
    }
}
