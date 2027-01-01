package dev.scultech.ability;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.form.Flight;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.SuitModule;
import dev.scultech.form.Upgrade;
import dev.scultech.form.Vitals;
import dev.scultech.registry.ModAttachments;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** What the forms can do: the numbers, and whether it may be done right now. Section 11.6 of the design. Works on both sides. */
public final class Abilities {
    // Keys of Vitals.cooldowns, also read by the HUD.
    public static final String ARC_LANCE = "arc_lance", SERVO_LEAP = "servo_leap", LASH = "lash", POUNCE = "pounce", TENDRIL = "tendril", ECHO = "echo", SCAN = "scan", DEVOUR = "devour", SHADE = "shade",
            BLAST = "blast", HUSH = "hush", CALL = "call", BEHEMOTH = "behemoth", JAB = "jab", POUND = "pound", GRAB = "grab", SMASH = "smash", GRIP = "grip", CUTTER = "cutter", LAUNCH = Flight.LAUNCH,
            SWARM = "swarm", RECONSTRUCTION = "reconstruction",
            GROUND_SLAM = "ground_slam", BULWARK = "bulwark", SONIC_BURST = "sonic_burst", STASIS_PULSE = "stasis_pulse", DUST_FORM = "dust_form", MIRROR_SWARM = "mirror_swarm",
            CROSSFIRE = "crossfire", CONFLUENCE = "confluence";

    public static final int LANCE_COST = 1_500, LANCE_HEAT = 12, CHARGED_COST = 6_000, CHARGED_HEAT = 40, CHARGE_TICKS = 20;
    public static final int LEAP_COST = 2_000, LEAP_HEAT = 15, LEAP_TICKS = 15;
    public static final int LASH_COST = 20, POUNCE_COST = 25, TENDRIL_COST = 20, ECHO_COST = 40, CLING_COST = 2, CLING_EVERY = 10;

    public static final float LANCE_DAMAGE = 8F, CHARGED_DAMAGE = 16F, CHARGED_KNOCKBACK = 2F, FEAST = 2F, BEHIND = 2F;
    private static final double LASH_RANGE = 5, POUNCE_RANGE = 8, TENDRIL_RANGE = 24, ECHO_RANGE = 24, DEVOUR_RANGE = 4;
    /** Blocks per tick. */
    public static final double POUNCE_SPEED = 1.6, REEL_SPEED = 1.2, CLIMB_SPEED = 0.2, TENDRIL_SPEED = 6, ECHO_SPEED = 1.5;
    public static final int LASH_TICKS = 4;
    private static final int ECHO_TICKS = 100;
    private static final float YANK_HEALTH = 40F;

    public static final ResourceKey<DamageType> ARC_LANCE_DAMAGE = damage("arc_lance"), LASH_DAMAGE = damage("lash"), POUNCE_DAMAGE = damage("pounce"), BLAST_DAMAGE = damage("blast"), BURST_DAMAGE = damage("burst"), TENTACLE_DAMAGE = damage("tentacle"), CRUSH_DAMAGE = damage("crush"), CUTTER_DAMAGE = damage("cutter"), SHRIKE_DAMAGE = damage("shrike"), SWARM_DAMAGE = damage("swarm"), SLAM_DAMAGE = damage("slam"), SONIC_DAMAGE = damage("sonic"), DUST_DAMAGE = damage("dust"), CROSSFIRE_DAMAGE = damage("crossfire"), CONFLUENCE_DAMAGE = damage("confluence"), BARBS_DAMAGE = damage("barbs");

