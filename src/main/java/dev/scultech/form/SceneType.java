package dev.scultech.form;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

/**
 * Every transformation: how long it takes, when each body part locks, and what is heard and seen when.
 * The numbers are section 5 of docs/DESIGN.md. Server and client both read them from here.
 */
public enum SceneType implements StringRepresentable {
    RIVET_DRESS(120, Kind.ON, true),
    RIVET_UNDRESS(60, Kind.OFF, true),
    RIVET_EJECT(24, Kind.OFF, false),
    SYMBIOTE_FIRST_BOND(80, Kind.ON, false),
    SYMBIOTE_MANIFEST(50, Kind.ON, false),
    SYMBIOTE_RETRACT(24, Kind.OFF, false),
    REFUSE_SUIT(30, Kind.NEUTRAL, true),
    REFUSE_SYMBIOTE(20, Kind.NEUTRAL, false),
    SEVERANCE(100, Kind.NEUTRAL, true),
    RIVET_UNFOLD(24, Kind.ON, false),
    /** Eight parts from afar, from home or out of a pad's hooks. The scene's anchor is where they come from, not where the player stands. */
    STARLING_CALL(80, Kind.ON, false),
    /** And away again, towards the anchor. */
    STARLING_LEAVE(30, Kind.OFF, false),
    /** Off the hooks of a gantry, from the feet up, held in the air above the pad. Nothing can hurt the player meanwhile. */
    STARLING_DRESS(112, Kind.ON, true),
    /** Lying on a nanobot fabricator: the swarm goes in. Anything that disturbs it ends it, and until its last tick nothing has changed. */
    IMPLANT(400, Kind.NEUTRAL, true),
    /** And out again. */
    EXTRACT(200, Kind.NEUTRAL, true),
    /** The SILT comes out of the breastbone and spreads over the body, the face last. Its wearer goes on with what they are doing. */
    SILT_DEPLOY(40, Kind.ON, false),
    /** And flows back, from the ends of the limbs. */
    SILT_RETRACT(20, Kind.OFF, false),
    /** Sculk grows up the left side while plates lock on up the right, and the seam closes over the face. Its wearer goes on with what they are doing. */
    SCULTECH_DEPLOY(50, Kind.ON, false),
    /** The seam opens, and both halves go back the way they came. */
    SCULTECH_RETRACT(25, Kind.OFF, false),
    /** In a fusion chamber: both halves of the suit close around the player and sink in. Like {@link #IMPLANT}, but standing. */
    SCULTECH_JOIN(80, Kind.NEUTRAL, true),
    /** And out again. */
    SCULTECH_PART(200, Kind.NEUTRAL, true);

    /** IMPLANT: the bands are shut and the drones out, the shell is whole, it has gone in. EXTRACT: it starts to come out, it is out, it is packed. */
    public static final int SHUT = 60, SHELL = 300, SUNK = 360, OPENS = 30, OUT = 100, PACKED = 170;

    /** STARLING_DRESS: in the air from the first to the second of these ticks, and on the ground again at the last. */
    public static final int RISEN = 20, SINKS = 92, LANDS = 98;

    /** ON: ends worn. OFF: ends bare. NEUTRAL: changes nothing about what is worn. */
    public enum Kind { ON, OFF, NEUTRAL }

