package dev.scultech.visualtest.scripts;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.client.render.symbiote.CultureModel;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The creature in the glass by itself: four stages of growth, pressed flat, other colours. */
public final class SymbioteCulture {
    public static Script create() {
        NeoForge.EVENT_BUS.addListener((SubmitCustomGeometryEvent event) -> {
            Minecraft mc = Minecraft.getInstance();
            float age = mc.player.tickCount + mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
            PoseStack pose = event.getPoseStack();
            for (int i = 0; i < 8; i++) {
                pose.pushPose();
                pose.translate(new Vec3(0.5 + 1.5 - i % 4, -58.4 - i / 4 * 1.05, 3.2).subtract(camera));
                int colour = i == 6 ? 0xFF3B30 : i == 7 ? 0x1D1D21 : 0x29DFEB;
                CultureModel.submit(pose, event.getSubmitNodeCollector(), 0xF000F0, colour, i < 4 ? 0.25F * (i + 1) : 1F, age + i * 7, i == 4 ? 90F : i == 5 ? 180F : 150F + i * 12F, i == 5 ? 1F : 0F);
                pose.popPose();
            }
        });
        return new Script().hud(false).firstPerson(0, 0).ticks(10).shot("culture_a").ticks(17).shot("culture_b").ticks(9).shot("culture_c");
    }
}
