package dev.scultech.client.render.rivet;

import dev.scultech.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Hot sparks off metal. Vanilla's electric spark, but orange, faster, and flying away from the plate. */
public final class Sparks {
    /** @param away roughly where they go; length = speed, blocks per tick */
    public static void burst(ClientLevel level, Vec3 at, Vec3 away, int count) {
        RandomSource random = level.getRandom();
        if (ModConfig.CLIENT.lessFlashing.getAsBoolean()) count = (count + 1) / 2;
        // Small in front of your own eyes, else they hide the work.
        float size = (float) Math.clamp(at.distanceTo(Minecraft.getInstance().gameRenderer.mainCamera().position()) * 0.35, 0.2, 1);
        double spread = 0.7 * away.length() + 0.03;
        for (int i = 0; i < count; i++) {
            if (!(Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0) instanceof SingleQuadParticle spark)) return;
            float heat = random.nextFloat();
            spark.setColor(1F, 0.55F + 0.4F * heat, 0.12F + 0.5F * heat * heat);
            spark.setParticleSpeed(away.x + random.nextGaussian() * spread, away.y + random.nextGaussian() * spread, away.z + random.nextGaussian() * spread);
            spark.setLifetime(3 + random.nextInt(7));
            spark.scale(size * (0.5F + 0.5F * random.nextFloat()));
        }
    }

    /** The Starling's: evenly round the place where a part locked, in the colour of its lights. @param out off the body; @param tint 0 = as built */
    public static void ring(ClientLevel level, Vec3 at, Vec3 out, int count, int tint) {
        RandomSource random = level.getRandom();
        if (ModConfig.CLIENT.lessFlashing.getAsBoolean()) count = (count + 1) / 2;
        if (tint == 0) tint = 0xB79CFF;
        float size = (float) Math.clamp(at.distanceTo(Minecraft.getInstance().gameRenderer.mainCamera().position()) * 0.35, 0.2, 1);
        Vec3 u = out.cross(Math.abs(out.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), v = out.cross(u);
        for (int i = 0; i < count; i++) {
            if (!(Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 0, 0, 0) instanceof SingleQuadParticle spark)) return;
            double turn = Math.PI * 2 * i / count, speed = 0.13 + 0.03 * random.nextFloat();
            Vec3 way = u.scale(Math.cos(turn) * speed).add(v.scale(Math.sin(turn) * speed)).add(out.scale(0.03));
            float white = random.nextFloat() * 0.7F;
            spark.setColor(white + (1 - white) * (tint >> 16 & 255) / 255F, white + (1 - white) * (tint >> 8 & 255) / 255F, white + (1 - white) * (tint & 255) / 255F);
            spark.setParticleSpeed(way.x, way.y, way.z);
            spark.setLifetime(5 + random.nextInt(4));
            spark.scale(size * (0.6F + 0.4F * random.nextFloat()));
        }
    }

    private Sparks() {}
}
