package dev.scultech.client.render.starling;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.rivet.RivetMotion;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.form.SuitPaint;
import java.util.stream.Stream;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** The plates of the Starling, and a Strike Fin. */
public final class StarlingPlates extends SuitPlates {
    public StarlingPlates() {
        super("textures/entity/starling/suit", StarlingShape.TEXTURE_SIZE, Stream.concat(StarlingShape.BOXES.stream(), StarlingShape.FIN.stream()).toList(), 0xFFE9DDFF);
    }

    void fin(PoseStack pose, SubmitNodeCollector collector, RivetMotion.Placement at, SuitPaint paint, int light, int overlay, int outline) {
        submit(pose, collector, StarlingShape.Extra.FIN, at, paint, light, overlay, outline);
    }
}
