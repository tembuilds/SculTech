package dev.scultech.client.ability;

import static dev.scultech.ability.Abilities.BLAST;
import static dev.scultech.ability.Abilities.ECHO_SPEED;
import static dev.scultech.ability.Abilities.available;
import static dev.scultech.ability.Abilities.echoTicks;

import com.google.common.reflect.TypeToken;
import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

/** Outlines for this player only. A creature lights up when the ring reaches it and fades at the end. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class Echolocation {
    private static final int FADE = 15;
    /** Entity id to the time at which its outline begins. */
    private static final Int2IntOpenHashMap FROM = new Int2IntOpenHashMap();
    /** Entity id to the time at which it was last heard. */
    private static final Int2IntOpenHashMap HEARD = new Int2IntOpenHashMap();
    /** Ticks. */
    private static final int HEARD_FOR = 20;

    static void reveal(List<Integer> ids) {
        Minecraft minecraft = Minecraft.getInstance();
        for (int id : ids) {
            Entity entity = minecraft.level.getEntity(id);
            if (entity != null) FROM.put(id, AbilityEffects.time + (int) (entity.distanceTo(minecraft.player) / ECHO_SPEED));
        }
    }

    static void clear() {
        FROM.clear();
        HEARD.clear();
    }

    /** Keen Ears, once each tick: who moves near a Howler is heard. Sneaking and standing still are silent. */
    static void listen(ClientLevel level, @Nullable LocalPlayer player) {
        double range = ModConfig.SYNCED_SPEC.isLoaded() ? ModConfig.SYNCED.keenEars.get() : 0;
        if (player == null || range <= 0 || !available(player, BLAST)) {
            HEARD.clear();
            return;
        }
        HEARD.int2IntEntrySet().removeIf(entry -> AbilityEffects.time - entry.getIntValue() > HEARD_FOR);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(range), e -> e.getRootVehicle() != player.getRootVehicle() && e.isAlive() && !e.isSpectator())) {
            double x = entity.getX() - entity.xo, y = entity.getY() - entity.yo, z = entity.getZ() - entity.zo;
            if (x * x + y * y + z * z > 0.0009 && !entity.isSteppingCarefully() && entity.distanceToSqr(player) <= range * range) HEARD.put(entity.getId(), AbilityEffects.time);
        }
    }

    /** 0 = not outlined. */
    private static int outline(Entity entity) {
        int echo = found(entity);
        int since = AbilityEffects.time - HEARD.getOrDefault(entity.getId(), Integer.MIN_VALUE / 2);
        if (echo != 0 || since > HEARD_FOR) return echo;
        return ARGB.opaque(ARGB.scaleRGB(AbilityEffects.colour(Minecraft.getInstance().player), 0.7F * Math.min(1F, (HEARD_FOR - since + 1) / 12F)));
    }

    private static int found(Entity entity) {
        int age = AbilityEffects.time - FROM.getOrDefault(entity.getId(), Integer.MAX_VALUE / 2);
        int ticks = echoTicks(Minecraft.getInstance().player);
        if (age < 0 || age >= ticks) return 0;
        // Flares up when found, then beats like a heart, then goes.
        float light = age < 6 ? 1.3F - age * 0.05F : 0.85F + 0.15F * Mth.sin(age * 0.45F);
        light *= Math.min(1F, (ticks - age) / (float) FADE);
        return ARGB.opaque(ARGB.scaleRGB(AbilityEffects.colour(Minecraft.getInstance().player), Math.clamp(light, 0.12F, 1F)));
    }

    /** Runs for every entity in every frame, so keep it cheap. */
    @SubscribeEvent
    static void modifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<EntityRenderer<Entity, EntityRenderState>>() {}, (entity, state) -> {
            if (FROM.isEmpty() && HEARD.isEmpty()) return;
            int colour = outline(entity);
            if (colour != 0) state.outlineColor = colour;
        });
    }

    /** The game skips creatures in places that were never in view, such as closed caves. Those are the point of it, so add them. */
    @SubscribeEvent
    static void addHidden(ExtractLevelRenderStateEvent event) {
        if (FROM.isEmpty() && HEARD.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        int ticks = echoTicks(minecraft.player);
        FROM.int2IntEntrySet().removeIf(entry -> AbilityEffects.time - entry.getIntValue() >= ticks);
        ClientLevel level = event.getLevel();
        Frustum frustum = event.getFrustum();
        Vec3 camera = event.getCamera().position();
        long fade = Util.toMillis(minecraft.options.chunkSectionFadeInTime().get());
        IntOpenHashSet ids = new IntOpenHashSet(FROM.keySet());
        ids.addAll(HEARD.keySet());
        for (int id : ids) {
            Entity entity = level.getEntity(id);
            if (entity == null || entity == event.getCamera().entity() || outline(entity) == 0) continue;
            float partial = event.getDeltaTracker().getGameTimeDeltaPartialTick(!level.tickRateManager().isEntityFrozen(entity));
            if (event.getLevelExtractor().isEntityVisible(entity, frustum, camera.x, camera.y, camera.z, partial, fade)) continue;
            if (!frustum.isVisible(entity.getBoundingBox().inflate(0.5))) continue;
            event.getRenderState().entityRenderStates.add(minecraft.getEntityRenderDispatcher().extractEntity(entity, partial));
        }
    }

    private Echolocation() {}
}
