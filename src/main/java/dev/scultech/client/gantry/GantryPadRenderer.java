package dev.scultech.client.gantry;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.gantry.GantryArmRenderer.Placed;
import dev.scultech.client.render.rivet.ArmParts;
import dev.scultech.client.render.rivet.ArmShape.Part;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.rivet.GantrySpace;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.rivet.RivetMotion.Placement;
import dev.scultech.client.render.rivet.RivetPose;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.rivet.RivetShape.Piece;
import dev.scultech.client.render.rivet.WeldMotion;
import dev.scultech.client.render.starling.StarlingShape;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.form.FormType;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.gantry.SuitSection;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Foot clamps, the ring that lifts the belt, the docked suit, plates that nobody else draws, and marks where arms are missing. */
final class GantryPadRenderer implements BlockEntityRenderer<GantryPadBlockEntity, GantryPadRenderer.State> {
    record Plate(SuitPiece piece, Placement at, SuitPaint paint) {}

    static final class State extends BlockEntityRenderState {
        float yaw;
        SuitLook look = SuitLook.RIVET;
        final List<Plate> plates = new ArrayList<>();
        final List<Placed> parts = new ArrayList<>();
        final List<Placed> marks = new ArrayList<>();
        /** Over the monitor, while there is power. */
        Hologram.@Nullable Look hologram;
        float turn;
        /** The bare core of a Starling, drawn as its item, and where. */
        final ItemStackRenderState core = new ItemStackRenderState();
        @Nullable Matrix4f coreAt;
    }

    private final ItemModelResolver items;
    private @Nullable ItemStack starlingCore; // not at once: the components of items are only known in a world

    GantryPadRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(GantryPadBlockEntity pad, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(pad, state, partialTicks, cameraPosition, breakProgress);
        state.plates.clear();
        state.parts.clear();
        state.marks.clear();
        state.coreAt = null;
        if (pad.getLevel() == null) return;
        state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(pad.getLevel(), pad.getBlockPos().above()));
        state.yaw = pad.yaw();
        double now = pad.getLevel().getGameTime() + (double) partialTicks;
        GantryStage stage = GantryStage.of(pad, partialTicks);
        GantryPadBlockEntity.View view = pad.view();
        state.look = stage.look();
        suit(state, view, stage, now, pad.fitted == null || fitted(pad, now) <= 0F ? List.of() : Hologram.pieces(state.look, pad.fitted), fitted(pad, now));
        moving(state, stage);
        boolean lit = stage.scene() == null && pad.getLevel().getEntitiesOfClass(Player.class, new AABB(pad.getBlockPos())).isEmpty() && pad.getBlockState().getValue(GantryPadBlock.LIGHT) > 0 && cameraPosition.distanceToSqr(Vec3.atCenterOf(pad.getBlockPos())) < 24 * 24;
        state.turn = Hologram.turn();
        state.hologram = !lit ? null : new Hologram.Look(state.look, view.suit() ? view.sections() : 0, view.weldFrame(pad.getLevel().getGameTime(), partialTicks) / SuitSection.ticks(view.kind()),
                view.colours(), view.modules(), pad.fitted, fitted(pad, now));
        if (state.coreAt != null) {
            if (starlingCore == null) starlingCore = new ItemStack(Gantry.STARLING_SUIT.get());
            items.updateForTopItem(state.core, starlingCore, ItemDisplayContext.FIXED, pad.getLevel(), null, 0);
        }
        marks(state, pad, view, now);
    }

    /** 1 .. 0 after a module was put in. */
    private static float fitted(GantryPadBlockEntity pad, double now) {
        return pad.fitted == null ? 0F : Hologram.flash((long) ((now - pad.fittedAt) * 50));
    }

    private static void suit(State state, GantryPadBlockEntity.View view, GantryStage stage, double now, List<SuitPiece> struck, float strike) {
        SceneType scene = stage.scene();
        if (scene != null && scene.suit() == FormType.RIVET && stage.seenFromInside()) {
            Player player = stage.player();
            // The bare main hand is drawn in first person, with its plates.
            Limb hand = scene != SceneType.RIVET_DRESS || !player.getMainHandItem().isEmpty() || player.isInvisible() ? null : player.getMainArm() == HumanoidArm.RIGHT ? Limb.RIGHT_ARM : Limb.LEFT_ARM;
            for (Piece piece : Piece.ALL) {
                if (piece.limb == hand && stage.frame() >= RivetMotion.pick(piece)) continue;
                Placement at = RivetMotion.during(scene, stage.frame(), piece, RivetPose::limb, false);
                if (at != null && !at.locked()) state.plates.add(new Plate(piece, at, ModAttachments.form(stage.player()).colours()));
            }
        }
        if (!view.suit()) return;
        float charge = view.charge() / 16F * (0.75F + 0.12F * (float) Math.sin(now * 0.05));
        for (SuitPiece piece : state.look.pieces) {
            Placement at = scene == SceneType.REFUSE_SUIT ? refused(piece, stage.frame())
                    : piece.section() <= view.sections() ? RivetMotion.docked(piece)
                    : piece.section() == stage.section() ? WeldMotion.plate(state.look, stage.section(), stage.weldFrame(), piece) : null;
            if (at == null) continue;
            if (struck.contains(piece)) at = new Placement(at.matrix(), at.locked(), strike, at.power());
            state.plates.add(new Plate(piece, charge > 0F ? new Placement(at.matrix(), at.locked(), at.flash(), charge) : at, view.colours()));
        }
        boolean starling = view.kind() == FormType.STARLING;
        if (view.sections() < (starling ? StarlingShape.Piece.CHEST : Piece.CHEST).section()) { // the bare core waits where the chest will hang
            Matrix4f core = new Matrix4f().translation(23F / 16F, (view.leftArm() ? 1.5F : 14F) / 16F, -2F / 16F).rotateY((float) (now * 0.02 % (Math.PI * 2)));
            if (!view.leftArm()) core.setTranslation(0F, (14F + (float) Math.sin(now * 0.08)) / 16F, 0F);
            boolean closing = stage.section() == StarlingShape.Piece.CHEST.section() && stage.weldFrame() > 0.76F * SuitSection.ticks(view.kind()); // the chest is on its way to this hook
            if (starling) state.coreAt = closing ? null : core;
            else state.parts.add(new Placed(Part.CORE, core, 0.75F + 0.25F * (float) Math.sin(now * 0.12)));
        }
    }

    /** Refused by a symbiote: it takes the left boot and slaps it back. A Starling has no boots, so its whole left leg goes the same way. */
    private static Placement refused(SuitPiece piece, float frame) {
        if (piece instanceof Piece plate) return RivetMotion.during(SceneType.REFUSE_SUIT, frame, plate, RivetPose::limb, false);
        Placement home = RivetMotion.docked(piece);
        if (piece != StarlingShape.Piece.LEFT_LEG) return home;
        Matrix4f moved = RivetMotion.during(SceneType.REFUSE_SUIT, frame, Piece.BOOT_LEFT, RivetPose::limb, false).matrix();
        return new Placement(new Matrix4f(moved).mul(RivetMotion.docked(Piece.BOOT_LEFT).matrix().invert(new Matrix4f())).mul(home.matrix()), false, 0F, 0F);
    }

    /** Clamps and belt ring. y = 24 is the pad's surface. */
    private static void moving(State state, GantryStage stage) {
        SceneType scene = stage.scene();
        float frame = stage.frame(), shut = 0F, belt = 24F;
        if (scene == SceneType.RIVET_DRESS) {
            shut = Ease.in(Ease.between(frame, 3F, 9F)) * (1F - Ease.smooth(Ease.between(frame, 116F, 120F)));
            belt = beltHeight(scene, frame);
            if (frame > 48F) belt += (24F - belt) * Ease.smooth(Ease.between(frame, 48F, 56F));
        } else if (scene == SceneType.RIVET_UNDRESS) {
            shut = Ease.in(Ease.between(frame, 0F, 4F)) * (1F - Ease.smooth(Ease.between(frame, 55F, 60F)));
            belt = frame < 40F ? 24F + (beltHeight(scene, 0F) - 24F) * Ease.smooth(Ease.between(frame, 28F, 39F)) : beltHeight(scene, frame);
        } else if (stage.section() > 0) {
            for (SuitPiece piece : stage.look().carried(stage.section())) {
                Placement at = piece.inPad() ? WeldMotion.plate(stage.look(), stage.section(), stage.weldFrame(), piece) : null;
                if (at != null) belt = at.matrix().m31() + 13F;
            }
        }
        belt = Math.min(24F, belt);
        float up = Ease.smooth(shut * 1.6F), in = Ease.smooth(shut * 2.2F - 1.2F);
        for (int i = 0; i < 2; i++) {
            Matrix4f clamp = new Matrix4f().rotateY(i * (float) Math.PI).translate(0F, (24.2F + 2.8F * (1F - up)) / 16F, -1.6F * (1F - in) / 16F);
            if (shut > 0F) state.parts.add(new Placed(Part.CLAMP, clamp, 0F));
        }
        if (belt < 23.9F) {
            state.parts.add(new Placed(Part.LIFT, new Matrix4f().translation(0F, belt / 16F, 0F), 1F));
            for (int side = -1; side <= 1; side += 2) {
                state.parts.add(new Placed(Part.LIFT_ROD, new Matrix4f().translation(side * 6F / 16F, belt / 16F, 0F).scale(1F, (24.5F - belt) / 16F, 1F), 0F));
            }
        }
    }

    /** The ring sits just under the belt's lower edge. */
    private static float beltHeight(SceneType scene, float frame) {
        Placement belt = RivetMotion.during(scene, frame, Piece.BELT, RivetPose::limb, false);
        return belt == null ? 24F : belt.matrix().m31() + 13F;
    }

    private static void marks(State state, GantryPadBlockEntity pad, GantryPadBlockEntity.View view, double now) {
        Minecraft minecraft = Minecraft.getInstance();
        if (view.leftArm() && view.rightArm() || minecraft.player == null || minecraft.player.distanceToSqr(Vec3.atCenterOf(pad.getBlockPos())) > 100) return;
        for (boolean left : new boolean[] {true, false}) {
            if (left ? view.leftArm() : view.rightArm()) continue;
            BlockPos at = GantryPadBlock.armPos(pad.getBlockPos(), pad.getBlockState(), left).subtract(pad.getBlockPos());
            // A frame on the floor, and two that climb to the height of the column.
            for (int i = 0; i < 3; i++) {
                float t = i == 0 ? 0F : (float) ((now * 0.02 + i * 0.5) % 1);
                float strength = i == 0 ? 0.8F : 0.7F * (float) Math.sin(t * Math.PI);
                state.marks.add(new Placed(Part.MARK, new Matrix4f().translation(at.getX() + 0.5F, 0.1F + t * 2.9F, at.getZ() + 0.5F), strength));
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Placed mark : state.marks) {
            poseStack.pushPose();
            poseStack.mulPose(mark.matrix());
            ArmParts.glow(poseStack, collector, Part.MARK, mark.glow());
            poseStack.popPose();
        }
        poseStack.pushPose();
        poseStack.translate(0.5F, (float) GantryPadBlock.HEIGHT, 0.5F);
        poseStack.mulPose(GantrySpace.model(state.yaw));
        for (Placed part : state.parts) ArmParts.submit(poseStack, collector, part.part(), part.matrix(), state.lightCoords, part.glow());
        SuitPlates plates = state.look.plates();
        if (plates != null) {
            for (Plate plate : state.plates) plates.submit(poseStack, collector, plate.piece, plate.at, plate.paint, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        if (state.coreAt != null) {
            poseStack.pushPose();
            poseStack.mulPose(state.coreAt);
            poseStack.mulPose(new Matrix4f().rotateZ((float) Math.PI).scale(CORE)); // y points down in here
            state.core.submit(poseStack, collector, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        if (state.hologram != null) {
            poseStack.pushPose();
            poseStack.translate(0F, 1.501F - 0.82F, -0.42F);
            poseStack.mulPose(new Matrix4f().rotateY(state.turn).scale(SMALL).translate(0F, -Hologram.MIDDLE / 16F, 0F));
            Hologram.submit(poseStack, collector, state.hologram);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** The hologram over the monitor, against the real suit. */
    private static final float SMALL = 0.24F;
    /** The core of a Starling, against a block. */
    private static final float CORE = 0.5F;

    @Override
    public AABB getRenderBoundingBox(GantryPadBlockEntity pad) {
        return new AABB(pad.getBlockPos()).inflate(2.5, 0, 2.5).expandTowards(0, 3, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
