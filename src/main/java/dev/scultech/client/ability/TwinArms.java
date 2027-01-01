package dev.scultech.client.ability;

import static dev.scultech.ability.Abilities.*;
import static dev.scultech.client.ability.AbilityClient.refuse;
import static dev.scultech.client.ability.AbilityClient.send;
import static dev.scultech.client.ability.AbilityClient.show;

import dev.scultech.ability.AbilityPayloads.Kind;
import dev.scultech.ability.AbilityPayloads.Wish;
import dev.scultech.ability.Fusion;
import dev.scultech.ability.Sculk;
import dev.scultech.ability.SuitAbility;
import dev.scultech.client.ability.AbilityClient.Key;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** The two keys of a SculTech suit: strike is the tech arm, move the sculk arm, both at once are fusion. A tap is the small thing, holding the big one. */
final class TwinArms {
    /** Ticks after which holding the sculk arm is no tap by accident any more, and the blast begins to charge. */
    private static final int LATE = 4;

    private static boolean strike, move, breathing;
    /** Fusion is over, but not both keys are up yet: until then neither does anything. */
    private static boolean spent;
    /** Ticks the sculk arm alone was held, and both were, -1 = not. */
    private static int held = -1, fuse = -1;

    private TwinArms() {}

    static boolean takes(LocalPlayer player, Key key, boolean down) {
        return down ? Sculk.worn(player) : key == Key.STRIKE ? strike : move;
    }

    static void key(LocalPlayer player, Key key, boolean down) {
        if (key == Key.STRIKE) strike = down;
        else move = down;
        if (down && !spent) press(player, key);
        if (!down) release(player, key, Minecraft.getInstance().gui.screen() != null);
        if (!strike && !move) spent = false;
    }

    private static void press(LocalPlayer player, Key key) {
        if (SuitAbility.rooted(player)) { // in the middle of a Confluence
            spent = true;
        } else if (strike && move) {
            CutterBeam.release(player);
            held = -1;
            breathing = false;
            if (!available(player, CROSSFIRE)) {
                end(player);
                refuse(player);
                return;
            }
            fuse = 0;
            send(player, Wish.CHARGE_FUSION, 0);
            show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
            show(player, Kind.CHARGE_FUSION, Vec3.ZERO, Fusion.HOLD);
        } else if (key == Key.STRIKE) {
            Shielding.lower(player);
            if (!CutterBeam.press(player)) refuse(player);
        } else if (AbilityClient.reeling()) {
            AbilityClient.release(player);
        } else {
            held = 0;
        }
    }

    private static void release(LocalPlayer player, Key key, boolean interrupted) {
        if (key == Key.STRIKE) CutterBeam.release(player);
        if (fuse >= 0) {
            boolean tapped = fuse < Fusion.TAP && !interrupted, can = tapped && Fusion.usable(player, CROSSFIRE);
            if (can) {
                fuse = -1;
                spent = true;
                show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
                send(player, Wish.CROSSFIRE, 0);
            } else {
                end(player);
                if (tapped) refuse(player);
            }
        } else if (key == Key.MOVE && held >= 0) {
            boolean full = held >= blastCharge(player), tapped = !full;
            if (interrupted || tapped || !breathing) {
                if (breathing) quiet(player);
                held = -1;
                if (interrupted || full) return;
                if (usable(player, TENDRIL, tendrilCost(player)) && !player.isPassenger()) AbilityClient.throwTendril(player);
                else AbilityClient.click(player);
            } else {
                held = -1;
                breathing = false;
                AbilityClient.howl(player);
            }
        }
    }

    /** The blast is not to be. */
    private static void quiet(LocalPlayer player) {
        breathing = false;
        send(player, Wish.CANCEL, 0);
        show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
    }

    /** Nothing comes of it, and both keys have to come up first. */
    private static void end(LocalPlayer player) {
        held = fuse = -1;
        spent = true;
        quiet(player);
    }

    static void tick(LocalPlayer player) {
        if (held < 0 && fuse < 0) return;
        if (!Sculk.worn(player)) {
            end(player);
            return;
        }
        if (held >= 0) {
            held++;
            if (breathing && !available(player, BLAST)) {
                held = -1;
                quiet(player);
            } else if (held == LATE && usable(player, BLAST, blastCost(player))) {
                breathing = true;
                send(player, Wish.CHARGE_BLAST, 0);
                show(player, Kind.CHARGE_BLAST, Vec3.ZERO, Math.max(1, blastCharge(player) - LATE));
            } else if (held == Math.max(LATE + 1, blastCharge(player)) && !breathing) {
                AbilityClient.click(player);
            }
        }
        if (fuse >= 0 && (++fuse >= Fusion.TAP && !Fusion.usable(player, CONFLUENCE) || !available(player, CROSSFIRE))) {
            end(player);
            refuse(player);
        } else if (fuse >= Fusion.HOLD) {
            fuse = -1;
            spent = true;
            show(player, Kind.CHARGE_END, Vec3.ZERO, 0);
            send(player, Wish.CONFLUENCE, 0);
        }
    }

    /** 0..1, for the HUD. */
    static float charge(Key key) {
        if (key == Key.BOTH) return fuse < 0 ? 0F : Math.clamp(fuse / (float) Fusion.HOLD, 0.01F, 1F);
        return key == Key.MOVE && breathing ? Math.min(1F, held / (float) blastCharge(Minecraft.getInstance().player)) : 0F;
    }

    static void reset() {
        strike = move = breathing = spent = false;
        held = fuse = -1;
    }
}
