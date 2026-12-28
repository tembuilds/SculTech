package dev.scultech.client.silt;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.ModConfig;
import dev.scultech.client.ability.CutterDrawing;
import dev.scultech.client.render.rivet.Ease;
import dev.scultech.client.render.silt.Grains;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.silt.Silt;
import java.util.List;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Drones, canisters, bands of light and the swarm. In pixels of the table's model, its head to the north, see {@link Swarm}. */
final class FabricatorRenderer implements BlockEntityRenderer<FabricatorBlockEntity, FabricatorRenderer.State> {
    private static final int[] NO_TINT = {};
    /** Ticks that a module takes to go in. */
    static final int FITTING = 56;
    /** Middles of the canisters. */
    private static final float[][] CANISTERS = {{2.2F, 12.1F}, {13.8F, 12.1F}, {2.2F, 7.7F}, {13.8F, 7.7F}};
    /** Where things wait that lie in the table while nobody does. */
    private static final Vector3f WAITS = new Vector3f(8F, 16F, -1.6F), MODULE = new Vector3f(8F, 28F, 3F);

    static final class State extends BlockEntityRenderState {
        float turn, frame, age, fitting;
        @Nullable SceneType scene;
        int canisters, glow;
        boolean again, power;
        final ItemStackRenderState item = new ItemStackRenderState(), module = new ItemStackRenderState();
        /** Of the implant that takes the module in. */
        final Vector3f home = new Vector3f();
    }

    private final ItemModelResolver items;

