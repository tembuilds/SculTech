package dev.scultech.client.ability;

import net.minecraft.network.chat.Component;
import dev.scultech.form.SuitModule;
import dev.scultech.ability.Sculk;
import dev.scultech.ability.SuitAbility;
import static dev.scultech.ability.Abilities.*;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Show;
import dev.scultech.ability.AbilityPayloads.Use;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.Aim;
import dev.scultech.ability.DustForm;
import dev.scultech.client.flight.FlightControl;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.form.FlightMode;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Upgrade;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Client half of the abilities. What the player does is shown and felt in the same tick; the server is told, and decides what it costs and whom it hurts.
 * Movement happens here and nowhere else, because a player's own game decides where they are.
 */
@EventBusSubscriber(modid = SculTech.MODID, value = Dist.CLIENT)
public final class AbilityClient {
    public enum Key { STRIKE, MOVE, BOTH }


    /** Ticks held, -1 = not charging. */
    private static int lance = -1, leap = -1, blast = -1;
    private static int dashLeft;
    private static Vec3 dashDir = Vec3.ZERO;
    /** The tendril is out and pulls the player. */
    private static boolean reeling;
    private static int reelTicks;
    /** What the tendril made of the speed in the last tick. */
    private static Vec3 pulled = Vec3.ZERO;
    /** Ticks after which a SculTech suit gives up, held up by something on the way. */
    private static final int LONGEST = 80;
    private static int cling;
    /** Ticks since the player last stood on something. */
    private static int airborne;
    /** Leaps in mid-air since then. */
    private static int jets;


    public static void register(IEventBus modBus) {
        DustForm.foresee(player -> Drive.dusted() && player == Minecraft.getInstance().player);
        modBus.addListener(AbilityPoses::register);
        modBus.addListener(AbilityPoses::layers);
        MirrorRenderer.register(modBus);
    }

    /** Sneak and strike belong to the Ore Scanner and the Swarm, for whoever has one of them. */
    private static boolean sends(LocalPlayer player) {
        return available(player, SCAN) || available(player, SWARM);
    }

