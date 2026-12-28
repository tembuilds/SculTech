package dev.scultech.client.render.rivet;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.rivet.RivetShape.Pack;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.form.SuitPaint;
import java.util.stream.Stream;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** The plates of the Rivet, and those of its pack. */
public final class RivetPlates extends SuitPlates {
    public RivetPlates() {
        super("textures/entity/form/rivet", RivetShape.TEXTURE_SIZE, Stream.concat(RivetShape.BOXES.stream(), RivetShape.PACK.stream()).toList(), 0xFFFFF0C8);
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, Pack part, RivetMotion.Placement at, SuitPaint paint, int light, int overlay, int outline) {
        submit(poseStack, collector, (Object) part, at, paint, light, overlay, outline);
    }
}
