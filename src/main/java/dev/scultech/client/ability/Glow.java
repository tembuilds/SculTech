package dev.scultech.client.ability;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.scultech.SculTech;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Light that adds up. Vanilla's lightning also writes depth, so its bright core cuts holes into the glow around it; this does not. Seen from both sides. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class Glow {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(SculTech.id("pipeline/glow"))
            .withVertexShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
            .withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
            .withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();

    /** Not added up but laid over what is behind, so that a line keeps its colour before a bright wall. Also behind walls, or not. */
    public static final RenderType LINE = line("line", CompareOp.GREATER_THAN_OR_EQUAL), LINE_THROUGH = line("line_through", CompareOp.ALWAYS_PASS);
    private static @org.jspecify.annotations.Nullable List<RenderPipeline> lines;

    private static RenderType line(String name, CompareOp depth) {
        RenderPipeline pipeline = PIPELINE.toBuilder().withLocation(SculTech.id("pipeline/" + name)).withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(new DepthStencilState(depth, false)).build();
        if (lines == null) lines = new ArrayList<>();
        lines.add(pipeline);
        return RenderType.create("scultech_" + name, RenderSetup.builder(stage -> stage == null ? pipeline
                : RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage))).createRenderSetup());
    }

    static final RenderType TYPE = RenderType.create("scultech_glow", RenderSetup.builder(stage -> stage == null ? PIPELINE // other stages: "improved transparency"
            : RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage))).createRenderSetup());

    @SubscribeEvent
    static void register(RegisterRenderPipelinesEvent event) {
        event.registerStaticPipeline(PIPELINE, RenderPassLayouts.COLOR_DEPTH);
        lines.forEach(line -> event.registerStaticPipeline(line, RenderPassLayouts.COLOR_DEPTH));
    }

    private Glow() {}
}
