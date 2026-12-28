package dev.scultech.client.silt;

import dev.scultech.client.render.rivet.Sparks;
import dev.scultech.client.render.silt.Grains;
import dev.scultech.client.render.silt.SiltPulse;
import dev.scultech.form.SuitModule;
import dev.scultech.silt.FabricatorBlockEntity;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The noise of a module that the swarm takes in, and the ring of light when it is theirs. The scenes have their sounds in SceneType. */
final class FabricatorEffects {
    record Hum(SoundEvent sound, float volume, float pitch) {}

    /** All at once they are one deep hum. */
    static final List<Hum> HUM = List.of(new Hum(SoundEvents.BEACON_POWER_SELECT, 0.7F, 0.55F), new Hum(SoundEvents.CONDUIT_ACTIVATE, 0.7F, 0.7F));

    /** Whoever has the screen open has heard it already, without waiting for the server. */
    private static boolean heard() {
        return Minecraft.getInstance().gui.screen() instanceof FabricatorScreen;
    }

    static void fitted(FabricatorBlockEntity table, SuitModule module) {
        if (heard()) return;
        play(table, SoundEvents.COPPER_TRAPDOOR_CLOSE, 0.7F, 0.8F);
        play(table, SoundEvents.PISTON_EXTEND, 0.4F, 1.5F);
    }

    static void tick(FabricatorBlockEntity table) {
        if (table.fitted == null || !(table.getLevel() instanceof ClientLevel level)) return;
        long passed = level.getGameTime() - table.fittedAt;
        if (passed >= 6 && passed <= 30 && passed % 3 == 0) play(table, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5F, 0.5F + passed * 0.03F);
        if (passed == 34) play(table, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 0.7F);
        if (passed != 46) return;
        if (!heard()) for (Hum hum : HUM) play(table, hum.sound, hum.volume, hum.pitch);
        Entity host = table.view().host() < 0 ? null : level.getEntity(table.view().host());
        if (host instanceof Player player) SiltPulse.start(player, false);
        Vec3 at = host != null ? host.position().add(0, 1.1, 0) : table.anchor().add(Vec3.atLowerCornerOf(table.facing().getUnitVec3i()).scale(-0.4)).add(0, 0.31, 0); // where the renderer lets it hover
        int glow = table.view().colours().glow() == 0 ? 0xFF000000 | Grains.LIME : table.view().colours().glow();
        for (int i = -1; i <= 1; i++) Sparks.ring(level, at.add(0, i * 0.35, 0), new Vec3(0, 1, 0), i == 0 ? 28 : 16, glow);
    }

    private static void play(FabricatorBlockEntity table, SoundEvent sound, float volume, float pitch) {
        Vec3 at = table.anchor().add(0, 0.5, 0);
        table.getLevel().playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch, false);
    }

    private FabricatorEffects() {}
}