    public static final Codec<SceneType> CODEC = StringRepresentable.fromEnum(SceneType::values);
    private static final SceneType[] VALUES = values();
    public static final StreamCodec<ByteBuf, SceneType> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> VALUES[Math.floorMod(i, VALUES.length)], SceneType::ordinal);

    public final int length;
    public final Kind kind;
    /** The player is held at the scene's anchor, facing its yaw. */
    public final boolean clamped;
    private final Map<BodyPart, Integer> locks = new EnumMap<>(BodyPart.class);
    private final List<Beat> beats = new ArrayList<>();

    SceneType(int length, Kind kind, boolean clamped) {
        this.length = length;
        this.kind = kind;
        this.clamped = clamped;
    }

    /** The form key again plays it backwards. */
    public boolean reversible() {
        return kind != Kind.NEUTRAL && this != SYMBIOTE_FIRST_BOND;
    }

    /** No attacks meanwhile. The refused symbiote does not touch you, and the suit folds and unfolds too fast to matter. */
    public boolean handsBusy() {
        return this != REFUSE_SYMBIOTE && this != RIVET_EJECT && this != RIVET_UNFOLD && this != STARLING_LEAVE && (suit() == null || !suit().implanted());
    }

    /** What lives in them comes out. */
    public boolean comesOut() {
        return this == SILT_DEPLOY || this == SCULTECH_DEPLOY;
    }

    /** In a machine that puts a suit into the player or takes it out, see {@link Implanting}. */
    public boolean surgical() {
        return lies() || this == SCULTECH_JOIN || this == SCULTECH_PART;
    }

    /** Of the nanobot fabricator: the player lies. */
    public boolean lies() {
        return this == IMPLANT || this == EXTRACT;
    }

    /** What is in the machine goes into them. */
    public boolean entering() {
        return this == IMPLANT || this == SCULTECH_JOIN;
    }

    /** Nothing but the void and commands can hurt whoever is held in it. */
    public boolean safe() {
        return this == STARLING_DRESS;
    }

    /** Which suit is seen in it, or null. */
    public @Nullable FormType suit() {
        return switch (this) {
            case RIVET_DRESS, RIVET_UNDRESS, RIVET_EJECT, RIVET_UNFOLD -> FormType.RIVET;
            case STARLING_CALL, STARLING_LEAVE, STARLING_DRESS -> FormType.STARLING;
            case SILT_DEPLOY, SILT_RETRACT -> FormType.SILT;
            case SCULTECH_DEPLOY, SCULTECH_RETRACT -> FormType.SCULTECH;
            default -> null;
        };
    }

    /** The tick at which the part starts (ON) or stops (OFF) to protect. -1 for scenes without parts. */
    public int lock(BodyPart part) {
        return locks.getOrDefault(part, -1);
    }

    public boolean protects(BodyPart part, float frame) {
        return switch (kind) {
            case ON -> frame >= lock(part);
            case OFF -> frame < lock(part);
            case NEUTRAL -> false;
        };
    }

    /** 0..1: how much of the form's protection counts at this frame. */
    public float share(float frame) {
        float sum = 0F;
        for (BodyPart part : BodyPart.values()) {
            if (protects(part, frame)) sum += part.share;
        }
        return Math.min(1F, sum);
    }

    public List<Beat> beats() {
        return beats;
    }

    private void locks(int head, int chest, int back, int pelvis, int leftArm, int rightArm, int leftLeg, int rightLeg) {
        locks.put(BodyPart.HEAD, head);
        locks.put(BodyPart.CHEST, chest);
        locks.put(BodyPart.BACK, back);
        locks.put(BodyPart.PELVIS, pelvis);
        locks.put(BodyPart.LEFT_ARM, leftArm);
        locks.put(BodyPart.RIGHT_ARM, rightArm);
        locks.put(BodyPart.LEFT_LEG, leftLeg);
        locks.put(BodyPart.RIGHT_LEG, rightLeg);
    }

    private void beats(Beat... all) {
        beats.addAll(List.of(all));
    }

    static {
        RIVET_DRESS.locks(108, 58, 58, 46, 82, 86, 36, 40);
        RIVET_DRESS.beats(
                Beat.sound(0, null, "block.piston.extend", 0.7F, 0.6F),
                Beat.sound(6, null, "block.piston.extend", 0.7F, 0.8F),
                Beat.hit(22, BodyPart.LEFT_LEG, "block.iron_door.close", 0.70F, 6, 0.4F),
                Beat.hit(28, BodyPart.RIGHT_LEG, "block.iron_door.close", 0.74F, 6, 0.4F),
                Beat.hit(36, BodyPart.LEFT_LEG, "block.iron_door.close", 0.79F, 6, 0.4F),
                Beat.hit(40, BodyPart.RIGHT_LEG, "block.iron_door.close", 0.83F, 6, 0.4F),
                Beat.hit(46, BodyPart.PELVIS, "block.chain.place", 0.88F, 6, 0.4F),
                Beat.hit(58, BodyPart.CHEST, "block.anvil.land", 0.93F, 20, 1.2F),
                Beat.hit(70, BodyPart.LEFT_ARM, "block.iron_door.close", 0.99F, 6, 0.4F),
                Beat.hit(74, BodyPart.RIGHT_ARM, "block.iron_door.close", 1.05F, 6, 0.4F),
                Beat.hit(82, BodyPart.LEFT_ARM, "block.iron_trapdoor.close", 1.11F, 6, 0.4F),
                Beat.hit(86, BodyPart.RIGHT_ARM, "block.iron_trapdoor.close", 1.18F, 6, 0.4F));
        for (int i = 0; i < 8; i++) { // the rivet run
            RIVET_DRESS.beats(Beat.hit(88 + i, i % 2 == 0 ? BodyPart.CHEST : BodyPart.PELVIS, "block.grindstone.use", 1.2F + i * 0.08F, 2, 0F));
        }
        RIVET_DRESS.beats(
                Beat.sound(102, BodyPart.HEAD, "item.armor.equip_netherite", 1F, 1.25F),
                Beat.hit(108, BodyPart.HEAD, "block.copper_door.close", 1.32F, 4, 0.6F),
                Beat.sound(112, BodyPart.CHEST, "block.beacon.activate", 0.7F, 1.4F),
                Beat.puff(118, null, "block.fire.extinguish", 0.5F, 0.9F, "cloud", 16));

        RIVET_UNDRESS.locks(10, 34, 34, 40, 20, 24, 46, 50);
        RIVET_UNDRESS.beats(
                Beat.sound(0, BodyPart.CHEST, "block.beacon.deactivate", 0.6F, 1.2F),
                Beat.sound(10, BodyPart.HEAD, "block.copper_door.open", 0.8F, 1.2F),
                Beat.hit(20, BodyPart.LEFT_ARM, "block.iron_trapdoor.open", 1.1F, 3, 0F),
                Beat.hit(24, BodyPart.RIGHT_ARM, "block.iron_trapdoor.open", 1.05F, 3, 0F),
                Beat.hit(34, BodyPart.CHEST, "block.iron_door.open", 0.7F, 8, 0.4F),
                Beat.sound(40, BodyPart.PELVIS, "block.chain.break", 0.8F, 0.9F),
                Beat.sound(46, BodyPart.LEFT_LEG, "block.iron_door.open", 0.8F, 0.85F),
                Beat.sound(50, BodyPart.RIGHT_LEG, "block.iron_door.open", 0.8F, 0.8F),
                Beat.sound(56, null, "block.piston.contract", 0.7F, 0.7F));

        RIVET_EJECT.locks(4, 4, 4, 4, 4, 4, 4, 4);
        RIVET_EJECT.beats(
                Beat.hit(0, BodyPart.HEAD, "block.grindstone.use", 1.6F, 4, 0F),
                Beat.hit(4, BodyPart.CHEST, "block.iron_door.open", 0.6F, 20, 0.8F),
                Beat.puff(4, BodyPart.CHEST, "block.fire.extinguish", 0.6F, 1.1F, "cloud", 12),
                Beat.sound(10, BodyPart.BACK, "block.piston.contract", 0.6F, 1.2F),
                Beat.sound(14, BodyPart.BACK, "block.chain.place", 0.8F, 0.8F),
                Beat.sound(19, BodyPart.BACK, "block.iron_trapdoor.close", 0.7F, 1.0F),
                Beat.sound(21, BodyPart.BACK, "block.iron_trapdoor.close", 0.8F, 0.85F),
                Beat.hit(23, BodyPart.BACK, "block.iron_door.close", 0.75F, 6, 0.4F));

        RIVET_UNFOLD.locks(20, 16, 18, 12, 14, 14, 10, 11);
        RIVET_UNFOLD.beats(
                Beat.sound(0, BodyPart.BACK, "block.iron_trapdoor.open", 0.8F, 0.9F),
                Beat.sound(2, BodyPart.BACK, "block.piston.extend", 0.6F, 1.2F),
                Beat.hit(8, BodyPart.LEFT_LEG, "block.iron_trapdoor.close", 0.8F, 3, 0F),
                Beat.hit(11, BodyPart.RIGHT_LEG, "block.iron_trapdoor.close", 0.88F, 3, 0F),
                Beat.hit(14, BodyPart.LEFT_ARM, "block.iron_trapdoor.close", 0.96F, 3, 0F),
                Beat.hit(16, BodyPart.CHEST, "block.iron_door.close", 0.8F, 8, 0.5F),
                Beat.hit(20, BodyPart.HEAD, "block.copper_door.close", 1.3F, 4, 0.4F),
                Beat.sound(21, BodyPart.CHEST, "block.beacon.activate", 0.4F, 1.6F));

        STARLING_CALL.locks(74, 32, 38, 46, 22, 14, 54, 62);
        STARLING_CALL.beats(Beat.sound(0, null, "block.respawn_anchor.charge", 0.5F, 1.7F));
        BodyPart[] order = {BodyPart.RIGHT_ARM, BodyPart.LEFT_ARM, BodyPart.CHEST, BodyPart.BACK, BodyPart.PELVIS, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG, BodyPart.HEAD};
        // Each its own metal, a semitone higher than the one before.
        String[] metal = {"block.copper_trapdoor.close", "block.copper_trapdoor.close", "block.anvil.land", "block.iron_door.close", "block.chain.place", "block.copper_door.close",
                "block.copper_door.close", "item.armor.equip_netherite"};
        for (int i = 0; i < order.length; i++) {
            int at = STARLING_CALL.lock(order[i]);
            float pitch = 0.8F * (float) Math.pow(2, i / 12.0);
            STARLING_CALL.beats(Beat.sound(at - 9, order[i], "entity.breeze.shoot", 0.35F, 1.3F + i * 0.05F),
                    Beat.hit(at, order[i], metal[i], pitch, order[i] == BodyPart.CHEST ? 14 : 8, order[i] == BodyPart.CHEST ? 0.8F : 0.35F),
                    Beat.sound(at, order[i], "block.note_block.chime", 0.35F, (float) Math.pow(2, (i - 6) / 12.0)));
        }
        STARLING_CALL.beats(Beat.sound(77, BodyPart.CHEST, "block.beacon.activate", 0.6F, 1.8F));

        STARLING_DRESS.locks(84, 54, 47, 40, 63, 69, 26, 33);
        STARLING_DRESS.beats(Beat.sound(0, null, "block.respawn_anchor.charge", 0.5F, 1.4F), Beat.sound(8, null, "entity.breeze.slide", 0.4F, 1.2F));
        BodyPart[] upwards = {BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG, BodyPart.PELVIS, BodyPart.BACK, BodyPart.CHEST, BodyPart.LEFT_ARM, BodyPart.RIGHT_ARM, BodyPart.HEAD};
        String[] sounds = {"block.copper_door.close", "block.copper_door.close", "block.chain.place", "block.iron_door.close", "block.anvil.land", "block.copper_trapdoor.close",
                "block.copper_trapdoor.close", "item.armor.equip_netherite"};
        for (int i = 0; i < upwards.length; i++) {
            int at = STARLING_DRESS.lock(upwards[i]);
            boolean chest = upwards[i] == BodyPart.CHEST;
            STARLING_DRESS.beats(Beat.sound(at - 9, upwards[i], "entity.breeze.shoot", 0.3F, 1.2F + i * 0.05F),
                    Beat.hit(at, upwards[i], sounds[i], 0.8F * (float) Math.pow(2, i / 12.0), chest ? 14 : 8, chest ? 0.8F : 0.3F),
                    Beat.sound(at, upwards[i], "block.note_block.chime", 0.35F, (float) Math.pow(2, (i - 6) / 12.0)));
        }
        STARLING_DRESS.beats(Beat.sound(88, BodyPart.CHEST, "block.beacon.activate", 0.6F, 1.6F),
                Beat.hit(LANDS, null, "block.heavy_core.place", 0.8F, 14, 1.2F),
                Beat.puff(LANDS, null, "entity.wind_charge.wind_burst", 0.35F, 0.8F, "cloud", 18));

        STARLING_LEAVE.locks(2, 12, 10, 14, 6, 4, 16, 18);
        STARLING_LEAVE.beats(
                Beat.sound(0, BodyPart.CHEST, "block.beacon.deactivate", 0.6F, 1.6F),
                Beat.sound(2, BodyPart.HEAD, "block.copper_door.open", 0.8F, 1.3F),
                Beat.sound(6, BodyPart.LEFT_ARM, "block.copper_trapdoor.open", 0.8F, 1.1F),
                Beat.hit(12, BodyPart.CHEST, "block.iron_door.open", 1.0F, 6, 0.3F),
                Beat.sound(18, BodyPart.RIGHT_LEG, "entity.breeze.shoot", 0.6F, 0.9F));

        symbioteOn(SYMBIOTE_MANIFEST, 0);

        SYMBIOTE_FIRST_BOND.beats(
                Beat.sound(0, null, "block.glass.hit", 1F, 0.6F),
                Beat.sound(4, null, "entity.warden.tendril_clicks", 1F, 1.4F),
                Beat.puff(10, BodyPart.CHEST, "entity.slime.squish", 1F, 0.5F, "sculk_charge_pop", 14),
                Beat.sound(12, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 1.1F),
                Beat.sound(17, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 1.15F),
                Beat.sound(22, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 1.2F),
                Beat.sound(27, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 1.25F));
        symbioteOn(SYMBIOTE_FIRST_BOND, 30);

        SYMBIOTE_RETRACT.locks(4, 4, 4, 4, 4, 4, 4, 4);
        SYMBIOTE_RETRACT.beats(
                Beat.sound(0, BodyPart.HEAD, "entity.warden.tendril_clicks", 0.7F, 0.8F),
                Beat.sound(6, BodyPart.CHEST, "entity.slime.squish", 0.8F, 0.5F),
                Beat.puff(16, BodyPart.BACK, "block.sculk.spread", 0.8F, 0.8F, "sculk_soul", 3));

        surgery();
        // Under these lies a rustle that the mod makes itself, see SwarmSound.
        SILT_DEPLOY.locks(34, 14, 17, 20, 27, 27, 32, 32);
        SILT_DEPLOY.beats(
                Beat.sound(0, BodyPart.CHEST, "block.beacon.power_select", 0.6F, 1.4F),
                Beat.sound(1, BodyPart.CHEST, "entity.breeze.inhale", 0.35F, 1.5F),
                Beat.sound(14, BodyPart.CHEST, "block.amethyst_block.resonate", 0.5F, 0.7F),
                Beat.sound(27, BodyPart.RIGHT_ARM, "block.amethyst_block.chime", 0.4F, 0.9F),
                Beat.sound(32, BodyPart.LEFT_LEG, "block.amethyst_block.chime", 0.4F, 0.7F),
                Beat.sound(34, BodyPart.HEAD, "block.heavy_core.place", 0.5F, 1.5F),
                Beat.sound(36, BodyPart.CHEST, "block.beacon.activate", 0.45F, 1.9F));
        SILT_RETRACT.locks(5, 15, 13, 10, 6, 6, 5, 5);
        SILT_RETRACT.beats(
                Beat.sound(0, BodyPart.CHEST, "block.beacon.deactivate", 0.4F, 1.9F),
                Beat.sound(3, BodyPart.HEAD, "block.amethyst_block.chime", 0.4F, 1.2F),
                Beat.sound(18, BodyPart.CHEST, "block.beacon.power_select", 0.5F, 0.9F));

        fused();
        joined();

        REFUSE_SUIT.beats(
                Beat.sound(0, null, "block.piston.extend", 0.7F, 0.8F),
                Beat.puff(20, BodyPart.LEFT_LEG, "entity.slime.squish", 1F, 0.7F, "sculk_charge_pop", 8),
                Beat.hit(24, BodyPart.LEFT_LEG, "entity.player.attack.strong", 0.7F, 10, 1F),
                Beat.sound(25, null, "block.iron_door.close", 0.8F, 0.6F));
        REFUSE_SYMBIOTE.beats(
                Beat.sound(0, null, "entity.warden.tendril_clicks", 1F, 1.6F),
                Beat.sound(4, null, "entity.slime.squish", 0.6F, 1.4F));
        SEVERANCE.beats(
                Beat.sound(0, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.8F),
                Beat.sound(20, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.75F),
                Beat.sound(40, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.7F),
                Beat.puff(60, BodyPart.CHEST, "entity.slime.squish", 1F, 0.5F, "sculk_soul", 6),
                Beat.puff(80, null, "block.sculk_shrieker.shriek", 0.3F, 0.6F, "sculk_soul", 4));
    }

    /** Quiet work: fans, a rustle that rises with the shell, then a breath in and two deep beats. Nothing in it hurts. */
    private static void surgery() {
        for (int i = 0; i < 4; i++) {
            IMPLANT.beats(Beat.sound(6 + i * 7, null, "block.copper_bulb.turn_on", 0.8F, 1.1F + i * 0.1F), Beat.sound(8 + i * 7, null, "entity.breeze.jump", 0.2F, 1.7F),
                    Beat.sound(SUNK + 28 + i * 3, null, "block.copper_bulb.turn_off", 0.7F, 1.3F - i * 0.1F));
            EXTRACT.beats(Beat.sound(2 + i * 3, null, "block.copper_bulb.turn_on", 0.8F, 1.1F + i * 0.1F), Beat.sound(PACKED + 22 + i * 2, null, "block.copper_bulb.turn_off", 0.7F, 1.3F - i * 0.1F));
        }
        IMPLANT.beats(Beat.sound(10, null, "block.piston.extend", 0.4F, 1.4F), Beat.sound(SHUT - 8, null, "block.copper_trapdoor.close", 0.8F, 1.2F));
        for (int at = SHUT; at < SHELL - 12; at += 6) IMPLANT.beats(Beat.sound(at, null, "block.amethyst_block.step", 0.55F, 0.6F + 0.7F * (at - SHUT) / (SHELL - SHUT)));
        for (int at = SHUT; at < SHELL; at += 60) IMPLANT.beats(Beat.sound(at, null, "block.beacon.ambient", 0.5F, 1.2F + 0.2F * (at - SHUT) / 60F));
        IMPLANT.beats(Beat.sound(SHELL - 6, null, "block.amethyst_block.resonate", 0.9F, 0.8F), Beat.sound(SHELL + 6, BodyPart.CHEST, "entity.breeze.inhale", 0.7F, 0.6F),
                Beat.sound(SUNK - 12, BodyPart.CHEST, "block.respawn_anchor.deplete", 0.5F, 0.7F), Beat.sound(SUNK + 7, BodyPart.CHEST, "block.beacon.power_select", 0.7F, 0.5F),
                Beat.sound(SUNK + 8, null, "block.copper_trapdoor.open", 0.7F, 1.1F), Beat.sound(SUNK + 21, BodyPart.CHEST, "block.beacon.power_select", 0.8F, 0.6F));

        EXTRACT.beats(Beat.sound(4, null, "block.piston.extend", 0.4F, 1.4F), Beat.sound(OPENS - 6, null, "block.copper_trapdoor.close", 0.8F, 1.2F),
                Beat.sound(OPENS - 4, BodyPart.CHEST, "block.beacon.power_select", 0.7F, 0.5F), Beat.sound(OUT, null, "entity.breeze.inhale", 0.6F, 0.8F),
                Beat.sound(PACKED - 4, null, "block.amethyst_block.resonate", 0.9F, 0.9F), Beat.sound(PACKED + 6, null, "block.copper_trapdoor.open", 0.7F, 1.1F));
        for (int at = OPENS; at < PACKED - 8; at += 6) EXTRACT.beats(Beat.sound(at, null, "block.amethyst_block.step", 0.55F, 1.3F - 0.7F * (at - OPENS) / (PACKED - OPENS)));
    }

    /** The ticks of SCULTECH_DEPLOY at which the seam starts to close over the body, and at which both halves are one. */
    public static final int MEET = 40, FUSED = 46;

    /** Left wet and growing, right short clicks, from the feet up. At the end one deep tone of both. */
    private static void fused() {
        SCULTECH_DEPLOY.locks(FUSED, 26, 28, 18, 36, 36, 12, 12);
        SCULTECH_DEPLOY.beats(Beat.sound(0, BodyPart.LEFT_LEG, "block.sculk.spread", 0.8F, 0.7F), Beat.sound(0, BodyPart.RIGHT_LEG, "block.copper_bulb.turn_on", 0.6F, 0.9F));
        BodyPart[] left = {BodyPart.LEFT_LEG, BodyPart.LEFT_LEG, BodyPart.PELVIS, BodyPart.CHEST, BodyPart.LEFT_ARM, BodyPart.LEFT_ARM}, right = {BodyPart.RIGHT_LEG, BodyPart.RIGHT_LEG, BodyPart.PELVIS, BodyPart.CHEST, BodyPart.RIGHT_ARM, BodyPart.RIGHT_ARM};
        String[] wet = {"entity.slime.squish", "entity.warden.tendril_clicks", "block.slime_block.place", "block.sculk.spread", "entity.slime.squish", "entity.warden.tendril_clicks"},
                metal = {"block.copper_trapdoor.close", "block.copper_trapdoor.close", "block.chain.place", "item.armor.equip_netherite", "block.copper_trapdoor.close", "block.copper_trapdoor.close"};
        int[] at = {6, 12, 18, 26, 31, 36};
        for (int i = 0; i < at.length; i++) {
            float up = (float) Math.pow(2, i / 12.0);
            SCULTECH_DEPLOY.beats(Beat.sound(at[i] - 2, left[i], wet[i], 0.55F, 0.6F * up), Beat.hit(at[i], right[i], metal[i], 0.9F * up, 3, 0F));
        }
        SCULTECH_DEPLOY.beats(Beat.sound(MEET, BodyPart.HEAD, "entity.breeze.inhale", 0.4F, 0.8F),
                Beat.sound(FUSED, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.6F), Beat.sound(FUSED, BodyPart.CHEST, "block.respawn_anchor.set_spawn", 0.5F, 0.6F),
                Beat.hit(FUSED, BodyPart.CHEST, "block.heavy_core.place", 0.6F, 10, 0.5F), Beat.puff(FUSED, BodyPart.CHEST, "block.beacon.activate", 0.5F, 0.8F, "sculk_charge_pop", 10));

        SCULTECH_RETRACT.locks(3, 12, 11, 16, 7, 7, 19, 19);
        SCULTECH_RETRACT.beats(Beat.sound(0, BodyPart.CHEST, "block.beacon.deactivate", 0.5F, 0.8F), Beat.sound(0, BodyPart.CHEST, "entity.warden.heartbeat", 0.8F, 0.8F));
        int[] off = {5, 10, 16, 21};
        BodyPart[] leftOff = {BodyPart.LEFT_ARM, BodyPart.CHEST, BodyPart.PELVIS, BodyPart.LEFT_LEG}, rightOff = {BodyPart.RIGHT_ARM, BodyPart.CHEST, BodyPart.PELVIS, BodyPart.RIGHT_LEG};
        for (int i = 0; i < off.length; i++) {
            float down = (float) Math.pow(2, -i / 12.0);
            SCULTECH_RETRACT.beats(Beat.sound(off[i], leftOff[i], i % 2 == 0 ? "entity.slime.squish" : "entity.warden.tendril_clicks", 0.5F, 0.7F * down),
                    Beat.sound(off[i], rightOff[i], "block.copper_trapdoor.open", 0.6F, 1.1F * down));
        }
        SCULTECH_RETRACT.beats(Beat.sound(24, null, "block.sculk.spread", 0.5F, 0.6F));
    }

    /** SCULTECH_JOIN: both halves meet around the player, begin to sink in, and are gone. SCULTECH_PART: they come out, are whole, and have parted. */
    public static final int SHUTS = 46, SINKS_IN = 54, INSIDE = 76, COMES = 30, STANDS = 84, PARTED = 130;

    private static void joined() {
        SCULTECH_JOIN.beats(Beat.sound(0, null, "block.piston.extend", 0.5F, 0.8F), Beat.sound(4, null, "entity.warden.tendril_clicks", 0.7F, 0.8F), Beat.sound(26, null, "entity.breeze.inhale", 0.6F, 0.7F),
                Beat.hit(SHUTS, BodyPart.CHEST, "block.heavy_core.place", 0.7F, 10, 0.8F), Beat.sound(SHUTS, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.6F), Beat.sound(SHUTS, BodyPart.CHEST, "block.beacon.activate", 0.6F, 0.8F),
                Beat.sound(SINKS_IN, BodyPart.CHEST, "block.sculk.spread", 0.8F, 0.6F), Beat.sound(SINKS_IN + 8, BodyPart.CHEST, "block.copper_bulb.turn_off", 0.7F, 0.8F), Beat.sound(INSIDE, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.7F));
        SCULTECH_PART.beats(Beat.sound(0, null, "block.beacon.power_select", 0.6F, 0.6F), Beat.sound(COMES, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 0.7F), Beat.sound(COMES, BodyPart.CHEST, "block.sculk.spread", 0.8F, 0.7F),
                Beat.sound(COMES + 20, BodyPart.CHEST, "block.copper_bulb.turn_on", 0.7F, 0.8F), Beat.sound(STANDS, BodyPart.CHEST, "block.beacon.activate", 0.6F, 0.8F), Beat.sound(STANDS + 10, null, "entity.warden.tendril_clicks", 0.8F, 0.7F),
                Beat.hit(STANDS + 12, null, "block.iron_door.open", 0.6F, 8, 0.4F), Beat.sound(PARTED, null, "block.piston.contract", 0.6F, 0.7F));
        for (int at = COMES + 15; at < STANDS; at += 15) SCULTECH_PART.beats(Beat.sound(at, BodyPart.CHEST, "entity.slime.squish", 0.5F, 0.7F));
    }

    private static void symbioteOn(SceneType scene, int at) {
        scene.locks(at + 44, at + 14, at + 22, at + 22, at + 26, at + 28, at + 32, at + 34);
        for (int i = 0; i < 4; i++) {
            scene.beats(Beat.sound(at + i * 12, BodyPart.CHEST, "entity.warden.heartbeat", 1F, 1F + i * 0.05F));
        }
        scene.beats(
                Beat.sound(at + 6, BodyPart.CHEST, "block.slime_block.place", 0.9F, 0.5F),
                Beat.sound(at + 14, BodyPart.BACK, "entity.warden.tendril_clicks", 0.8F, 1.1F),
                Beat.sound(at + 18, BodyPart.LEFT_ARM, "entity.slime.squish", 0.8F, 0.6F),
                Beat.puff(at + 32, null, "block.sculk.spread", 0.9F, 0.8F, "sculk_charge_pop", 12),
                Beat.sound(at + 44, BodyPart.HEAD, "entity.warden.tendril_clicks", 1F, 0.7F),
                Beat.puff(at + 48, BodyPart.CHEST, "block.sculk_shrieker.shriek", 0.35F, 0.7F, "sculk_soul", 6));
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
