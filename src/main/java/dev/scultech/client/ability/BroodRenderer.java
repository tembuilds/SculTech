package dev.scultech.client.ability;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.SculTech;
import dev.scultech.ability.Brood;
import dev.scultech.ability.Broodling;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.UndeadRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** The creatures of a Brood. What glows on them has the colour of their owner. The textures come from tools/BroodArt.java, which knows the same boxes. */
public final class BroodRenderer extends HumanoidMobRenderer<Broodling, BroodRenderer.State, BroodRenderer.Model> {
    private static final float BIG = 1.45F;

    /** What they look like. */
    private enum Look {
        ZOMBIE("infested_zombie"), SKELETON("infested_skeleton"), BEHEMOTH("behemoth");

        final ModelLayerLocation layer;
        final Identifier texture, glow;

        Look(String name) {
            layer = new ModelLayerLocation(SculTech.id(name), "main");
            texture = SculTech.id("textures/entity/brood/" + name + ".png");
            glow = SculTech.id("textures/entity/brood/" + name + "_glow.png");
        }
    }

    static final class State extends UndeadRenderState {
        float risen = 1F;
        int colour;
        boolean angry, bow;
    }

    private final Look look;

    private BroodRenderer(EntityRendererProvider.Context context, Look look) {
        super(context, new Model(context.bakeLayer(look.layer), look), look == Look.BEHEMOTH ? 0.9F : 0.5F);
        this.look = look;
        addLayer(new RenderLayer<>(this) {
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, State state, float yRot, float xRot) {
                if (state.isInvisible) return;
                float beat = 0.72F + 0.28F * Mth.sin(state.ageInTicks * 0.13F);
                collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.eyes(look.glow), light, OverlayTexture.NO_OVERLAY,
                        ARGB.opaque(ARGB.scaleRGB(state.colour, beat)), null, 0);
            }
        });
    }

    public static void register(IEventBus modBus) {
        var renderers = DependentDeferredRegister.createEntityRenderers(SculTech.MODID);
        renderers.registerRenderer(Brood.WALKER, context -> new BroodRenderer(context, Look.ZOMBIE));
        renderers.registerRenderer(Brood.ARCHER, context -> new BroodRenderer(context, Look.SKELETON));
        renderers.registerRenderer(Brood.BEHEMOTH, context -> new BroodRenderer(context, Look.BEHEMOTH));
        renderers.register(modBus);
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(Look.ZOMBIE.layer, BroodRenderer::zombie);
            event.registerLayerDefinition(Look.SKELETON.layer, BroodRenderer::skeleton);
            event.registerLayerDefinition(Look.BEHEMOTH.layer, BroodRenderer::behemoth);
        });
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return look.texture;
    }

    @Override
    public void extractRenderState(Broodling creature, State state, float partial) {
        super.extractRenderState(creature, state, partial);
        state.risen = creature.risen(partial);
        state.colour = AbilityEffects.colour(creature.getOwner());
        state.angry = creature.isAggressive();
        state.bow = creature.getMainHandItem().is(Items.BOW);
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(Broodling creature, HumanoidArm arm) {
        return creature.getMainArm() == arm && creature.isAggressive() && creature.getMainHandItem().is(Items.BOW) ? HumanoidModel.ArmPose.BOW_AND_ARROW : super.getArmPose(creature, arm);
    }

    @Override
    protected void setupRotations(State state, PoseStack pose, float bodyRot, float scale) {
        // Still partly in the ground, and working its way out of it.
        if (state.risen < 1F) pose.translate(0.03F * Mth.sin(state.ageInTicks * 2.7F), (state.risen - 1F) * state.boundingBoxHeight, 0F);
        super.setupRotations(state, pose, bodyRot, scale);
    }

    @Override
    protected void scale(State state, PoseStack pose) {
        if (look == Look.BEHEMOTH) pose.scale(BIG, BIG, BIG);
    }

    // ---- shapes ----

    static final class Model extends HumanoidModel<State> {
        private final Look look;

        Model(ModelPart root, Look look) {
            super(root);
            this.look = look;
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            float age = state.ageInTicks, sway = Mth.sin(age * 0.07F);
            if (look == Look.BEHEMOTH) {
                // The shoulders are wider than the model expects.
                float hit = Mth.sin(state.swingAnimation * Mth.PI);
                rightArm.x -= 3F;
                leftArm.x += 3F;
                body.xRot += 0.16F;
                head.z -= 3F;
                head.y += 2F;
                rightArm.xRot = rightArm.xRot * 0.7F - 0.15F - 2.1F * hit;
                leftArm.xRot = leftArm.xRot * 0.7F - 0.15F - 2.1F * hit;
                rightArm.zRot += 0.1F + 0.03F * sway;
                leftArm.zRot -= 0.1F + 0.03F * sway;
            } else if (!state.bow) {
                AnimationUtils.animateZombieArms(leftArm, rightArm, state.angry, state);
                if (!state.angry) {
                    // Hanging, not reaching.
                    rightArm.xRot = rightArm.xRot * 0.35F + 0.1F * sway;
                    leftArm.xRot = leftArm.xRot * 0.35F - 0.1F * sway;
                }
                head.zRot += 0.09F * Mth.sin(age * 0.05F);
            }
            if (state.risen < 1F) {
                // Both hands up, pulling.
                float up = 1F - state.risen;
                rightArm.xRot = Mth.lerp(up, rightArm.xRot, -2.7F + 0.5F * Mth.sin(age * 0.9F));
                leftArm.xRot = Mth.lerp(up, leftArm.xRot, -2.7F - 0.5F * Mth.sin(age * 0.9F));
                head.xRot -= 0.5F * up;
            }
        }
    }

    private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d) {
        return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
    }

    /** What has grown on both small ones: a sac on the back, a plate on one shoulder, and spikes of bone. */
    private static void growths(PartDefinition root, float shoulder) {
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("sac", box(0, 32, -3F, -2.5F, 0F, 6, 5, 3), PartPose.offsetAndRotation(1F, 3.5F, 1.6F, 0F, 0F, 0.2F));
        body.addOrReplaceChild("bud", box(18, 32, -1.5F, -1.5F, 0F, 3, 3, 2), PartPose.offsetAndRotation(-2F, 8F, 1.8F, 0F, 0F, -0.2F));
        root.getChild("left_arm").addOrReplaceChild("plate", box(28, 32, -2F, -1F, -2.5F, 4, 2, 5), PartPose.offsetAndRotation(shoulder, -2.4F, 0F, 0F, 0F, 0.3F));
        for (int i = 0; i < 3; i++) {
            root.getChild("head").addOrReplaceChild("spike_" + i, box(46 + i * 4, 32, -0.5F, -5F + i, -0.5F, 1, 5 - i, 1), PartPose.offsetAndRotation(2.5F - i * 2.2F, -7.4F, 0.5F + i * 1.2F, -0.4F, 0F, 0.45F - i * 0.4F));
        }
        body.addOrReplaceChild("rib_left", box(0, 40, 0F, -0.5F, -0.5F, 1, 1, 3), PartPose.offsetAndRotation(3.8F, 6F, -2F, 0F, 0.5F, 0F));
        body.addOrReplaceChild("rib_right", box(0, 40, -1F, -0.5F, -0.5F, 1, 1, 3), PartPose.offsetAndRotation(-3.8F, 4F, -2F, 0F, -0.5F, 0F));
    }

    private static LayerDefinition zombie() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0F);
        growths(mesh.getRoot(), 1.4F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static LayerDefinition skeleton() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0F);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("right_arm", box(40, 16, -1F, -2F, -1F, 2, 12, 2), PartPose.offset(-5F, 2F, 0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1F, -2F, -1F, 2F, 12F, 2F), PartPose.offset(5F, 2F, 0F));
        root.addOrReplaceChild("right_leg", box(0, 16, -1F, 0F, -1F, 2, 12, 2), PartPose.offset(-2F, 12F, 0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-1F, 0F, -1F, 2F, 12F, 2F), PartPose.offset(2F, 12F, 0F));
        growths(root, 0.4F);
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static LayerDefinition behemoth() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -3.5F, -6F, -5F, 7, 7, 7), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        head.addOrReplaceChild("jaw", box(0, 14, -3F, 0F, -5F, 6, 2, 5), PartPose.offsetAndRotation(0F, 0.6F, -0.6F, 0.25F, 0F, 0F));
        PartDefinition body = root.addOrReplaceChild("body", box(28, 0, -7F, -1F, -4F, 14, 13, 8), PartPose.ZERO);
        body.addOrReplaceChild("hump", box(0, 24, -5F, -4.5F, 0F, 10, 9, 5), PartPose.offsetAndRotation(0F, 3F, 3F, -0.15F, 0F, 0F));
        body.addOrReplaceChild("sac_left", box(0, 40, -2.5F, -2.5F, 0F, 5, 5, 3), PartPose.offsetAndRotation(3.4F, 1.4F, 7F, 0F, 0F, 0.2F));
        body.addOrReplaceChild("sac_right", box(0, 40, -2.5F, -2.5F, 0F, 5, 5, 3), PartPose.offsetAndRotation(-2.8F, 4F, 7F, 0F, 0F, -0.25F));
        for (int side = -1; side <= 1; side += 2) {
            String name = side > 0 ? "left_" : "right_";
            CubeListBuilder arm = CubeListBuilder.create().texOffs(72, 0).mirror(side > 0).addBox(side > 0 ? -1F : -5F, -2F, -3F, 6F, 15F, 6F);
            PartDefinition limb = root.addOrReplaceChild(name + "arm", arm, PartPose.offset(side * 5F, 2F, 0F));
            limb.addOrReplaceChild("plate", box(30, 24, -4F, -2F, -4F, 8, 4, 8), PartPose.offsetAndRotation(side * 2.4F, -2F, 0F, 0F, 0F, side * 0.25F));
            for (int i = 0; i < 2; i++) {
                limb.addOrReplaceChild("spike_" + i, box(62 + i * 4, 24, -0.5F, -5F, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(side * (2F + i * 2.4F), -3.4F + i, -1.5F + i * 3F, -0.2F, 0F, side * (0.3F + i * 0.4F)));
            }
            root.addOrReplaceChild(name + "leg", CubeListBuilder.create().texOffs(96, 0).mirror(side > 0).addBox(-2.5F, 0F, -2.5F, 5F, 12F, 5F), PartPose.offset(side * 3.4F, 12F, 0F));
        }
        return LayerDefinition.create(mesh, 128, 64);
    }
}