    static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SculTech.MODID);
    /** What a player is in the middle of. Server only, neither saved nor sent. */
    public static final Supplier<AttachmentType<Motion>> MOTION = TYPES.register("ability_motion", () -> AttachmentType.builder(Motion::new).build());

    /** Length of a cooldown in ticks, for the sweep in the HUD. */
    public static int cooldown(Player player, String id) {
        return switch (id) {
            case ARC_LANCE -> 12;
            case SERVO_LEAP, LASH -> 20;
            case POUNCE -> 30;
            case TENDRIL -> Sculk.worn(player) ? ticks(ModConfig.SYNCED.scultechTendrilCooldown.get()) : 10;
            case ECHO -> 200;
            case SCAN -> 20 * ModConfig.SYNCED.scannerCooldown.get();
            case DEVOUR -> 20;
            case SHADE -> 20 * ModConfig.SYNCED.shadeCooldown.get();
            case BLAST -> ticks(Sculk.worn(player) ? ModConfig.SYNCED.scultechBlastCooldown.get() : Math.max(0, ModConfig.SYNCED.blastCooldown.get() - (Upgrade.OPEN_THROAT.in(player) ? ModConfig.SYNCED.openThroat.get() : 0)));
            case HUSH -> 20 * ModConfig.SYNCED.hushCooldown.get();
            case CALL -> ticks(ModConfig.SYNCED.callCooldown.get());
            case BEHEMOTH -> 20 * ModConfig.SYNCED.behemothCooldown.get();
            case JAB -> ticks(ModConfig.SYNCED.strikeCooldown.get());
            case POUND -> ticks(ModConfig.SYNCED.poundCooldown.get());
            case GRAB -> ticks(ModConfig.SYNCED.grabCooldown.get());
            case SMASH -> ticks(ModConfig.SYNCED.smashCooldown.get());
            case CUTTER -> ticks(ModConfig.SYNCED.cutterVent.get());
            case LAUNCH -> Flight.LAUNCH_TICKS;
            case SWARM -> 20 * ModConfig.SYNCED.swarmCooldown.get();
            case RECONSTRUCTION -> 20 * ModConfig.SYNCED.reconstructCooldown.get();
            case GROUND_SLAM -> 20 * ModConfig.SYNCED.slamCooldown.get();
            case BULWARK -> 20 * ModConfig.SYNCED.bulwarkCooldown.get();
            case SONIC_BURST -> 20 * ModConfig.SYNCED.sonicCooldown.get();
            case STASIS_PULSE -> 20 * ModConfig.SYNCED.stasisCooldown.get();
            case DUST_FORM -> 20 * ModConfig.SYNCED.dustCooldown.get();
            case MIRROR_SWARM -> 20 * ModConfig.SYNCED.mirrorCooldown.get();
            case CROSSFIRE -> ticks(ModConfig.SYNCED.crossfireCooldown.get());
            case CONFLUENCE -> ticks(ModConfig.SYNCED.confluenceCooldown.get());
            default -> 0;
        };
    }

    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    public static int tendrilCost(Player player) {
        return Sculk.worn(player) ? ModConfig.SYNCED.scultechTendrilCost.get() : TENDRIL_COST;
    }

    public static int blastCost(Player player) {
        return Sculk.worn(player) ? ModConfig.SYNCED.scultechBlastCost.get() : ModConfig.SYNCED.blastCost.get();
    }

    public static int callCost() {
        return ModConfig.SYNCED.callCost.get();
    }

    /** Ticks from the key to the blast. */
    public static int blastCharge(Player player) {
        if (Sculk.worn(player)) return Math.max(1, ticks(ModConfig.SYNCED.scultechBlastCharge.get()));
        return Math.max(1, ticks((Upgrade.QUICK_BREATH.in(player) ? ModConfig.SYNCED.quickBreath : ModConfig.SYNCED.blastCharge).get()));
    }

    public static double blastRange(Player player) {
        if (Sculk.worn(player)) return ModConfig.SYNCED.scultechBlastRange.get() + (Upgrade.CLEAR_TONE.in(player) ? ModConfig.SYNCED.clearToneRange.get() : 0);
        return ModConfig.SYNCED.blastRange.get() + (Upgrade.LONG_CALL.in(player) ? ModConfig.SYNCED.longCall.get() : 0);
    }

    public static float blastDamage(Player player) {
        if (Sculk.worn(player)) return (float) (ModConfig.SYNCED.scultechBlastDamage.get() + (Upgrade.CLEAR_TONE.in(player) ? ModConfig.SYNCED.clearTone.get() : 0));
        int stage = ModAttachments.form(player).genome().map(g -> g.stage()).orElse(1);
        double extra = Upgrade.DEEP_VOICE.in(player) ? ModConfig.SYNCED.deepVoice.get() : 0;
        return (float) (ModConfig.SYNCED.blastDamage.get() + ModConfig.SYNCED.blastStage.get() * (stage - 1) + extra);
    }

    /** Creatures that may live at once, without the Behemoth. */
    public static int broodMost(Player player) {
        return ModConfig.SYNCED.callMost.get() + (Upgrade.BIGGER_BROOD.in(player) ? ModConfig.SYNCED.biggerBrood.get() : 0);
    }

    /** Blocks. The server's config, on both sides. */
    public static double lanceRange() {
        return ModConfig.SYNCED.repulsorRange.getAsDouble();
    }

    public static float lanceDamage(Player player, boolean charged) {
        float extra = SuitModule.FOCUS_LENS.in(player) ? ModConfig.SYNCED.focusLens.get().floatValue() : 0F;
        return charged ? CHARGED_DAMAGE + 2 * extra : LANCE_DAMAGE + extra;
    }

    /** How many leaps this player has in mid-air. */
    public static int jets(Player player) {
        return SuitModule.LEAP_JETS.in(player) ? ModConfig.SYNCED.leapJets.get() : 0;
    }

    /** Lash and pounce by stage. */
    public static float strikeDamage(Player player, String id) {
        int stage = ModAttachments.form(player).genome().map(g -> g.stage()).orElse(1);
        if (!LASH.equals(id)) return new float[] {11, 14, 17}[stage - 1];
        return new float[] {8, 10, 13}[stage - 1] + (Upgrade.HEAVY_LASH.in(player) ? ModConfig.SYNCED.heavyLash.get().floatValue() : 0F);
    }

    /** What the damage of a pounce from behind is multiplied by. */
    static float behind(Player player) {
        return Upgrade.BACKSTAB.in(player) ? ModConfig.SYNCED.backstab.get().floatValue() : BEHIND;
    }

    public static double lashRange(Player player) {
        return LASH_RANGE + (Upgrade.LONG_WHIP.in(player) ? ModConfig.SYNCED.longWhip.get() : 0);
    }

    public static double tendrilRange(Player player) {
        if (Sculk.worn(player)) return ModConfig.SYNCED.scultechTendrilRange.get();
        return TENDRIL_RANGE + (Upgrade.LONG_TENDRIL.in(player) ? ModConfig.SYNCED.longTendril.get() : 0);
    }

    /** Creatures with more health than this pull you instead. */
    public static float yankHealth(Player player) {
        if (Sculk.worn(player)) return ModConfig.SYNCED.scultechTendrilPull.get().floatValue();
        return Upgrade.STRONG_GRIP.in(player) ? ModConfig.SYNCED.strongGrip.get().floatValue() : YANK_HEALTH;
    }

    public static double echoRange(Player player) {
        return ECHO_RANGE + (Upgrade.DEEP_ECHO.in(player) ? ModConfig.SYNCED.deepEcho.get() : 0);
    }

    public static int echoTicks(Player player) {
        return Upgrade.DEEP_ECHO.in(player) ? 2 * ECHO_TICKS : ECHO_TICKS;
    }

    /** How long a pounce flies. */
    public static int pounceTicks(Player player) {
        return (int) Math.round((POUNCE_RANGE + (Upgrade.LONG_POUNCE.in(player) ? ModConfig.SYNCED.longPounce.get() : 0)) / POUNCE_SPEED);
    }

    /** Whom Devour would finish: what the player looks at, if it is weak enough and neither a player nor a boss. */
    public static @Nullable LivingEntity prey(Player player, float yaw, float pitch) {
        LivingEntity target = Aim.line(player, Aim.look(yaw, pitch), DEVOUR_RANGE, 0.3).met().stream().filter(met -> Aim.hurtable(player, met)).findFirst().orElse(null);
        if (target == null || target instanceof Player || target.is(Tags.EntityTypes.BOSSES)) return null;
        return target.getHealth() < target.getMaxHealth() * ModConfig.SYNCED.devourBelow.get() / 100 ? target : null;
    }

    private static boolean has(Player player, FormType form, String id) {
        return switch (id) {
            case SCAN -> SuitModule.ORE_SCANNER.in(player);
            case SWARM -> SuitModule.SWARM.in(player);
            case GROUND_SLAM, BULWARK, SONIC_BURST, STASIS_PULSE, DUST_FORM, MIRROR_SWARM -> SuitModule.ability(player) instanceof SuitModule card && card.getSerializedName().equals(id);
            case DEVOUR -> form == FormType.REAVER && Upgrade.DEVOUR.in(player);
            case SHADE -> form == FormType.STALKER && Upgrade.SHADE.in(player);
            case ARC_LANCE, SERVO_LEAP -> form == FormType.RIVET;
            case CUTTER -> form.flies();
            case LAUNCH -> form.flies() && ModConfig.SYNCED.flight.get();
            case LASH -> form == FormType.REAVER;
            case POUNCE -> form == FormType.STALKER;
            case BLAST -> form == FormType.HOWLER || form == FormType.SCULTECH;
            case CROSSFIRE, CONFLUENCE -> form == FormType.SCULTECH;
            case HUSH -> form == FormType.HOWLER && Upgrade.HUSH.in(player);
            case CALL -> form == FormType.BROOD;
            case BEHEMOTH -> form == FormType.BROOD && Upgrade.BEHEMOTH.in(player);
            case JAB, POUND, GRAB, SMASH, GRIP -> form == FormType.GRAPPLER;
            case TENDRIL -> (form.path == FormType.Path.SYMBIOTE || form == FormType.SCULTECH) && ModConfig.SYNCED.tendril.get();
            case ECHO -> form.path == FormType.Path.SYMBIOTE;
            default -> false;
        };
    }

    /** Worn, settled, unlocked, of the right form, and free to move. Says nothing about cost and cooldown. */
    public static boolean available(Player player, String id) {
        FormType worn = ModAttachments.form(player).worn().orElse(null);
        return worn != null && (Sculk.side(player, id) ? Sculk.ready(player) : Forms.ready(player)) && has(player, worn, id) && !player.isSleeping() && !DustForm.is(player);
    }

    public static boolean affordable(Player player, int cost) {
        FormType worn = ModAttachments.form(player).worn().orElse(null);
        if (worn == null) return false;
        double factor = (worn.isTech() ? ModConfig.SYNCED.energyCost : ModConfig.SYNCED.wornIchorCost).getAsDouble();
        return player.hasInfiniteMaterials() || ModAttachments.vitals(player).amount(worn) >= (int) Math.round(cost * factor);
    }

    public static boolean usable(Player player, String id, int cost) {
        return available(player, id) && (Sculk.side(player, id) ? Sculk.affordable(player, cost) : affordable(player, cost))
                && !ModAttachments.vitals(player).onCooldown(id, player.level().getGameTime());
    }

    /** Ticks until ready again. */
    public static long remaining(Player player, String id) {
        Vitals vitals = ModAttachments.vitals(player);
        return Math.max(0, vitals.cooldowns().getOrDefault(id, 0L) - player.level().getGameTime());
    }

    private static ResourceKey<DamageType> damage(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, SculTech.id(id));
    }

    public static void register(IEventBus modBus) {
        Grapple.register();
        Sculk.register();
        TYPES.register(modBus);
        Brood.TYPES.register(modBus);
        Mirror.TYPES.register(modBus);
    }

    private Abilities() {}
}
