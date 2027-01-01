package dev.scultech.client.gantry;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.scultech.ModConfig;
import dev.scultech.client.render.rivet.RivetMotion.Placement;
import dev.scultech.client.render.rivet.RivetShape;
import dev.scultech.client.render.rivet.RivetShape.Limb;
import dev.scultech.client.render.silt.SiltShape;
import dev.scultech.client.render.starling.StarlingShape;
import dev.scultech.client.render.suit.SuitLook;
import dev.scultech.client.render.suit.SuitPiece;
import dev.scultech.client.render.suit.SuitPlates;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitModule;
import dev.scultech.form.SuitPaint;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** The suit as light, for the pad's screen and above its monitor: what is built in its colours, what is missing as edges, a glow on every part that carries a module. */
public final class Hologram {
    public static final int LIGHT = 0x62E6FF;
    /** Milliseconds of the flash after a module was put in. */
    public static final int FLASH = 700;
    /** Pixels of the model from the crest to the soles, and the middle between them. */
    static final float TALL = 36F, MIDDLE = 7.5F;

    /**
     * @param suit     which one, the Rivet if there is none
     * @param built    sections that are there, less than 0 without a suit
     * @param progress 0..1 of the section after them
     * @param flash    1 .. 0 on the parts of {@code fitted}
     */
    public record Look(SuitLook suit, int built, float progress, SuitPaint paint, List<SuitModule> modules, @Nullable SuitModule fitted, float flash) {}

    /** What is hot: the marks of modules and the part that is being welded. */
    public static int hot(SuitLook suit) {
        return switch (suit.suit) {
            case STARLING -> 0xB07CFF;
            case SILT -> 0xB8FF3C;
            default -> 0xFFC24A;
        };
    }

    /** Where a module sits. */
    public static List<SuitPiece> pieces(SuitLook suit, SuitModule module) {
        if (suit.suit == FormType.SILT || suit.suit == FormType.SCULTECH) {
            return switch (module) {
                case FOCUS_LENS, QUARRY_LENS -> List.of(SiltShape.Piece.RIGHT_ARM);
                case BORING_GAUNTLET -> List.of(SiltShape.Piece.LEFT_ARM);
                case LONG_ARM -> List.of(SiltShape.Piece.LEFT_ARM, SiltShape.Piece.RIGHT_ARM);
                case SHOCK_PLATING, DEFLECTOR, REFLEX_BEACON, SOLAR_SKIN -> List.of(SiltShape.Piece.CHEST);
                case GYRO_FRAME, MAGNET_COIL, RESERVE_CELL -> List.of(SiltShape.Piece.PELVIS);
                case SERVO_BOOSTERS, OVERDRIVE_THRUSTERS -> List.of(SiltShape.Piece.LEFT_LEG, SiltShape.Piece.RIGHT_LEG);
                case SEALED_HELMET, ORE_SCANNER -> List.of(SiltShape.Piece.HEAD);
                case NANO_MULTITOOL, NANO_COMBAT -> List.of(SiltShape.Piece.LEFT_ARM, SiltShape.Piece.RIGHT_ARM);
                case ADAPTIVE_PLATING -> List.of(SiltShape.Piece.CHEST, SiltShape.Piece.PELVIS, SiltShape.Piece.LEFT_LEG, SiltShape.Piece.RIGHT_LEG);
                case SWARM, RECONSTRUCTION, MIRROR_SWARM -> List.of(SiltShape.Piece.CHEST);
                case SPARE_SWARM, DUST_FORM -> SiltShape.Piece.ALL.stream().<SuitPiece>map(piece -> piece).toList();
                case LEAP_JETS, COOLING_VENTS, SHRIKE_FINS, GROUND_SLAM, BULWARK, SONIC_BURST, STASIS_PULSE -> List.of(); // do not fit
            };
        }
        if (suit.suit == FormType.STARLING) {
            return switch (module) {
                case FOCUS_LENS -> List.of(StarlingShape.Piece.RIGHT_ARM);
                case BORING_GAUNTLET -> List.of(StarlingShape.Piece.LEFT_ARM);
                case SHOCK_PLATING -> List.of(StarlingShape.Piece.CHEST);
                case COOLING_VENTS, SOLAR_SKIN, OVERDRIVE_THRUSTERS, SHRIKE_FINS, SONIC_BURST -> List.of(StarlingShape.Piece.BACK);
                case QUARRY_LENS -> List.of(StarlingShape.Piece.RIGHT_ARM);
                case LONG_ARM -> List.of(StarlingShape.Piece.LEFT_ARM, StarlingShape.Piece.RIGHT_ARM);
                case REFLEX_BEACON, DEFLECTOR, STASIS_PULSE -> List.of(StarlingShape.Piece.CHEST);
                case GYRO_FRAME, MAGNET_COIL -> List.of(StarlingShape.Piece.PELVIS);
                case SERVO_BOOSTERS -> List.of(StarlingShape.Piece.LEFT_LEG, StarlingShape.Piece.RIGHT_LEG);
                case RESERVE_CELL -> List.of(StarlingShape.Piece.PELVIS);
                case SEALED_HELMET, ORE_SCANNER -> List.of(StarlingShape.Piece.HELMET);
                case LEAP_JETS, NANO_MULTITOOL, NANO_COMBAT, ADAPTIVE_PLATING, SWARM, RECONSTRUCTION, SPARE_SWARM, GROUND_SLAM, BULWARK, DUST_FORM, MIRROR_SWARM -> List.of(); // do not fit
            };
        }
        return switch (module) {
            case FOCUS_LENS, GROUND_SLAM -> List.of(RivetShape.Piece.GAUNTLET_RIGHT);
            case BORING_GAUNTLET -> List.of(RivetShape.Piece.GAUNTLET_LEFT);
            case SHOCK_PLATING -> List.of(RivetShape.Piece.CHEST);
            case COOLING_VENTS -> List.of(RivetShape.Piece.BACK);
            case SERVO_BOOSTERS -> List.of(RivetShape.Piece.GREAVE_LEFT, RivetShape.Piece.GREAVE_RIGHT);
            case LEAP_JETS -> List.of(RivetShape.Piece.BOOT_LEFT, RivetShape.Piece.BOOT_RIGHT);
            case RESERVE_CELL -> List.of(RivetShape.Piece.BELT);
            case SOLAR_SKIN -> List.of(RivetShape.Piece.SHOULDER_LEFT, RivetShape.Piece.SHOULDER_RIGHT);
            case SEALED_HELMET -> List.of(RivetShape.Piece.HELMET);
            case ORE_SCANNER -> List.of(RivetShape.Piece.VISOR);
            case LONG_ARM -> List.of(RivetShape.Piece.GAUNTLET_LEFT, RivetShape.Piece.GAUNTLET_RIGHT);
            case GYRO_FRAME, MAGNET_COIL -> List.of(RivetShape.Piece.BELT);
            case DEFLECTOR -> List.of(RivetShape.Piece.CHEST);
            case BULWARK -> List.of(RivetShape.Piece.CHEST, RivetShape.Piece.BOOT_LEFT, RivetShape.Piece.BOOT_RIGHT);
            case OVERDRIVE_THRUSTERS, QUARRY_LENS, SHRIKE_FINS, REFLEX_BEACON, NANO_MULTITOOL, NANO_COMBAT, ADAPTIVE_PLATING, SWARM, RECONSTRUCTION, SPARE_SWARM,
                    SONIC_BURST, STASIS_PULSE, DUST_FORM, MIRROR_SWARM -> List.of(); // do not fit
        };
    }

