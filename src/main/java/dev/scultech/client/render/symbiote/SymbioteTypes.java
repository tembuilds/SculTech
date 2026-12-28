package dev.scultech.client.render.symbiote;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import dev.scultech.SculTech;
import java.util.function.BiFunction;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Textures and render types. The dissolve ones draw a pixel once the alpha of the tint has reached the alpha of the mask there. */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class SymbioteTypes {
    static final Identifier SKIN = texture("symbiote");
    static final Identifier GLOW = texture("symbiote_glow");
    static final Identifier EDGE = texture("symbiote_edge");
    static final Identifier MASK_ON = texture("symbiote_on");
    static final Identifier MASK_OFF = texture("symbiote_off");
    static final Identifier STRAND_SKIN = texture("symbiote_strand");
    static final Identifier STRAND_GLOW = texture("symbiote_strand_glow");

    static final RenderType SOLID = RenderTypes.entityCutout(SKIN);
    static final RenderType SHINE = RenderTypes.eyes(GLOW);
    static final RenderType STRAND = RenderTypes.entityCutout(STRAND_SKIN);
    static final RenderType CLAW = RenderTypes.entityCutout(SculTech.id("textures/entity/ability/claw.png"));
    static final RenderType STRAND_SHINE = RenderTypes.eyes(STRAND_GLOW);

    /** Vanilla's entity shader with its switches for "dissolve" and "emissive" both on. Does not blend, so it needs no extra transparency stages. */
    private static final EntityRenderPipelineVariant DISSOLVE_EMISSIVE = new EntityRenderPipelineVariant(
            "scultech_dissolve_emissive", ColorTargetState.DEFAULT, DepthStencilState.DEFAULT, EntityRenderPipelineVariant.Lighting.NONE,
            false, false, true, false, false, true, false, true, false);

    private static final BiFunction<Identifier, Identifier, RenderType> EMISSIVE = Util.memoize((texture, mask) -> RenderType.create(
            "scultech_dissolve_emissive",
            RenderSetup.nonOitBuilder(RenderPipelines.entity(new RenderPipelines.EntityParameters(DISSOLVE_EMISSIVE, null)))
                    .withTexture("Sampler0", texture).withTexture("DissolveMaskSampler", mask).createRenderSetup()));

    static RenderType spreadingSkin(Identifier mask) {
        return RenderTypes.entityCutoutDissolve(SKIN, mask);
    }

    public static RenderType spreadingLight(Identifier texture, Identifier mask) {
        return EMISSIVE.apply(texture, mask);
    }

    private static Identifier texture(String name) {
        return SculTech.id("textures/entity/form/" + name + ".png");
    }

    @SubscribeEvent
    static void pipelines(RegisterRenderPipelinesEvent event) {
        event.registerDynamicPipelines((registrar, context) -> registrar.registerVariant(
                DISSOLVE_EMISSIVE, stage -> RenderPipelines.entity(new RenderPipelines.EntityParameters(DISSOLVE_EMISSIVE, stage))));
    }

    private SymbioteTypes() {}
}
