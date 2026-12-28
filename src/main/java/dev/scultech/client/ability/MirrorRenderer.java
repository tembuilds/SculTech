package dev.scultech.client.ability;

import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.ability.Mirror;
import dev.scultech.client.render.starling.FlightPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Pose;
import net.neoforged.bus.api.IEventBus;
import org.jspecify.annotations.Nullable;

/** The copy that a Mirror Swarm builds: drawn as its owner looks right now, standing still. */
final class MirrorRenderer extends EntityRenderer<Mirror, MirrorRenderer.State> {
    /** Ticks until enough nanobots have arrived to look like somebody, see Raids. */
    private static final int BUILT = 9;

    static final class State extends EntityRenderState {
        @Nullable AvatarRenderState copy;
    }

    private MirrorRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5F;
    }

    static void register(IEventBus modBus) {
        var renderers = DependentDeferredRegister.createEntityRenderers(SculTech.MODID);
        renderers.registerRenderer(Mirror.TYPE, MirrorRenderer::new);
        renderers.register(modBus);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    @SuppressWarnings("unchecked") // the renderer of a player takes players
    public void extractRenderState(Mirror mirror, State state, float partial) {
        super.extractRenderState(mirror, state, partial);
        state.copy = null;
        if (mirror.tickCount < BUILT || !(mirror.getOwner() instanceof AbstractClientPlayer owner)) return;
        AvatarRenderState copy = ((AvatarRenderer<AbstractClientPlayer>) (EntityRenderer<?, ?>) entityRenderDispatcher.getRenderer(owner)).createRenderState(owner, partial);
        copy.id = mirror.getId(); // or beams would come out of its hand
        copy.x = state.x;
        copy.y = state.y;
        copy.z = state.z;
        copy.lightCoords = state.lightCoords;
        copy.bodyRot = mirror.getYRot();
        copy.yRot = copy.xRot = copy.walkAnimationSpeed = copy.swimAmount = 0F;
        copy.isCrouching = copy.isInvisible = copy.isInvisibleToPlayer = copy.isFallFlying = copy.isPassenger = copy.hasRedOverlay = false;
        copy.pose = Pose.STANDING;
        copy.nameTag = null;
        copy.scoreText = null;
        copy.setRenderData(FlightPose.KEY, null);
        state.copy = copy;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.copy == null) return;
        ((EntityRenderer<?, AvatarRenderState>) (EntityRenderer<?, ?>) entityRenderDispatcher.getRenderer(state.copy)).submit(state.copy, pose, collector, camera);
    }
}
