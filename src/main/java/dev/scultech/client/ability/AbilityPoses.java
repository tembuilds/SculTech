package dev.scultech.client.ability;

import dev.scultech.ability.Sculk;
import dev.scultech.ability.SuitAbility;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormPoses;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.FormVisual;
import dev.scultech.client.render.scultech.ScultechRenderer;
import static dev.scultech.ability.Abilities.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.SculTech;
import dev.scultech.client.render.silt.SiltMotion;
import dev.scultech.client.render.symbiote.Limbs;
import dev.scultech.form.FormState;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * How a body moves with an ability. Made only of poses the game has: adding an arm pose needs a file that belongs to others.
 * Also finds out where the hands end up, by looking at the posed model.
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
final class AbilityPoses {
    private static final SwingAnimation TWIST = new SwingAnimation(SwingAnimationType.NONE, 6), CHOP = new SwingAnimation(SwingAnimationType.WHACK, 6);

    static void register(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(T avatar, AvatarRenderState state) {
                Acting acting = AbilityEffects.ACTING.get(avatar.getId());
                if (acting == null || !(avatar instanceof Player player)) return;
                // The first person hand is drawn from the same state, but has its own movement below.
                Minecraft minecraft = Minecraft.getInstance();
                if (player == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) return;
                FormState form = ModAttachments.form(player);
                if (form.ready()) pose(player, state, acting, AbilityEffects.time + state.partialTick);
            }
        });
    }

    private static void pose(Player player, AvatarRenderState state, Acting acting, float now) {
        float fired = Acting.progress(acting.fired, now, acting.firedCharged ? 14F : 9F);
        if (acting.lance >= 0 || fired >= 0) {
            brace(state);
            if (fired >= 0) swing(state, TWIST, fired); // the shot turns the shoulders
        }
        if (acting.leap >= 0) state.isCrouching = true;
        float lashed = Acting.progress(acting.lashed, now, AbilityDrawing.WHIP_LIFE);
        if (lashed >= 0) {
            aim(state);
            swing(state, CHOP, Math.min(0.99F, lashed * 1.15F));
        }
        boolean twin = Sculk.worn(player), crosses = now < acting.crossEnds;
        if (twin) {
            if (acting.rope != null || crosses || acting.blast >= 0 || now - acting.blasted < 8F) state.leftArmPose = ArmPose.TOOT_HORN;
            if (crosses) state.rightArmPose = ArmPose.TOOT_HORN;
            float open = Math.max(Acting.charge(acting.fuse, now, 12F), now < acting.confluenceEnds ? 1F : 1F - Acting.charge(Math.max(0, acting.confluenceEnds), now, 8F));
            if (open > 0F && (acting.fuse >= 0 || acting.confluenceEnds > 0)) {
                state.setRenderData(ScultechRenderer.OPEN, open);
                state.rightArmPose = state.leftArmPose = FormPoses.SCENE.getValue();
            }
        } else if (acting.rope != null) brace(state); // hauls it in with both hands
        float slammed = Acting.progress(acting.slammed, now, 10F);
        if (slammed >= 0) {
            state.isCrouching = true;
            swing(state, CHOP, slammed);
        }
        if (now < acting.bulwark) {
            state.isCrouching = true;
            state.rightArmPose = state.leftArmPose = ArmPose.BLOCK;
        }
        float pounced = Acting.progress(acting.pounced, now, 8F);
        if (pounced < 0) pounced = Acting.progress(acting.burst, now, SuitAbility.burstTicks());
        if (pounced >= 0) {
            // A dive: the lean of a swimmer, at the moment of the stroke when both arms reach out ahead.
            state.rightArmPose = state.leftArmPose = ArmPose.EMPTY;
            state.swimAmount = 0.75F * Mth.sin(Mth.PI * (float) Math.sqrt(pounced));
            state.walkAnimationPos = 25.99F;
            state.walkAnimationSpeed = 0F;
            state.currentSwing = null;
        }
        if (acting.cling == 0 && acting.rope == null && Limbs.hangs(player)) {
            // Carried: the legs only trail behind.
            state.walkAnimationPos = 2.2F + 0.1F * Mth.sin(now * 0.09F);
            state.walkAnimationSpeed = 0.28F;
        }
        if (acting.cling != 0) {
            // Hand over hand: quick grabs, one arm high while the other pulls. Holding on, both are up.
            float climbed = Mth.lerp(state.partialTick, acting.climbedBefore, acting.climbed);
            boolean right = (int) (climbed / Mth.PI) % 2 == 0, climbing = acting.cling == 1;
            state.rightArmPose = right || !climbing ? ArmPose.SPYGLASS : ArmPose.BLOCK;
            state.leftArmPose = !right || !climbing ? ArmPose.SPYGLASS : ArmPose.BLOCK;
            state.xRot = Math.min(state.xRot, -25F);
            state.walkAnimationPos = climbed / 0.6662F;
            state.walkAnimationSpeed = 0.45F;
            state.currentSwing = null;
        }
    }

    private static void aim(AvatarRenderState state) {
        if (state.mainArm == HumanoidArm.RIGHT) state.rightArmPose = ArmPose.TOOT_HORN;
        else state.leftArmPose = ArmPose.TOOT_HORN;
    }

    /** Arm straight ahead, the other hand steadies it. */
    private static void brace(AvatarRenderState state) {
        if (state.mainArm == HumanoidArm.RIGHT) state.rightArmPose = ArmPose.BOW_AND_ARROW;
        else state.leftArmPose = ArmPose.BOW_AND_ARROW;
    }

    private static void swing(AvatarRenderState state, SwingAnimation animation, float progress) {
        state.currentSwing = new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, animation, animation.duration());
        state.swingAnimation = progress;
    }

    // ---- where the hand is ----

    static void layers(EntityRenderersEvent.AddLayers event) {
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<?> renderer = event.getPlayerRenderer(type);
            if (renderer != null) renderer.addLayer(new HandFinder(renderer));
        }
    }

    /** Draws nothing. */
    private static final class HandFinder extends RenderLayer<AvatarRenderState, PlayerModel> {
        HandFinder(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
            if (!AbilityEffects.ACTING.containsKey(state.id)) return;
            boolean twin = Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(state.id) instanceof Player player && Sculk.worn(player);
            find(poseStack, state, twin || state.mainArm == HumanoidArm.RIGHT, false);
            if (twin) find(poseStack, state, false, true);
        }

        private void find(PoseStack poseStack, AvatarRenderState state, boolean right, boolean sculk) {
            ModelPart arm = right ? getParentModel().rightArm : getParentModel().leftArm;
            Vector3f hand = new Matrix4f(poseStack.last().pose()).translate(arm.x / 16F, arm.y / 16F, arm.z / 16F).rotateZYX(arm.zRot, arm.yRot, arm.xRot)
                    .transformPosition(new Vector3f(right ? -1F / 16F : 1F / 16F, 11F / 16F, 0F));
            AbilityDrawing.handAt(AbilityDrawing.key(state.id, sculk), new Vec3(hand));
        }
    }

    // ---- first person ----

    private static PoseStack.Pose untouched;

    /** Recoil, trembling and the swing of the whip arm. The game does not reset the pose between the hands, so that is done here. */
    @SubscribeEvent
    static void hand(RenderHandEvent event) {
        PoseStack pose = event.getPoseStack();
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (untouched != null) pose.last().set(untouched);
            untouched = null;
            otherArm(event);
            return;
        }
        untouched = null;
        Minecraft minecraft = Minecraft.getInstance();
        Acting acting = minecraft.player == null ? null : AbilityEffects.ACTING.get(minecraft.player.getId());
        float shield = minecraft.player == null ? 0F : SiltMotion.shield(minecraft.player, event.getPartialTick());
        if (acting == null && shield <= 0F || event.isCanceled()) return;
        untouched = pose.last().copy();
        float side = minecraft.player.getMainArm() == HumanoidArm.RIGHT ? 1F : -1F;
        boolean twin = Sculk.worn(minecraft.player);
        if (acting != null) move(pose, acting, AbilityEffects.time + event.getPartialTick(), side, !twin || side > 0F, !twin || side < 0F);
        pose.translate(-side * 0.16F * shield, 0.1F * shield, -0.12F * shield); // behind the shield
    }

    /** The game shows one bare arm. Of a SculTech suit the other one comes up too, for as long as it does something. */
    private static void otherArm(RenderHandEvent event) {
        Player self = Minecraft.getInstance().player;
        Acting acting = self == null || !Sculk.worn(self) ? null : AbilityEffects.ACTING.get(self.getId());
        AvatarRenderState state = event.getPlayerState().avatarRenderState;
        FormVisual visual = state == null ? null : state.getRenderData(FormVisual.KEY);
        if (acting == null || visual == null || visual.worn() == null || visual.scene() != null || event.isCanceled() || !event.getItemStack().isEmpty() || state.isInvisible || event.getPlayerState().firstPersonHandsAndItems.isScoping) return;
        HumanoidArm side = self.getMainArm().getOpposite();
        boolean sculk = side == HumanoidArm.LEFT;
        float now = AbilityEffects.time + event.getPartialTick(), up = up(acting, now, sculk);
        if (up <= 0F) return;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        move(pose, acting, now, sculk ? -1F : 1F, !sculk, sculk);
        FirstPersonForms.placeEmptyHand(pose, side, 1F - up);
        FormRenderers.of(visual).submitArm(pose, event.getSubmitNodeCollector(), event.getPackedLight(), state, visual, side, state.skin.model() == PlayerModelType.SLIM);
        pose.popPose();
    }

    /** 0..1: how far it is in view. */
    private static float up(Acting acting, float now, boolean sculk) {
        float up = Math.max(Acting.charge(acting.fuse, now, 4F), Math.max(during(acting.crossed, acting.crossEnds, now), during(acting.confluence, acting.confluenceEnds, now)));
        if (!sculk) return Math.max(up, Acting.charge(acting.cut, now, 4F));
        if (acting.rope != null) up = Math.max(up, Math.min(Acting.charge(acting.rope.start, now, 2F), 1F - Acting.charge(acting.rope.end, now, Acting.Rope.BACK)));
        return Math.max(Math.max(up, Acting.charge(acting.blast, now, 4F)), during(acting.blasted, acting.blasted + 8, now));
    }

    private static float during(int from, int until, float now) {
        return from < 0 ? 0F : Math.min(Acting.charge(from, now, 3F), 1F - Acting.charge(until, now, 5F));
    }

    /** Also asked where the hand is, so that beam, whip and cord stay in it. */
    static void move(PoseStack pose, Acting acting, float now, float side, boolean tech, boolean sculk) {
        float charge = Acting.charge(acting.lance, now, CHARGE_TICKS);
        if (charge > 0F) {
            float shake = 0.006F * charge * charge;
            pose.translate(-side * 0.06F * charge + Mth.sin(now * 2.9F) * shake, 0.05F * charge + Mth.cos(now * 3.7F) * shake, 0.05F * charge);
        }
        float fired = Acting.progress(acting.fired, now, acting.firedCharged ? 12F : 7F);
        if (fired >= 0) {
            // Back at once, forward slowly.
            float kick = (fired < 0.12F ? fired / 0.12F : 1F - Mth.smoothstep((fired - 0.12F) / 0.88F)) * (acting.firedCharged ? 1F : 0.45F);
            pose.translate(0F, 0.05F * kick, 0.38F * kick);
            pose.rotateDegrees(Axis.XP, 16F * kick);
        }
        if (tech && (acting.cut >= 0 || now < acting.crossEnds)) {
            // Held out while the laser is on, with the trembling of a machine under load.
            float out = Acting.charge(acting.cut >= 0 ? acting.cut : acting.crossed, now, 4F), shake = 0.003F + 0.004F * CutterBeam.warm(acting, now);
            pose.translate(-side * 0.08F * out + Mth.sin(now * 3.1F) * shake, 0.06F * out + Mth.cos(now * 4.3F) * shake, -0.1F * out);
        }
        float lashed = Acting.progress(acting.lashed, now, AbilityDrawing.WHIP_LIFE);
        if (lashed >= 0) {
            // From far right to the left with the whip, then back to rest.
            float t = lashed * AbilityDrawing.WHIP_LIFE, across = Mth.smoothstep(Math.clamp(t / 4F, 0F, 1F)) * (1F - Mth.smoothstep(Math.clamp((t - 5F) / 4F, 0F, 1F)));
            float back = Math.max(0F, 1F - t / 1.5F);
            pose.translate(side * (0.12F * back - 0.55F * across), 0.1F * across, -0.1F * across);
            pose.rotateDegrees(Axis.ZP, side * 14F * across);
        }
        if (sculk && acting.rope != null) {
            float pull = Math.min(1F, (now - acting.rope.start) / 3F) * (acting.rope.end >= 0 ? 1F - Acting.charge(acting.rope.end, now, Acting.Rope.BACK) : 1F);
            pose.translate(-side * 0.1F * pull, 0.08F * pull + Mth.sin(now * 1.3F) * 0.006F * pull, -0.12F * pull);
        }
        float pounced = Acting.progress(acting.pounced, now, 8F);
        if (pounced >= 0) {
            float reach = Mth.sin(pounced * Mth.PI);
            pose.translate(-side * 0.2F * reach, 0.12F * reach, -0.25F * reach);
        }
    }

    private AbilityPoses() {}
}