    /** The server found ores. With a Swarm nobody knew before that it would look for them. */
    static void scanned() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && available(player, SWARM)) AbilityEffects.sound(player.position(), SoundEvents.BEACON_POWER_SELECT, 0.4F, 1.8F);
    }

    /** The strike or move key went down or up. Called once per change, in the client tick, only while no screen is open. Up is also sent when a screen opens. */
    public static void key(Key key, boolean down, boolean sneaking) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        boolean scans = key == Key.STRIKE && sneaking && sends(player) && FlightControl.mode(player) == FlightMode.NONE;
        if (TwinArms.takes(player, key, down) && !(down && scans)) {
            TwinArms.key(player, key, down);
            return;
        }
        boolean tech = ModAttachments.form(player).worn().filter(FormType::isTech).isPresent();
        if (!down) {
            boolean interrupted = minecraft.gui.screen() != null;
            if (key == Key.STRIKE && lance >= 0) fire(player, interrupted);
            if (key == Key.MOVE && leap >= 0) jump(player, interrupted);
            if (key == Key.MOVE && reeling) release(player);
            if (key == Key.STRIKE) GrappleControl.release(player, interrupted);
            if (key == Key.STRIKE) CutterBeam.release(player);
            else FlightControl.release(player);
        } else if (ModAttachments.form(player).worn().isEmpty()) {
            return;
        } else if (Drive.on()) {
            if (Drive.dusted() && key == Key.MOVE) reform(player);
            else refuse(player);
        } else if (ModAttachments.form(player).flies() && !(key == Key.MOVE && sneaking) && !(sneaking && sends(player) && FlightControl.mode(player) == FlightMode.NONE)) {
            // In flight the sneak key only means down, so R always fires there.
            if (key == Key.STRIKE) Shielding.lower(player);
            if (!(key == Key.STRIKE ? CutterBeam.press(player) : FlightControl.press(player))) refuse(player);
        } else if (key == Key.STRIKE && sneaking && sends(player)) {
            // Which of the two it is, only the server knows: that depends on who is near.
            if (usable(player, SCAN, ModConfig.SYNCED.scannerCost.get()) || usable(player, SWARM, ModConfig.SYNCED.swarmCost.get())) {
                send(player, Wish.SPECIAL, 0);
                if (!available(player, SWARM)) AbilityEffects.sound(player.position(), SoundEvents.BEACON_POWER_SELECT, 0.4F, 1.8F);
            } else refuse(player);
        } else if (key == Key.STRIKE && available(player, JAB)) {
            GrappleControl.press(player, sneaking);
        } else if (key == Key.STRIKE && sneaking && (usable(player, SHADE, 0) || usable(player, HUSH, 0) || usable(player, BEHEMOTH, callCost()) || usable(player, DEVOUR, LASH_COST) && prey(player, player.getYRot(), player.getXRot()) != null)) {
            send(player, Wish.SPECIAL, 0); // otherwise it is an ordinary strike
        } else if (key == Key.STRIKE) {
            if (tech) {
                // A key pressed during the last moments of the cooldown counts: the charge just begins earlier.
                if (!available(player, ARC_LANCE) || !affordable(player, LANCE_COST)) {
                    refuse(player);
                } else {
                    lance = 0;
                    send(player, Wish.CHARGE_LANCE, 0);
                    show(player, Kind.CHARGE_LANCE, Vec3.ZERO, 0);
                }
            } else if (usable(player, LASH, LASH_COST)) {
                send(player, Wish.STRIKE, 0);
                show(player, Kind.LASH, new Vec3(player.getYRot(), player.getXRot(), 0), 0);
            } else if (usable(player, POUNCE, POUNCE_COST) && !player.isPassenger()) {
                pounce(player);
            } else if (blast >= 0) {
                return; // it is on its way
            } else if (usable(player, BLAST, blastCost(player))) {
                blast = 0;
                send(player, Wish.CHARGE_BLAST, 0);
                show(player, Kind.CHARGE_BLAST, Vec3.ZERO, blastCharge(player));
            } else if (usable(player, CALL, callCost())) {
                send(player, Wish.STRIKE, 0); // whether there is room for another one, only the server knows
            } else {
                refuse(player);
            }
        } else if (sneaking && tech) {
            card(player);
        } else if (sneaking) {
            if (usable(player, ECHO, ECHO_COST)) {
                send(player, Wish.ECHO, 0);
                show(player, Kind.ECHO, player.position(), 0);
            } else refuse(player);
        } else if (tech) {
            if (!canLeap(player) || player.isPassenger()) {
                refuse(player);
            } else {
                leap = 0;
                send(player, Wish.CHARGE_LEAP, 0);
                show(player, Kind.CHARGE_LEAP, Vec3.ZERO, 0);
            }
        } else if (usable(player, TENDRIL, TENDRIL_COST) && !player.isPassenger()) {
            throwTendril(player);
        } else {
            refuse(player);
        }
    }

    /** 0..1 while a key is held to charge something (lance: R, leap: Z), else 0. For the HUD. */
    public static float charge(Key key) {
        if (TwinArms.charge(key) > 0F) return TwinArms.charge(key);
        if (key == Key.STRIKE && GrappleControl.charge() > 0F) return GrappleControl.charge();
        if (key == Key.STRIKE && blast >= 0) return Math.min(1F, blast / (float) blastCharge(Minecraft.getInstance().player));
        int held = key == Key.STRIKE ? lance : leap;
        return held < 0 ? 0F : Math.min(1F, held / (float) (key == Key.STRIKE ? CHARGE_TICKS : LEAP_TICKS));
    }

    // ---- one-off things ----

    private static void card(LocalPlayer player) {
        SuitModule card = SuitModule.ability(player);
        if (card == null) player.sendOverlayMessage(Component.translatable("message.scultech.ability_locked"));
        if (card == null || !usable(player, card.getSerializedName(), SuitAbility.cost(card)) || SuitAbility.moves(card) && player.isPassenger()) {
            refuse(player);
            return;
        }
        send(player, Wish.CARD, 0);
        if (ModAttachments.vitals(player).nanobots() < SuitAbility.reserve(card)) return; // the server says so
        switch (card) {
            case GROUND_SLAM -> {
                if (airborne > 3) Drive.start(player, card);
            }
            case SONIC_BURST -> {
                show(player, Kind.SONIC, player.getLookAngle(), SuitAbility.burstTicks());
                Drive.start(player, card);
                SceneCamera.kick(1.8F);
            }
            case DUST_FORM -> {
                CutterBeam.release(player);
                Shielding.lower(player);
                show(player, Kind.DUST, Vec3.ZERO, DustForm.ticks());
                Drive.start(player, card);
            }
            default -> {}
        }
    }

    private static void reform(LocalPlayer player) {
        if (Drive.leave()) send(player, Wish.CARD, 0);
    }

    private static void fire(LocalPlayer player, boolean interrupted) {
        int held = lance;
        lance = -1;
        show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
        if (interrupted || !usable(player, ARC_LANCE, LANCE_COST)) {
            send(player, Wish.CANCEL, 0);
            return;
        }
        send(player, Wish.LANCE, held);
        boolean charged = held >= CHARGE_TICKS && affordable(player, CHARGED_COST);
        Aim.Line line = Aim.line(player, player.getLookAngle(), lanceRange(), 0.3);
        Vec3 end = line.to();
        boolean met = line.side() != null;
        if (!charged) {
            for (LivingEntity target : line.met()) {
                if (!Aim.hurtable(player, target)) continue;
                end = Aim.entry(target, line.from(), line.to(), 0.3);
                met = true;
                break;
            }
        }
        show(player, Kind.LANCE, end, Show.shot(charged, met));
        SceneCamera.kick(charged ? 2.2F : 0.7F);
        if (charged) player.push(player.getLookAngle().multiply(-0.35, player.onGround() ? 0 : -0.35, -0.35));
    }

    /** By itself, as soon as the breath is drawn. */
    static void howl(LocalPlayer player) {
        blast = -1;
        show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
        if (!usable(player, BLAST, blastCost(player))) {
            send(player, Wish.CANCEL, 0);
            return;
        }
        send(player, Wish.BLAST, 0);
        Aim.Line line = Aim.line(player, player.getLookAngle(), blastRange(player), 0);
        show(player, Kind.BLAST, line.to(), line.side() == null ? 0 : Show.MET);
        SceneCamera.kick(1.8F);
        player.push(player.getLookAngle().multiply(-0.25, player.onGround() ? 0 : -0.25, -0.25));
    }

    private static void jump(LocalPlayer player, boolean interrupted) {
        int held = Math.clamp(leap, 1, LEAP_TICKS);
        leap = -1;
        show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
        if (interrupted || !canLeap(player)) {
            send(player, Wish.CANCEL, 0);
            return;
        }
        if (airborne > 3) jets++;
        send(player, Wish.LEAP, held);
        player.setDeltaMovement(Aim.leap(player.getYRot(), held));
        player.setOnGround(false); // otherwise the ground slows the first tick
        airborne = 10;
        show(player, Kind.LEAP, Vec3.ZERO, held);
        SceneCamera.kick(0.8F);
    }

    /** From the ground once it has cooled down, in mid-air as long as there are jets left. */
    private static boolean canLeap(LocalPlayer player) {
        if (SuitAbility.rooted(player)) return false;
        return airborne <= 3 ? usable(player, SERVO_LEAP, LEAP_COST) : jets < jets(player) && available(player, SERVO_LEAP) && affordable(player, LEAP_COST);
    }

    private static void pounce(LocalPlayer player) {
        if (reeling) release(player);
        Vec3 look = player.getLookAngle();
        if (player.onGround() && look.y < 0.12) look = new Vec3(look.x, 0.12, look.z).normalize(); // skim over the ground, not into it
        dashDir = look;
        dashLeft = pounceTicks(player);
        send(player, Wish.STRIKE, 0);
        show(player, Kind.POUNCE, look, 0);
        SceneCamera.kick(0.5F);
    }

    static void throwTendril(LocalPlayer player) {
        Aim.Line line = Aim.line(player, player.getLookAngle(), tendrilRange(player), 0.3);
        LivingEntity target = line.met().isEmpty() ? null : line.met().getFirst();
        Direction face = target == null && line.side() != null ? line.side().getDirection() : null;
        Vec3 grip = target == null ? line.to() : target.getBoundingBox().getCenter();
        AbilityEffects.throwRope(player, grip, target == null ? -1 : target.getId(), face, target == null && face == null);
        if (target == null && face == null) return; // costs nothing, the server need not know
        send(player, Wish.TENDRIL, target == null ? -1 : target.getId());
        reeling = target == null || target.getMaxHealth() > yankHealth(player);
        pulled = player.getDeltaMovement();
        reelTicks = 0;
        dashLeft = 0;
    }

    static void release(LocalPlayer player) {
        reeling = false;
        send(player, Wish.RELEASE, 0);
        show(player, Kind.TENDRIL_END, Vec3.ZERO, 0);
    }

    /** The server ended or refused it. */
    static void tendrilEnded() {
        reeling = false;
    }

    /** The server saw the dash hit something. */
    static void dashHit() {
        dashLeft = Math.min(dashLeft, 1);
    }

    /** The sculk arm has nothing to give. */
    static void click(LocalPlayer player) {
        AbilityEffects.sound(player.position(), SoundEvents.SCULK_CLICKING, 0.35F, 0.6F);
    }

    public static boolean reeling() {
        return reeling;
    }

    static void refuse(LocalPlayer player) {
        boolean tech = ModAttachments.form(player).worn().filter(FormType::isTech).isPresent();
        AbilityEffects.sound(player.position(), tech ? SoundEvents.DISPENSER_FAIL : SoundEvents.SCULK_CLICKING, 0.35F, tech ? 1.5F : 0.6F);
    }

    // ---- every tick ----

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.isPaused()) return;
        if (lance >= 0 && !available(player, ARC_LANCE) || leap >= 0 && !available(player, SERVO_LEAP)) {
            lance = leap = -1;
            send(player, Wish.CANCEL, 0);
            show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
        }
        if (lance >= 0) lance++;
        if (leap >= 0) leap++;
        if (blast >= 0) {
            if (!available(player, BLAST) || minecraft.gui.screen() != null) {
                blast = -1;
                send(player, Wish.CANCEL, 0);
                show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
            } else if (++blast >= blastCharge(player)) howl(player);
        }
        TwinArms.tick(player);
        GrappleControl.tick(player);
        NightVision.tick(player);
    }

    @SubscribeEvent
    static void move(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        airborne = player.onGround() ? 0 : airborne + 1;
        if (airborne == 0) jets = 0;
        GrappleControl.listen(player);
        if (Drive.tick(player)) return;
        if (player.isPassenger() || player.getAbilities().flying && !(reeling && Sculk.worn(player)) || !player.isAlive()) {
            dashLeft = 0;
            if (reeling) release(player);
            cling(player, 0);
            GrappleControl.stop(player);
            return;
        }
        if (reeling) {
            GrappleControl.stop(player);
            reel(player);
        } else if (dashLeft > 0) dash(player);
        else if (!GrappleControl.move(player)) {
            climb(player);
            glide(player);
        }
    }

    private static void glide(LocalPlayer player) {
        double fall = ModConfig.SYNCED.glide.get() / 20;
        Vec3 speed = player.getDeltaMovement();
        if (speed.y >= -fall || !player.input.keyPresses.jump() || !Upgrade.GLIDE.in(player) || !available(player, POUNCE)) return;
        if (player.onGround() || player.isInWater() || player.isInLava() || player.isFallFlying()) return;
        player.setDeltaMovement(speed.x, -fall, speed.z);
    }

    private static void dash(LocalPlayer player) {
        dashLeft--;
        Vec3 step = dashDir.scale(POUNCE_SPEED);
        LivingEntity target = Aim.bump(player, player.position(), player.position().add(step), 0.1);
        if (target != null) {
            // Close the gap exactly, then stay there.
            double gap = Math.max(0, player.getBoundingBox().getCenter().distanceTo(target.getBoundingBox().getCenter()) - (target.getBbWidth() + player.getBbWidth()) / 2 - 0.15);
            player.setDeltaMovement(dashDir.scale(Math.min(POUNCE_SPEED, gap)));
            if (gap < 0.3) {
                player.setDeltaMovement(dashDir.x * 0.05, 0.12, dashDir.z * 0.05);
                dashLeft = 0;
            }
        } else if (dashLeft == 0) {
            player.setDeltaMovement(step.scale(0.22));
        } else {
            player.setDeltaMovement(step.add(0, 0.06, 0));
        }
        player.setOnGround(false);
    }

    /** Towards the grip: quick to speed up, sideways momentum stays and fades, so the way there is a curve. */
    private static void reel(LocalPlayer player) {
        Acting.Rope rope = AbilityEffects.acting(player.getId()).rope;
        if (rope == null || rope.end >= 0 || !available(player, TENDRIL)) {
            release(player);
            return;
        }
        if (++reelTicks <= Math.ceil(rope.length / TENDRIL_SPEED)) return; // still flying out
        Vec3 to = rope.lastGrip.subtract(player.getBoundingBox().getCenter());
        double distance = to.length();
        Vec3 dir = to.scale(1 / Math.max(distance, 0.01)), speed = player.getAbilities().flying && reelTicks > 1 ? pulled : player.getDeltaMovement(); // flying, the game brakes it
        if (Sculk.worn(player) && (rope.target < 0 && distance < 1.5 || reelTicks > LONGEST)) { // there: no key is held, so it lets go by itself
            player.setDeltaMovement(speed.scale(0.3));
            release(player);
            return;
        }
        if (rope.target < 0 && distance < 1.5) { // there: hang on it
            player.setDeltaMovement(speed.scale(0.55).add(dir.scale((distance - 1.0) * 0.2)).add(0, 0.05, 0));
        } else {
            double along = speed.dot(dir);
            Vec3 sideways = speed.subtract(dir.scale(along));
            double wanted = Math.min(REEL_SPEED, 0.3 + distance * 0.25);
            along = Math.min(wanted, Math.max(along, 0.15) + 0.26);
            player.setDeltaMovement(dir.scale(along).add(sideways.scale(0.88)));
        }
        pulled = player.getDeltaMovement();
        if (rope.target >= 0) {
            LivingEntity target = player.level().getEntity(rope.target) instanceof LivingEntity living ? living : null;
            if (target == null || target.getBoundingBox().inflate(0.9).intersects(player.getBoundingBox())) {
                player.setDeltaMovement(player.getDeltaMovement().scale(0.25));
                release(player);
            }
        }
        player.setOnGround(false);
    }

    private static void climb(LocalPlayer player) {
        boolean can = available(player, POUNCE) && affordable(player, CLING_COST) && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && Aim.atWall(player);
        Vec3 speed = player.getDeltaMovement();
        if (can && player.input.keyPresses.shift() && !player.onGround()) {
            player.setDeltaMovement(0, 0, 0);
            cling(player, 2);
        } else if (can && player.horizontalCollision && player.input.getMoveVector().lengthSquared() > 0.01F) {
            player.setDeltaMovement(speed.x, CLIMB_SPEED, speed.z);
            cling(player, 1);
        } else {
            cling(player, 0);
        }
    }

    private static void cling(LocalPlayer player, int how) {
        if (how == cling) return;
        cling = how;
        send(player, Wish.CLING, how);
        show(player, Kind.CLING, Vec3.ZERO, how);
    }

    static void send(LocalPlayer player, Wish wish, int number) {
        ClientPacketDistributor.sendToServer(new Use(wish, player.getYRot(), player.getXRot(), number));
    }

    static void show(LocalPlayer player, Kind kind, Vec3 at, int number) {
        AbilityEffects.show(new Show(player.getId(), kind, at, number));
    }

    @SubscribeEvent
    static void leave(ClientPlayerNetworkEvent.LoggingOut event) {
        CutterBeam.reset(); // in another dimension the key comes up by itself, and the server has to hear of that
        reset();
    }

    @SubscribeEvent
    static void respawn(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    private static void reset() {
        lance = leap = blast = -1;
        dashLeft = cling = 0;
        Drive.stop();
        reeling = false;
        NightVision.reset();
        TwinArms.reset();
        GrappleControl.reset();
        AbilityEffects.clear();
    }

    private AbilityClient() {}
}
