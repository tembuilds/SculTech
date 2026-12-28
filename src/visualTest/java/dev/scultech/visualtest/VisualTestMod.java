package dev.scultech.visualtest;

import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Exists only in the source set "visualTest", so it can never end up in the released jar. */
@Mod(value = VisualTestMod.MODID, dist = Dist.CLIENT)
public final class VisualTestMod {
    public static final String MODID = "scultech_visualtest";

    public VisualTestMod(IEventBus modBus) {
        // Not just "scultech": the project folder has that name too, so any warning with a path would match.
        LogWatch log = LogWatch.install(Pattern.compile(
                "scultech:|mod/scultech\\b|dev\\.scultech\\.(?!visualtest)|Registry loading errors"));
        VisualTestDriver driver = new VisualTestDriver(log, SculTechScript.create());
        modBus.addListener(FMLClientSetupEvent.class,
                event -> event.enqueueWork(() -> QuietOptions.apply(Minecraft.getInstance())));
        driver.register(NeoForge.EVENT_BUS);
    }
}
