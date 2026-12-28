package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.scultech.client.render.symbiote.CultureModel;
import dev.scultech.form.Genome;
import dev.scultech.form.SymbioteData;
import dev.scultech.machine.SymbioteGeneratorBlockEntity;
import dev.scultech.registry.ModComponents;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The wheel, and who runs in it. */
final class SymbioteGeneratorRenderer extends MachineRenderer<SymbioteGeneratorBlockEntity, SymbioteGeneratorRenderer.State> {
    /** As in tools/SculkMachineArt: the axle, and the inside of the wheel at its lowest point. */
    private static final float AXLE = 8.75F / 16, FLOOR = 3.85F / 16, SIZE = 0.54F;

    static final class State extends MachineRenderer.State {
        float angle, age;
        /** 0 sits .. 1 runs. */
        float run;
        boolean inside;
        int colour;
    }

    SymbioteGeneratorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SymbioteGeneratorBlockEntity generator, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        super.extractRenderState(generator, state, partialTicks, camera, breaking);
        state.angle = generator.wheelAngle(partialTicks);
        state.run = Math.min(1, (generator.wheelAngle(1) - generator.wheelAngle(0)) / 4);
        state.age = generator.getLevel() == null ? 0 : generator.getLevel().getGameTime() % 24_000 + partialTicks;
        SymbioteData symbiote = generator.symbiote().get(ModComponents.SYMBIOTE);
        state.inside = !generator.symbiote().isEmpty();
        state.colour = symbiote == null ? Genome.DEFAULT_COLOUR : symbiote.genome().colour();
        if (generator.rate() > 0) state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.pack(10, 0));
    }

    @Override
    void submitParts(State state, PoseStack pose, SubmitNodeCollector collector) {
        pose.pushPose();
        pose.translate(0.5F, AXLE, 0);
        pose.rotateDegrees(Axis.ZP, state.angle);
        pose.translate(-0.5F, -AXLE, 0);
        part(MachinesClient.SYMBIOTE_WHEEL, state, pose, collector);
        pose.popPose();
        if (!state.inside) return;
        // It runs to the west, the floor goes east under it: always a little up the slope, with a hop for every rung.
        float hop = Mth.abs(Mth.sin(state.angle * Mth.DEG_TO_RAD * 6)) * state.run;
        pose.pushPose();
        pose.translate(0.5F, AXLE, 6.9F / 16);
        pose.rotateDegrees(Axis.ZP, -9 * state.run);
        pose.translate(0, FLOOR - AXLE + hop * 0.035F, 0);
        pose.scale(SIZE * (1 + 0.1F * state.run * (1 - hop)), SIZE * (0.92F + 0.12F * hop), SIZE);
        CultureModel.submit(pose, collector, LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.pack(state.run > 0 ? 15 : 8, 0)), state.colour, 1, state.age, Mth.lerp(state.run, 180, 152), 0, 0.3F, 1);
        pose.popPose();
    }
}