    FabricatorRenderer(BlockEntityRendererProvider.Context context) {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FabricatorBlockEntity table, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTicks, camera, breaking);
        state.scene = null;
        state.item.clear();
        state.module.clear();
        if (table.getLevel() == null) return;
        state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(table.getLevel(), table.getBlockPos().above()));
        state.turn = 180 - table.facing().toYRot();
        long now = table.getLevel().getGameTime();
        state.age = (float) (now % 100_000) + partialTicks;
        FabricatorBlockEntity.View view = table.view();
        state.canisters = view.canisters();
        state.again = view.implant();
        state.power = view.charge() > 0;
        state.glow = view.colours().glow() == 0 ? Grains.LIME : view.colours().glow() & 0xFFFFFF;
        Player occupant = table.occupant();
        if (occupant != null) {
            Scene scene = ModAttachments.form(occupant).scene().orElseThrow();
            state.scene = scene.type();
            state.frame = scene.frame(now, partialTicks);
        }
        ItemStack inside = view.implant() || state.scene == SceneType.EXTRACT ? painted(view.paint()) : view.core() ? new ItemStack(Silt.CORE.get()) : ItemStack.EMPTY;
        items.updateForTopItem(state.item, inside, ItemDisplayContext.FIXED, table.getLevel(), null, 0);

        state.fitting = table.fitted == null ? FITTING : now - table.fittedAt + partialTicks;
        if (state.fitting >= FITTING || table.fitted == null) return;
        items.updateForTopItem(state.module, new ItemStack(Gantry.MODULES.get(table.fitted).get()), ItemDisplayContext.FIXED, table.getLevel(), null, 0);
        Entity host = view.host() < 0 ? null : table.getLevel().getEntity(view.host());
        if (host == null) {
            state.home.set(WAITS);
        } else { // into the space of the model
            Vec3 chest = host.getPosition(partialTicks).add(0, 1.25, 0).subtract(Vec3.atLowerCornerOf(table.getBlockPos())).subtract(0.5, 0, 0.5);
            float back = -state.turn * Mth.DEG_TO_RAD, x = (float) chest.x, z = (float) chest.z;
            state.home.set((x * Mth.cos(back) + z * Mth.sin(back) + 0.5F) * 16F, (float) chest.y * 16F, (-x * Mth.sin(back) + z * Mth.cos(back) + 0.5F) * 16F);
        }
    }

    private static ItemStack painted(SuitPaint paint) {
        ItemStack implant = new ItemStack(Silt.IMPLANT.get());
        for (SuitPaint.Channel channel : SuitPaint.Channel.values()) Gantry.paint(implant, channel, paint.get(channel) & 0xFFFFFF);
        return implant;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.rotateDegrees(Axis.YP, state.turn);
        pose.translate(-0.5F, 0, -0.5F);
        boolean in = state.scene == SceneType.IMPLANT, fresh = in && !state.again;
        for (int i = 0; i < state.canisters; i++) part(SiltClient.CANISTER, state, pose, collector, CANISTERS[i][0], 9.5F + 8F, CANISTERS[i][1], 0F, 0F, 0F);
        for (int i = 0; i < 4; i++) drone(state, pose, collector, i);
        items(state, pose, collector);
        collector.submitCustomGeometry(pose, Grains.TYPE, (last, buffer) -> {
            Grains.Pen pen = new Grains.Pen(last, buffer, state.lightCoords, false);
            float full = fresh ? 1F - Ease.between(state.frame, SceneType.SHUT - 14, SceneType.SHELL - 16) : 1F;
            for (int i = 0; i < state.canisters; i++) { // they are never quite still in there
                for (int layer = 0; layer < 4; layer++) {
                    float top = Math.min(1F, full * 4F - layer);
                    if (top <= 0F) break;
                    float stir = 0.08F * Mth.sin(state.age * 0.2F + i * 2 + layer * 1.7F), y = 10.3F + layer * 0.7F;
                    pen.box(CANISTERS[i][0] - 0.8F + stir, y, CANISTERS[i][1] - 0.8F - stir, CANISTERS[i][0] + 0.8F + stir, y + 0.7F * top, CANISTERS[i][1] + 0.8F - stir,
                            layer == ((int) (state.age / 9) + i) % 7 ? Grains.LIME : Grains.SLATE, layer == ((int) (state.age / 9) + i) % 7, i * 4 + layer);
                }
            }
            if (state.fitting < FITTING) Swarm.devour(pen, state.fitting, state.home, MODULE, state.glow, ModConfig.CLIENT.lessFlashing.get());
            if (state.scene == null) return;
            Swarm.bands(pen, in ? Ease.between(state.frame, 10, SceneType.SHUT - 8) * (1F - Ease.between(state.frame, SceneType.SUNK, SceneType.SUNK + 16))
                    : Ease.between(state.frame, 4, SceneType.OPENS - 4) * (1F - Ease.between(state.frame, SceneType.PACKED, SceneType.PACKED + 16)));
            Swarm.shell(pen, state.scene, state.frame, state.glow);
            if (in) Swarm.stream(pen, state.frame, fresh ? sources() : new Vector3f[] {Swarm.ABOVE}, state.glow);
            float seam = in ? Math.max(Ease.between(state.frame, SceneType.SHELL + 4, SceneType.SHELL + 20) * (1F - Ease.between(state.frame, SceneType.SUNK - 6, SceneType.SUNK + 2)), Swarm.beat(state.frame))
                    : Ease.between(state.frame, SceneType.OPENS - 14, SceneType.OPENS) * (1F - Ease.between(state.frame, SceneType.OUT - 24, SceneType.OUT));
            Swarm.seam(pen, seam, state.glow);
        });
        if (state.scene != null) beams(state, pose, collector);
        pose.popPose();
    }

    private static Vector3f[] sources() {
        Vector3f[] out = new Vector3f[CANISTERS.length];
        for (int i = 0; i < out.length; i++) out[i] = new Vector3f(CANISTERS[i][0], 13.6F, CANISTERS[i][1]);
        return out;
    }

    // ---- drones

    private static Vector3f place(int i) {
        return new Vector3f(2.3F + i * 3.8F, 20.7F, -14.9F);
    }

    /** 0 at home, 1 on its way round the table. */
    private static float out(State state, int i) {
        if (state.scene == null) return 0F;
        boolean in = state.scene == SceneType.IMPLANT;
        float leaves = in ? 6 + i * 7 : i * 3, lands = in ? SceneType.SUNK + 6 + i * 3 : SceneType.PACKED + i * 2;
        return Ease.smooth(Ease.between(state.frame, leaves, leaves + 26)) * (1F - Ease.smooth(Ease.between(state.frame, lands, lands + 24)));
    }

    private static Vector3f position(State state, int i) {
        Vector3f home = place(i);
        if (i == 1 && state.fitting < FITTING) { // it holds the module up
            float up = Ease.smooth(Ease.between(state.fitting, 0, 9)) * (1F - Ease.smooth(Ease.between(state.fitting, 32, 52)));
            return home.lerp(new Vector3f(MODULE).add(0, 5.5F, 0), up);
        }
        float out = out(state, i);
        if (out <= 0F) return home;
        boolean sinks = state.scene == SceneType.IMPLANT && state.frame > SceneType.SHELL;
        float angle = i * Mth.HALF_PI + 0.6F + state.frame * 0.042F, near = sinks ? 1F - 0.3F * Ease.smooth(Ease.between(state.frame, SceneType.SHELL, SceneType.SHELL + 30)) : 1F;
        float z = state.scene == SceneType.IMPLANT ? Mth.lerp(Ease.between(state.frame, SceneType.SHUT, SceneType.SHELL), 7F, -4F) : 0F;
        Vector3f round = new Vector3f(8F + Mth.cos(angle) * 17F * near, 25F + 2.5F * Mth.sin(state.frame * 0.09F + i * 1.9F) + (i % 2) * 2.5F, z + Mth.sin(angle) * 19F * near);
        // Straight up first, and from above again at the end.
        return new Vector3f(Mth.lerp(out, home.x, round.x), Mth.lerp(out, home.y, round.y) + Mth.sin(out * Mth.PI) * 5F, Mth.lerp(out, home.z, round.z));
    }

    /** What it looks at. */
    private static Vector3f aim(State state, int i) {
        if (i == 1 && state.fitting < FITTING) return MODULE;
        if (state.scene == SceneType.IMPLANT && state.frame < SceneType.SHELL) return Swarm.work(i, state.frame);
        return Swarm.BREAST;
    }

    private static void drone(State state, PoseStack pose, SubmitNodeCollector collector, int i) {
        Vector3f at = position(state, i);
        float away = i == 1 && state.fitting < FITTING ? 0F : out(state, i);
        Vector3f to = aim(state, i).sub(at, new Vector3f());
        float yaw = 180F, pitch = 0F; // at home it looks at the table
        if (away > 0F) {
            float wanted = (float) Math.toDegrees(Mth.atan2(-to.x, -to.z)), down = (float) Math.toDegrees(Mth.atan2(to.y, Mth.sqrt(to.x * to.x + to.z * to.z)));
            float share = Math.min(1F, away * 1.6F);
            yaw = Mth.rotLerp(share, 180F, wanted);
            pitch = down * share * 0.7F;
        }
        // It leans into its flight.
        float lean = away > 0F && away < 1F ? 0F : away * 9F;
        part(SiltClient.DRONE, state, pose, collector, at.x, at.y, at.z, yaw, pitch, lean);
    }

    /** From every drone to the edge of the shell, thin and in pixels. */
    private static void beams(State state, PoseStack pose, SubmitNodeCollector collector) {
        boolean in = state.scene == SceneType.IMPLANT, calm = ModConfig.CLIENT.lessFlashing.get();
        float from = in ? SceneType.SHUT - 4 : SceneType.OPENS, to = in ? SceneType.SHELL - 12 : SceneType.PACKED - 14;
        if (state.frame < from || state.frame > to) return;
        collector.submitCustomGeometry(pose, CutterDrawing.TYPE, (last, buffer) -> {
            CutterDrawing.Pen pen = new CutterDrawing.Pen(last, buffer, state.glow);
            for (int i = 0; i < 4; i++) {
                if (!calm && CutterDrawing.hash((int) (state.frame / 5) * 7 + i, 3) < 0.22F) continue; // it lifts the pen now and then
                Vector3f start = position(state, i), end = in ? Swarm.work(i, state.frame) : new Vector3f(Swarm.ABOVE);
                Vector3f way = new Vector3f(end).sub(start);
                float length = way.length();
                if (length < 3F) continue;
                pen.at(start.x / 16F, start.y / 16F, start.z / 16F, way.x, way.y, way.z);
                for (float at = 2F; at < length; at += 12F) pen.beam(at, Math.min(length, at + 12F), 0.3F, CutterDrawing.HOT, i, false, false);
                float run = state.frame * 1.7F % 9F;
                for (float at = 2F + run; at + 1.5F < length; at += 9F) pen.beam(at, at + 1.5F, 0.7F, CutterDrawing.LIGHT, i, true, true);
                pen.box(-0.7F, -0.7F, length - 0.8F, 0.7F, 0.7F, length + 0.4F, CutterDrawing.LIGHT, i);
            }
        });
    }

    // ---- items

    private static void items(State state, PoseStack pose, SubmitNodeCollector collector) {
        float bob = 0.5F * Mth.sin(state.age * 0.07F), spin = state.age * 1.3F;
        if (!state.item.isEmpty()) {
            Vector3f at = new Vector3f(WAITS);
            float size = 0.38F;
            if (state.scene == SceneType.IMPLANT) {
                float up = Ease.smooth(Ease.between(state.frame, 0, 34)), down = Ease.smooth(Ease.between(state.frame, SceneType.SHELL + 8, SceneType.SUNK - 6));
                at.lerp(Swarm.ABOVE, up).lerp(Swarm.BREAST, down);
                size *= 1F - down;
                spin += state.frame * 2F;
            } else if (state.scene == SceneType.EXTRACT) {
                at.set(Swarm.ABOVE);
                size *= Ease.smooth(Ease.between(state.frame, SceneType.OUT + 10, SceneType.PACKED));
                spin += (200 - state.frame) * 2F;
            }
            if (size > 0.02F) item(state.item, state, pose, collector, at.x, at.y + bob, at.z, spin, size);
        }
        if (!state.module.isEmpty()) {
            Vector3f up = position(state, 1);
            float left = 1F - Ease.smooth(Ease.between(state.fitting, 22, 32));
            if (left > 0.02F) item(state.module, state, pose, collector, up.x, up.y - 5.5F, up.z, 180F, 0.45F * left);
        }
    }

    private static void item(ItemStackRenderState item, State state, PoseStack pose, SubmitNodeCollector collector, float x, float y, float z, float spin, float size) {
        pose.pushPose();
        pose.translate(x / 16F, y / 16F, z / 16F);
        pose.rotateDegrees(Axis.YP, spin % 360F);
        pose.scale(size, size, size);
        item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** A block model around its middle at 8 8 8. It looks north; yaw turns it to the left. */
    private static void part(StandaloneModelKey<BlockStateModelPart> key, State state, PoseStack pose, SubmitNodeCollector collector, float x, float y, float z, float yaw, float pitch, float roll) {
        pose.pushPose();
        pose.translate(x / 16F, y / 16F, z / 16F);
        pose.rotateDegrees(Axis.YP, yaw);
        pose.rotateDegrees(Axis.XP, pitch);
        pose.rotateDegrees(Axis.ZP, roll);
        pose.translate(-0.5F, -0.5F, -0.5F);
        collector.submitBlockModel(pose, Sheets.cutoutBlockItemSheet(), List.of(SiltClient.model(key)), NO_TINT, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(FabricatorBlockEntity table) {
        return new AABB(table.getBlockPos()).inflate(2.5, 0, 2.5).expandTowards(0, 2.5, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
