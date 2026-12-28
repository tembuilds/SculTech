package dev.scultech.visualtest.scripts;

import dev.scultech.form.Home;
import dev.scultech.form.SuitPaint;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.silt.FabricatorBlockEntity;
import dev.scultech.visualtest.Script;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** The implant over the table in its own colours: plain, painted, and painted anew while it hangs there. Then a STARLING called from the wrong dimension. */
public final class FabricatorPaint {
    public static Script create() {
        Script s = Fabricator.begin().server("near", player -> Fabricator.stand(player, 1.4, 0.4)).firstPerson(100, 25);
        lay(s, "plain", 0, 0, 0);
        lay(s, "red", 0xFFD02020, 0xFFF0F0F0, 0xFF20C0FF);
        lay(s, "blue", 0xFF2040D0, 0xFFE0A020, 0xFFFF40C0);
        return s.hud(true).server("home in the Nether", player -> player.setData(ModAttachments.HOME, new Home(Level.NETHER, BlockPos.ZERO, UUID.randomUUID()))).ticks(5).hold("key.scultech.form").ticks(20).shot("starling_far").release("key.scultech.form").ticks(20).server("asked", dev.scultech.form.Forms::toggle).ticks(4).shot("starling_far_2")
                .release("key.scultech.form").server("no home", player -> player.removeData(ModAttachments.HOME)).ticks(3);
    }

    private static void lay(Script s, String name, int primary, int secondary, int glow) {
        s.server(name, player -> put(player, primary, secondary, glow)).ticks(8).shot("implant_" + name);
    }

    private static void put(ServerPlayer player, int primary, int secondary, int glow) {
        ItemStack implant = Fabricator.implant(3_000_000);
        if (primary != 0) {
            Gantry.paint(implant, SuitPaint.Channel.PRIMARY, primary);
            Gantry.paint(implant, SuitPaint.Channel.SECONDARY, secondary);
            Gantry.paint(implant, SuitPaint.Channel.GLOW, glow);
        }
        Fabricator.table(player).items.set(FabricatorBlockEntity.IMPLANT, ItemResource.of(implant), 1);
    }

    private FabricatorPaint() {}
}
