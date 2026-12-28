package dev.scultech.client.machine;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.MapCodec;
import dev.scultech.client.cradle.Boxes;
import dev.scultech.machine.Machines;
import dev.scultech.machine.TankBlock;
import dev.scultech.machine.TankBlockEntity;
import dev.scultech.machine.TankItem;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** The fluid in a tank, in the world and as an item, and the exact amount above the tank under the crosshair. */
final class TankRenderer implements BlockEntityRenderer<TankBlockEntity, TankRenderer.State> {
    /** In pixels: the floor, the highest surface, and from the middle to the sides, half a pixel behind the glass. */
    private static final float FLOOR = 2, FULL = 14.2F, SIDE = 6.5F;
    private static final Vec3 LABEL = new Vec3(0.5, 0.85, 0.5);

    /** How full: 0 to 1. */
    private record Contents(SimpleFluidContent fluid, float level) {}

    static final class State extends BlockEntityRenderState {
        @Nullable Contents contents;
        @Nullable Component label;
    }

    private static @Nullable Contents contents(SimpleFluidContent fluid, int capacity) {
        return fluid.isEmpty() ? null : new Contents(fluid, Math.min(1F, (float) fluid.getAmount() / capacity));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TankBlockEntity tank, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(tank, state, partialTicks, camera, breaking);
        state.contents = contents(SimpleFluidContent.copyOf(tank.fluid.stack()), tank.capacity());
        Minecraft mc = Minecraft.getInstance();
        boolean aimed = !mc.gui.hud.isHidden() && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(tank.getBlockPos());
        state.label = aimed ? TankItem.contents(tank.fluid.stack(), tank.capacity()) : null;
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        fluid(state.contents, stack, collector, state.lightCoords);
        if (state.label != null) collector.submitNameTag(stack, LABEL, 0, state.label, true, LightCoordsUtil.FULL_BRIGHT, camera);
    }

    private static void fluid(@Nullable Contents contents, PoseStack stack, SubmitNodeCollector collector, int around) {
        if (contents == null) return;
        FluidState fluid = contents.fluid.getFluid().defaultFluidState();
        FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid);
        TextureAtlasSprite sprite = model.stillMaterial().sprite();
        int tint = model.fluidTintSource() == null ? -1 : model.fluidTintSource().colorAsStack(contents.fluid.copy());
        int light = fluid.createLegacyBlock().getLightEmission() > 0 ? LightCoordsUtil.FULL_BRIGHT : around;
        float top = Mth.lerp(contents.level, FLOOR + 0.15F, FULL);
        stack.pushPose();
        stack.translate(0.5F, 0F, 0.5F);
        collector.submitCustomGeometry(stack, RenderTypes.entityTranslucentCull(sprite.atlasLocation()), (pose, buffer) -> {
            VertexConsumer out = sprite.wrap(buffer);
            Boxes.quad(pose, out, -SIDE, top, SIDE, SIDE, top, SIDE, SIDE, top, -SIDE, -SIDE, top, -SIDE, 8 - SIDE, 8 - SIDE, 2 * SIDE, 2 * SIDE, 0, 1, 0, tint, light);
            for (int turn = 0; turn < 4; turn++) {
                pose.pose().rotateY(Mth.HALF_PI);
                pose.normal().rotateY(Mth.HALF_PI);
                Boxes.quad(pose, out, -SIDE, FLOOR, SIDE, SIDE, FLOOR, SIDE, SIDE, top, SIDE, -SIDE, top, SIDE, 8 - SIDE, 16 - top, 2 * SIDE, top - FLOOR, 0, 0, 1, tint, light);
            }
        });
        stack.popPose();
    }

    /** The same in hand and inventory, in front of the block model: see items/ichor_tank.json. */
    static final class Item implements SpecialModelRenderer<Contents> {
        @Override
        public @Nullable Contents extractArgument(ItemStack stack) {
            return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof TankBlock tank
                    ? contents(stack.getOrDefault(Machines.TANK_CONTENT.get(), SimpleFluidContent.EMPTY), TankBlockEntity.capacity(tank.ichor)) : null;
        }

        @Override
        public void submit(@Nullable Contents contents, PoseStack stack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
            fluid(contents, stack, collector, light);
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) {
            output.accept(new Vector3f());
            output.accept(new Vector3f(1));
        }

        record Unbaked() implements SpecialModelRenderer.Unbaked<Contents> {
            static final MapCodec<Unbaked> CODEC = MapCodec.unit(new Unbaked());

            @Override
            public SpecialModelRenderer<Contents> bake(BakingContext context) {
                return new Item();
            }

            @Override
            public MapCodec<Unbaked> type() {
                return CODEC;
            }
        }
    }
}