    /** How bright the parts of a module are, so many milliseconds after it was put in. */
    public static float flash(long passed) {
        if (passed < 0 || passed >= FLASH) return 0F;
        float left = 1F - (float) passed / FLASH;
        return ModConfig.CLIENT.lessFlashing.get() ? 0.5F * left : left;
    }

    /** One turn in about 16 seconds. */
    public static float turn() {
        return (float) (Util.getMillis() % 16_000 / 16_000.0 * Math.PI * 2);
    }

    private static Matrix4f limb(Limb limb) {
        float out = switch (limb) {
            case LEFT_ARM -> -0.16F;
            case RIGHT_ARM -> 0.16F;
            case LEFT_LEG -> -0.04F;
            case RIGHT_LEG -> 0.04F;
            default -> 0F;
        };
        return new Matrix4f().translation(limb.x, limb.y, limb.z).rotateZ(out);
    }

    /** The middle of a part, in pixels of the model. */
    public static Vector3f middle(SuitPiece piece) {
        Vector3f grip = piece.grip();
        return limb(piece.limb()).transformPosition(new Vector3f(grip.x * 0.6F, piece.limb() == Limb.HEAD ? -4F : grip.y, grip.z));
    }

    /** In the space of a player's model, 1 = 1 block, +y down. */
    static void submit(PoseStack pose, SubmitNodeCollector collector, Look look) {
        SuitPlates plates = look.suit.plates();
        if (plates == null) return;
        boolean calm = ModConfig.CLIENT.lessFlashing.get();
        float pulse = calm ? 0.4F : 0.4F + 0.15F * (float) Math.sin(Util.getMillis() % 100_000 / 420.0);
        int hot = hot(look.suit);
        for (SuitPiece piece : look.suit.pieces) {
            Matrix4f at = limb(piece.limb());
            boolean hit = look.fitted != null && look.flash > 0F && pieces(look.suit, look.fitted).contains(piece);
            if (piece.section() <= look.built) {
                boolean fitted = look.modules.stream().anyMatch(module -> pieces(look.suit, module).contains(piece));
                plates.submit(pose, collector, piece, new Placement(at, true, hit ? look.flash : 0F, 0.9F), look.paint, 0xF000F0, OverlayTexture.NO_OVERLAY, 0);
                plates.wire(pose, collector, piece, at, fitted ? hot : LIGHT, fitted ? pulse : 0.22F);
                if (hit) plates.flare(pose, collector, piece, at, look.flash);
            } else {
                boolean next = piece.section() == look.built + 1 && look.progress > 0F;
                plates.wire(pose, collector, piece, at, next ? hot : LIGHT, next ? 0.3F + 0.6F * look.progress : 0.4F);
            }
        }
    }

    private Hologram() {}
}
