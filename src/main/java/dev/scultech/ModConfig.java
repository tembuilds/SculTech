package dev.scultech;

import dev.scultech.form.FormStat;
import dev.scultech.form.FormType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/** Reading before the config is loaded throws: never in static fields or registration; in client code check CLIENT_SPEC.isLoaded(). */
public final class ModConfig {
    /** Balance: decided by the server. */
    public static final class Synced {
        /** Which defaults this file was written with, see {@link #update}. */
        public final ModConfigSpec.IntValue version;
        public final ModConfigSpec.DoubleValue sceneSpeed;
        public final ModConfigSpec.DoubleValue energyCost;
        public final ModConfigSpec.IntValue growthIchor;
        public final ModConfigSpec.IntValue researchMarrow;
        public final ModConfigSpec.IntValue researchHint;
        public final ModConfigSpec.DoubleValue wornIchorCost;
        public final ModConfigSpec.DoubleValue abilityDamage;
        public final ModConfigSpec.DoubleValue pvpDamage;
        public final ModConfigSpec.DoubleValue repulsorRange;
        public final ModConfigSpec.IntValue networkInterval;
        public final ModConfigSpec.IntValue networkItems;
        public final ModConfigSpec.IntValue networkFluid;
        public final ModConfigSpec.IntValue networkEnergy;
        public final ModConfigSpec.IntValue networkBudget;
        public final ModConfigSpec.IntValue pipeItems;
        public final ModConfigSpec.IntValue pipeFluid;
        public final ModConfigSpec.IntValue pipeEnergy;
        public final ModConfigSpec.IntValue gantryCharge;
        public final ModConfigSpec.IntValue gantryInput;
        public final ModConfigSpec.IntValue coilRate;
        public final ModConfigSpec.IntValue killIchor, killPoints, ichorTank, fluidTank, generatorIdle, generatorFed, generatorIchor, drillEnergy, drillTicks, harvesterIchor, harvesterTicks, harvesterTank, extractRoots, extractMisses, gemIchor, gemTicks;
        public final ModConfigSpec.BooleanValue probeSpawners, stride;
        public final ModConfigSpec.DoubleValue killRange, killHealth, generatorBonus, generatorMost, focuserEnergy, geodeIchor, geodeTime, extractSpeed, extractLight;
        public final ModConfigSpec.DoubleValue coilRange;
        public final ModConfigSpec.BooleanValue coilLoadsChunk;
        public final ModConfigSpec.DoubleValue nodeTier1, nodeTier2, nodeTier3;
        // Modules of the suit, see SuitModule.
        public final ModConfigSpec.DoubleValue focusLens, shockDamage, coolingVents, servoBoosters, overdriveSpeed, quarryRange, shrikeDamage, shrikeRange, shrikeSeconds, reflexHealth,
                longArm, longArmHit, magnetRange, deflectorSeconds;
        public final ModConfigSpec.DoubleValue nanoforgeDamage, nanoforgeSpeed, multitoolMining, nanoforgeShield, adaptiveStep, adaptiveMost, swarmRange, swarmDamage, reconstructHealth;
        public final ModConfigSpec.IntValue siltSolar, nanoforgeCost, multitoolCost, adaptiveSeconds, adaptiveCost, swarmTargets, swarmSeconds, swarmReserve, swarmCost, swarmCooldown,
                reconstructReserve, reconstructCost, reconstructCooldown, spareSwarm;
        // Ability cards, see SuitAbility.
        public final ModConfigSpec.DoubleValue slamDamage, slamFall, slamFallMost, slamRange, bulwarkSeconds, bulwarkLess, bulwarkMost, bulwarkRange, sonicDistance, sonicDamage,
                stasisRange, stasisSeconds, dustSeconds, dustSpeed, mirrorRange, mirrorDamage, mirrorBurst;
        public final ModConfigSpec.IntValue slamCost, slamCooldown, bulwarkCost, bulwarkCooldown, sonicCost, sonicCooldown, stasisSlow, stasisCost, stasisCooldown,
                dustReserve, dustCost, dustCooldown, mirrorSeconds, mirrorReserve, mirrorCost, mirrorCooldown;
        public final ModConfigSpec.IntValue starlingSolar, overdriveCost, shrikeCost, reflexSeconds, magnetCost, deflectorCost, shockCost, leapJets, reserveCell, solarSkin, boringGauntlet, sealedHelmet, scannerRange, scannerCost, scannerSeconds, scannerCooldown;
        // Upgrades of symbiotes, see Upgrade. Prices by tier, 0 = the first.
        public final List<ModConfigSpec.IntValue> prices = new ArrayList<>();
        public final ModConfigSpec.DoubleValue glide, thickHide, quickHealing, chitin, secondHeart, longTendril, strongGrip, deepEcho, longWhip, sharpClaws, bigFeast, heavyLash,
                frenzy, frenzyMost, devourBelow, devourHeal, longPounce, backstab, lightFeet, shadeHit, skyDive, skyDiveMost;
        public final ModConfigSpec.IntValue secondHeartCooldown, bigFeastFood, frenzySeconds, shadeSeconds, shadeCooldown;
        // What the Howler and the Brood do, and their upgrades.
        public final ModConfigSpec.DoubleValue blastDamage, blastStage, blastRange, blastCharge, blastCooldown, keenEars, longCall, deepVoice, quickBreath, shockwave, shockwaveShield, openThroat,
                resonanceDamage, resonanceRange, hushRange;
        public final ModConfigSpec.IntValue blastCost, resonance, hushSeconds, hushCooldown;
        public final ModConfigSpec.DoubleValue callHealth, callDamage, callCooldown, sharpTeeth, thickShells, archerDamage, burst, burstRange, behemothHealth, behemothDamage;
        public final ModConfigSpec.IntValue callCost, callSeconds, callMost, bloom, biggerBrood, longLife, behemothSeconds, behemothCooldown;
        // The four tentacles of the Grappler, and their upgrades.
        public final ModConfigSpec.DoubleValue strikeRange, strikeDamage, strikeStage, strikeCooldown, poundReach, poundDamage, poundStage, poundRange, poundCooldown, smashDamage, smashStage, smashRange, smashCooldown,
                grabRange, grabHealth, grabSeconds, grabCooldown, grabBreak, grabPlayerSeconds, throwDistance, throwDamage, gripRange, gripSpeed, strideHeight, blockReach,
                longReach, longReachBlocks, heavyCatch, heavyCatchSeconds, swiftClimb, swiftClimbGrip, wrecker;
        public final ModConfigSpec.IntValue strikeCost, poundCost, smashCost, grabCost, gripCost, fourHands;
        public final ModConfigSpec.BooleanValue grabPlayers;
        // The Starling: calling it, flying, the laser.
        public ModConfigSpec.IntValue siltEnergy, siltReserve, implantCost, implantAgainCost, fabricatorInput, fabricatorCharge, siltDeploy, siltHit;
        public ModConfigSpec.DoubleValue fabricatorRange;
        // The swarm it is made of, see Nanobots.
        public ModConfigSpec.IntValue nanobots, nanobotCost, nanobotWait, nanobotsScattered;
        public ModConfigSpec.DoubleValue nanobotShare, nanobotsPerPoint, nanobotsPerSecond;
        public ModConfigSpec.IntValue siltDustReserve, siltDustSlow, starlingEnergy, starlingReserve, starlingWorn, starlingWelding, callingCost, launchCost, hoverCost, flyCost, boostCost, lowPower, lastPower, cutterCost;
        public ModConfigSpec.DoubleValue hoverSpeed, flySpeed, boostSpeed, sinkSpeed, cutterDamage, cutterMost, cutterWarmUp, cutterRange, cutterHeat, cutterVent;
        public ModConfigSpec.BooleanValue flight;
        public final ModConfigSpec.BooleanValue tendril;
        public final ModConfigSpec.BooleanValue loseSymbioteOnDeath;
        /** What every suit that flies has, each with its own numbers. Damage, heat and cutterCost are those of the laser. */
        public record Flyer(ModConfigSpec.IntValue worn, ModConfigSpec.IntValue launchCost, ModConfigSpec.IntValue hoverCost, ModConfigSpec.IntValue flyCost, ModConfigSpec.IntValue boostCost,
                ModConfigSpec.DoubleValue hoverSpeed, ModConfigSpec.DoubleValue flySpeed, ModConfigSpec.DoubleValue boostSpeed,
                ModConfigSpec.IntValue cutterCost, ModConfigSpec.DoubleValue cutterDamage, ModConfigSpec.DoubleValue cutterMost, ModConfigSpec.DoubleValue cutterRange, ModConfigSpec.DoubleValue cutterHeat) {}

        // The SculTech suit.
        public ModConfigSpec.IntValue scultechEnergy, scultechReserve, scultechDeploy, scultechHit, scultechSolar;
        public ModConfigSpec.IntValue fusionPower, fusionIchor, fusionAgainCost, fusionInput, fusionCharge, fusionSeconds, fusionSwing, fusionLost;
        public ModConfigSpec.DoubleValue fusionRange, fusionClose, fusionNear, fusionRecover, fusionLoss, fusionHeavyLoss;
        public ModConfigSpec.IntValue wideInfest, wideInfestSeconds, echoChain, closedLoop, fusedPower;
        public ModConfigSpec.DoubleValue deepWell, barbs, barbsHold, clearTone, clearToneRange, hive, undertow, undertowHeal, liveWire;
        public ModConfigSpec.DoubleValue scultechHeal;
        public ModConfigSpec.DoubleValue scultechBlade, scultechCharge, scultechRefill, scultechKill, scultechTendrilRange, scultechTendrilPull, scultechTendrilHold, scultechTendrilCooldown,
                scultechBlastDamage, scultechBlastRange, scultechBlastCharge, scultechBlastCooldown, scultechInfestTouch, crossfireRange, crossfireSeconds, crossfireDamage, crossfireCooldown,
                confluenceRange, confluenceSeconds, confluenceDamage, confluenceCooldown;
        public ModConfigSpec.IntValue scultechTendrilCost, scultechBlastCost, scultechInfestCost, scultechInfestMost, scultechInfestSeconds, crossfireEnergy, crossfireCost, crossfireTargets,
                confluenceEnergy, confluenceCost;

        private Flyer starlingFlyer, siltFlyer, scultechFlyer;

        /** For all others the numbers of the Starling. */
        public Flyer flyer(FormType suit) {
            return suit == FormType.SILT ? siltFlyer : suit == FormType.SCULTECH ? scultechFlyer : starlingFlyer;
        }

        /** Read them with {@link FormStat#of}. */
        public final Map<FormType, Map<FormStat, ModConfigSpec.DoubleValue>> stats = new EnumMap<>(FormType.class);

        private Synced(ModConfigSpec.Builder b) {
            version = whole(b, "configVersion", "Used by the mod to update old files. Do not change.", 1, 1, 1_000);
            sceneSpeed = number(b, "sceneSpeed", "How fast suit-ups play. 2 = twice as fast.", 1.0, 0.5, 2.0);
            energyCost = number(b, "energyCost", "Multiplies all energy a suit uses.", 1.0, 0.0, 10.0);
            growthIchor = b.comment("mB of ichor it takes to grow a symbiote from a spore. An experience point you pour in is 20 mB.").translation("scultech.config.growthIchor")
                    .defineInRange("growthIchor", 4_000, 0, 30_000);
            researchMarrow = b.comment("Extra marrow on every research dish. More makes research easier.").translation("scultech.config.researchMarrow")
                    .defineInRange("researchMarrow", 0, 0, 20);
            researchHint = b.comment("Experience levels one research hint costs.").translation("scultech.config.researchHint").defineInRange("researchHint", 2, 0, 30);
            wornIchorCost = number(b, "wornIchorCost", "Multiplies the ichor a symbiote uses while you wear it, for its abilities too. 0 = only growing one takes ichor.", 0.0, 0.0, 10.0);
            abilityDamage = number(b, "abilityDamage", "Multiplies the damage of all abilities.", 1.0, 0.0, 10.0);
            pvpDamage = number(b, "pvpDamage", "Multiplies ability damage against players once more.", 0.6, 0.0, 10.0);
            repulsorRange = number(b, "repulsorRange", "How far the repulsor of the Rivet suit reaches, in blocks.", 64.0, 8.0, 128.0);
            networkInterval = whole(b, "networkInterval", "Ticks between two transfers of a sculk network channel.", 10, 1, 200);
            networkItems = whole(b, "networkItems", "Items one sculk node moves per transfer and channel.", 64, 1, 4_096);
            networkFluid = whole(b, "networkFluid", "mB of fluid or ichor one sculk node moves per transfer and channel.", 4_000, 1, 1_000_000);
            networkEnergy = whole(b, "networkEnergy", "FE one sculk node moves per tick and channel.", 20_000, 1, 10_000_000);
            networkBudget = whole(b, "networkBudget", "How many node-to-node transfers all sculk networks together may try per tick. What is left over goes on in the next tick.", 512, 16, 65_536);
            nodeTier1 = number(b, "nodeTier1", "Node upgrade I multiplies what a sculk node moves by this.", 2.0, 1.0, 64.0);
            nodeTier2 = number(b, "nodeTier2", "Node upgrade II multiplies what a sculk node moves by this.", 4.0, 1.0, 64.0);
            nodeTier3 = number(b, "nodeTier3", "Node upgrade III multiplies what a sculk node moves by this.", 8.0, 1.0, 64.0);
            gantryCharge = whole(b, "gantryCharge", "FE per tick the gantry pad charges a suit with.", 5_000, 1, 1_000_000);
            gantryInput = whole(b, "gantryInput", "FE per tick the gantry pad takes from cables.", 10_000, 1, 1_000_000);
            coilRate = whole(b, "coilRate", "FE a sculk coil gives per tick, shared by all players near it.", 2_000, 1, 1_000_000);
            coilRange = number(b, "coilRange", "How far a sculk coil reaches, in blocks.", 16.0, 1.0, 128.0);
            coilLoadsChunk = flag(b, "coilLoadsChunk", "A connected sculk coil with a range upgrade keeps its chunk loaded, so that it works while nobody is near.", true);
            killIchor = whole(b, "killIchor", "mB of ichor cradles get for each point of a kill. The points are its experience, or its health if that counts for more.", 40, 0, 1_000);
            killHealth = number(b, "killHealth", "Points for each point of health a killed creature had.", 0.25, 0.0, 10.0);
            killPoints = whole(b, "killPoints", "Most points one kill gives.", 100, 1, 10_000);
            killRange = number(b, "killRange", "How far from a cradle a kill still counts, in blocks.", 8.0, 0.0, 32.0);
            ichorTank = whole(b, "ichorTank", "mB an ichor tank holds.", 16_000, 1_000, 1_000_000);
            fluidTank = whole(b, "fluidTank", "mB a fluid tank holds.", 16_000, 1_000, 1_000_000);
            generatorIdle = whole(b, "generatorIdle", "FE per tick a symbiote generator makes without ichor.", 40, 0, 1_000);
            generatorFed = whole(b, "generatorFed", "FE per tick a symbiote generator makes with ichor.", 240, 0, 1_000);
            generatorIchor = whole(b, "generatorIchor", "mB of ichor a symbiote generator uses per tick.", 1, 0, 1_000);
            generatorBonus = number(b, "generatorBonus", "Each upgrade a symbiote knows adds this share to what it makes with ichor. 0.1 = 10 percent.", 0.1, 0.0, 10.0);
            generatorMost = number(b, "generatorMost", "Most the upgrades multiply it by.", 2.0, 1.0, 10.0);
            focuserEnergy = number(b, "focuserEnergy", "Multiplies the energy of the laser focuser.", 1.0, 0.0, 5.0);
            geodeIchor = number(b, "geodeIchor", "Multiplies the ichor gems take in an ichor crystallarium.", 1.0, 0.0, 100.0);
            geodeTime = number(b, "geodeTime", "Multiplies the time gems take in an ichor crystallarium.", 1.0, 0.01, 100.0);
            gemIchor = whole(b, "gemIchor", "mB of ichor for one copy of a gem from the tag scultech:crystallarium_gems that has no crystal_growing recipe.", 1_000, 1, 1_000_000);
            gemTicks = whole(b, "gemTicks", "Ticks for one copy of such a gem.", 9_600, 1, 1_000_000);
            harvesterIchor = whole(b, "harvesterIchor", "mB of ichor a spawner harvester makes at a time.", 20, 1, 100_000);
            harvesterTicks = whole(b, "harvesterTicks", "Ticks from one time to the next.", 100, 1, 1_000_000);
            harvesterTank = whole(b, "harvesterTank", "mB a spawner harvester holds.", 4_000, 1, 1_000_000);
            probeSpawners = flag(b, "probeSpawners", "The biopsy probe can pick up monster spawners.", true);
            extractRoots = whole(b, "extractRoots", "Roots to cut before the probe can pick up a spawner. 0 = no minigame, it comes loose at once.", 4, 0, 12);
            extractMisses = whole(b, "extractMisses", "Misses allowed. One more destroys the spawner.", 1, 0, 10);
            extractSpeed = number(b, "extractSpeed", "Speed of the pulse. 2 = twice as fast.", 1.0, 0.25, 4.0);
            extractLight = number(b, "extractLight", "Width of the node to hit. 2 = twice as wide.", 1.0, 0.25, 4.0);
            drillEnergy = whole(b, "drillEnergy", "FE per tick a core drill uses.", 200, 0, 2_000);
            drillTicks = whole(b, "drillTicks", "Ticks a core drill takes for one ore.", 600, 1, 1_000_000);
            pipeItems = whole(b, "pipeItems", "Items an item pipe takes out of a block every 10 ticks.", 8, 1, 64);
            pipeFluid = whole(b, "pipeFluid", "mB a fluid pipe takes out of a block every 10 ticks.", 500, 1, 100_000);
            pipeEnergy = whole(b, "pipeEnergy", "FE a flux conduit line passes on per tick.", 2_000, 1, 10_000_000);
            tendril = flag(b, "tendril", "Allow symbiotes to pull themselves along with tendrils.", true);
            loseSymbioteOnDeath = flag(b, "loseSymbioteOnDeath", "The symbiote dies with its host.", false);
            for (FormType form : FormType.values()) {
                b.comment("What it does to its wearer. Percent, points or blocks.").translation("scultech.config." + form.getSerializedName()).push(form.getSerializedName());
                Map<FormStat, ModConfigSpec.DoubleValue> values = new EnumMap<>(FormStat.class);
                for (FormStat stat : FormStat.values()) {
                    values.put(stat, b.translation("scultech.config.stat." + stat.key).defineInRange(stat.key, stat.standard(form), stat.min, stat.max));
                }
                stats.put(form, values);
                if (form == FormType.STARLING) starling(b);
                if (form == FormType.SILT) silt(b);
                if (form == FormType.SCULTECH) scultech(b);
                b.pop();
            }

            b.comment("Modules of the suits.").translation("scultech.config.modules").push("modules");
            focusLens = number(b, "focusLens", "Focus Lens: extra damage of the arc lance, and of each hit of the laser and the dust stream. The charged lance gets twice as much.", 3.0, 0.0, 100.0);
            shockDamage = number(b, "shockDamage", "Shock Plating: damage to whoever hits you in melee.", 3.0, 0.0, 100.0);
            shockCost = whole(b, "shockCost", "Shock Plating: FE per shock.", 500, 0, 200_000);
            coolingVents = number(b, "coolingVents", "Cooling Vents: how many times faster heat cools.", 2.0, 1.0, 20.0);
            servoBoosters = number(b, "servoBoosters", "Servo Boosters: percent of walking speed added.", 20.0, 0.0, 500.0);
            leapJets = whole(b, "leapJets", "Leap Jets: extra servo leaps before you have to touch the ground.", 1, 1, 10);
            reserveCell = whole(b, "reserveCell", "Reserve Cell: extra FE the suit holds.", 100_000, 0, 10_000_000);
            solarSkin = whole(b, "solarSkin", "Solar Skin: FE per tick in daylight. Wearing the suit uses 5.", 10, 0, 10_000);
            boringGauntlet = whole(b, "boringGauntlet", "Boring Gauntlet: FE for each extra block.", 200, 0, 200_000);
            sealedHelmet = whole(b, "sealedHelmet", "Sealed Helmet: FE per tick underwater.", 20, 0, 10_000);
            scannerRange = whole(b, "scannerRange", "Ore Scanner: range in blocks.", 16, 4, 32);
            scannerCost = whole(b, "scannerCost", "Ore Scanner: FE per scan.", 20_000, 0, 200_000);
            scannerSeconds = whole(b, "scannerSeconds", "Ore Scanner: seconds the ores stay visible.", 10, 1, 120);
            scannerCooldown = whole(b, "scannerCooldown", "Ore Scanner: seconds until it can scan again.", 20, 0, 3_600);
            starlingSolar = whole(b, "starlingSolar", "Solar Skin in a STARLING: FE per tick in daylight. Wearing that suit uses 15.", 40, 0, 10_000);
            overdriveSpeed = number(b, "overdriveSpeed", "Overdrive Thrusters: blocks per second added to a boost.", 12.0, 0.0, 60.0);
            overdriveCost = whole(b, "overdriveCost", "Overdrive Thrusters: FE per tick added to a boost.", 300, 0, 100_000);
            quarryRange = number(b, "quarryRange", "Quarry Lens: how far away the laser mines, in blocks. Not further than the laser reaches.", 24.0, 1.0, 32.0);
            shrikeDamage = number(b, "shrikeDamage", "Strike Fins: damage per strike.", 5.0, 0.0, 100.0);
            shrikeRange = number(b, "shrikeRange", "Strike Fins: range in blocks.", 10.0, 1.0, 32.0);
            shrikeSeconds = number(b, "shrikeSeconds", "Strike Fins: seconds between two strikes.", 1.0, 0.5, 60.0);
            shrikeCost = whole(b, "shrikeCost", "Strike Fins: FE per strike.", 1_000, 0, 200_000);
            reflexHealth = number(b, "reflexHealth", "Reflex Beacon: the suit comes by itself when a hit leaves this much health or less. 0 = never.", 6.0, 0.0, 1_000.0);
            reflexSeconds = whole(b, "reflexSeconds", "Reflex Beacon: seconds until it may come by itself again, and after you sent it away.", 30, 0, 3_600);
            longArm = number(b, "longArm", "Long Arm: extra reach for blocks.", 3.0, 0.0, 32.0);
            longArmHit = number(b, "longArmHit", "Long Arm: extra reach for hits.", 1.0, 0.0, 32.0);
            magnetRange = number(b, "magnetRange", "Magnet Coil: range in blocks.", 8.0, 1.0, 32.0);
            magnetCost = whole(b, "magnetCost", "Magnet Coil: FE per tick while it pulls.", 10, 0, 10_000);
            deflectorSeconds = number(b, "deflectorSeconds", "Deflector: seconds until it can stop the next projectile.", 2.0, 0.0, 60.0);
            deflectorCost = whole(b, "deflectorCost", "Deflector: FE per projectile.", 1_000, 0, 200_000);
            siltSolar = whole(b, "siltSolar", "Solar Skin in a SILT: FE per tick in daylight. Wearing that suit uses 40.", 80, 0, 10_000);
            nanoforgeDamage = number(b, "nanoforgeDamage", "Nano Combat Kit: attack damage of the blade, as written on a sword. A netherite sword has 8.", 10.0, 1.0, 1_000.0);
            nanoforgeSpeed = number(b, "nanoforgeSpeed", "Nano Combat Kit: attack speed of the blade. A sword has 1.6, a hand 4.", 1.6, 0.1, 20.0);
            multitoolMining = number(b, "nanoforgeMining", "Nano Multitool: how fast its tools mine. Netherite has 9.", 9.0, 1.0, 1_000.0);
            nanoforgeShield = number(b, "nanoforgeShield", "Nano Combat Kit: units of nanobots lost for each point of damage the shield stops.", 10.0, 0.0, 100_000.0);
            multitoolCost = whole(b, "multitoolCost", "Nano Multitool: FE for each block, use and shearing.", 200, 0, 1_000_000);
            nanoforgeCost = whole(b, "nanoforgeCost", "Nano Combat Kit: FE for each hit and hit on the shield.", 200, 0, 1_000_000);
            adaptiveStep = number(b, "adaptiveStep", "Adaptive Plating: percent that each hit of the same kind hurts less than the last.", 10.0, 0.0, 100.0);
            adaptiveMost = number(b, "adaptiveMost", "Adaptive Plating: percent at most.", 40.0, 0.0, 100.0);
            adaptiveSeconds = whole(b, "adaptiveSeconds", "Adaptive Plating: seconds without a hit until it starts anew.", 20, 1, 3_600);
            adaptiveCost = whole(b, "adaptiveCost", "Adaptive Plating: FE for each step.", 1_000, 0, 1_000_000);
            swarmTargets = whole(b, "swarmTargets", "Swarm: how many enemies it attacks at once.", 5, 1, 50);
            swarmRange = number(b, "swarmRange", "Swarm: range in blocks.", 10.0, 1.0, 32.0);
            swarmDamage = number(b, "swarmDamage", "Swarm: damage per second to each of them.", 4.0, 0.0, 1_000.0);
            swarmSeconds = whole(b, "swarmSeconds", "Swarm: seconds it stays on them.", 6, 1, 60);
            swarmReserve = whole(b, "swarmReserve", "Swarm: units of nanobots it uses up.", 250, 0, 1_000_000);
            swarmCost = whole(b, "swarmCost", "Swarm: FE.", 20_000, 0, 1_000_000);
            swarmCooldown = whole(b, "swarmCooldown", "Swarm: seconds until it can be used again.", 20, 0, 3_600);
            reconstructHealth = number(b, "reconstructHealth", "Reconstruction: health left after a deadly hit.", 6.0, 1.0, 20.0);
            reconstructReserve = whole(b, "reconstructReserve", "Reconstruction: units of nanobots it uses up.", 600, 0, 1_000_000);
            reconstructCost = whole(b, "reconstructCost", "Reconstruction: FE.", 500_000, 0, 1_000_000_000);
            reconstructCooldown = whole(b, "reconstructCooldown", "Reconstruction: seconds until it can save you again.", 600, 0, 86_400);
            spareSwarm = whole(b, "spareSwarm", "Spare Swarm: extra units of nanobots.", 500, 0, 1_000_000);
            slamDamage = number(b, "slamDamage", "Ground Slam: damage.", 10.0, 0.0, 1_000.0);
            slamFall = number(b, "slamFall", "Ground Slam: extra damage for each block it drops first.", 0.5, 0.0, 100.0);
            slamFallMost = number(b, "slamFallMost", "Ground Slam: extra damage at most.", 10.0, 0.0, 1_000.0);
            slamRange = number(b, "slamRange", "Ground Slam: range in blocks.", 5.0, 1.0, 32.0);
            slamCost = whole(b, "slamCost", "Ground Slam: FE.", 8_000, 0, 1_000_000);
            slamCooldown = whole(b, "slamCooldown", "Ground Slam: seconds until it can be used again.", 8, 0, 3_600);
            bulwarkSeconds = number(b, "bulwarkSeconds", "Bulwark: seconds it lasts.", 4.0, 0.1, 60.0);
            bulwarkLess = number(b, "bulwarkLess", "Bulwark: percent less damage.", 70.0, 0.0, 100.0);
            bulwarkMost = number(b, "bulwarkMost", "Bulwark: damage of the burst at most. It gives back what was stopped.", 20.0, 0.0, 1_000.0);
            bulwarkRange = number(b, "bulwarkRange", "Bulwark: range of the burst in blocks.", 5.0, 1.0, 32.0);
            bulwarkCost = whole(b, "bulwarkCost", "Bulwark: FE.", 12_000, 0, 1_000_000);
            bulwarkCooldown = whole(b, "bulwarkCooldown", "Bulwark: seconds until it can be used again.", 20, 0, 3_600);
            sonicDistance = number(b, "sonicDistance", "Sonic Burst: how far it goes, in blocks.", 16.0, 2.0, 64.0);
            sonicDamage = number(b, "sonicDamage", "Sonic Burst: damage.", 8.0, 0.0, 1_000.0);
            sonicCost = whole(b, "sonicCost", "Sonic Burst: FE.", 12_000, 0, 1_000_000);
            sonicCooldown = whole(b, "sonicCooldown", "Sonic Burst: seconds until it can be used again.", 10, 0, 3_600);
            stasisRange = number(b, "stasisRange", "Stasis Pulse: range in blocks.", 8.0, 1.0, 32.0);
            stasisSeconds = number(b, "stasisSeconds", "Stasis Pulse: seconds it lasts.", 3.0, 0.1, 60.0);
            stasisSlow = whole(b, "stasisSlow", "Stasis Pulse: level of Slowness.", 4, 1, 10);
            stasisCost = whole(b, "stasisCost", "Stasis Pulse: FE.", 15_000, 0, 1_000_000);
            stasisCooldown = whole(b, "stasisCooldown", "Stasis Pulse: seconds until it can be used again.", 18, 0, 3_600);
            dustSeconds = number(b, "dustSeconds", "Dust Form: seconds at most.", 10.0, 0.1, 60.0);
            dustSpeed = number(b, "dustSpeed", "Dust Form: how fast it flies, in blocks per second. Twice that while sprinting.", 10.0, 1.0, 40.0);
            dustReserve = whole(b, "dustReserve", "Dust Form: units of nanobots it uses up.", 60, 0, 1_000_000);
            dustCost = whole(b, "dustCost", "Dust Form: FE.", 10_000, 0, 1_000_000);
            dustCooldown = whole(b, "dustCooldown", "Dust Form: seconds until it can be used again, counted from its end.", 40, 0, 3_600);
            mirrorSeconds = whole(b, "mirrorSeconds", "Mirror Swarm: seconds the copy stands.", 8, 1, 60);
            mirrorRange = number(b, "mirrorRange", "Mirror Swarm: from how far it draws enemies, in blocks.", 16.0, 1.0, 64.0);
            mirrorDamage = number(b, "mirrorDamage", "Mirror Swarm: damage when it bursts.", 6.0, 0.0, 1_000.0);
            mirrorBurst = number(b, "mirrorBurst", "Mirror Swarm: range of the burst in blocks.", 4.0, 1.0, 32.0);
            mirrorReserve = whole(b, "mirrorReserve", "Mirror Swarm: units of nanobots it uses up.", 150, 0, 1_000_000);
            mirrorCost = whole(b, "mirrorCost", "Mirror Swarm: FE.", 15_000, 0, 1_000_000);
            mirrorCooldown = whole(b, "mirrorCooldown", "Mirror Swarm: seconds until it can be used again.", 25, 0, 3_600);
            b.pop();

            b.comment("Upgrades of symbiotes.").translation("scultech.config.upgrades").push("upgrades");
            int[] price = {200, 500, 1_200, 3_000, 5_000};
            for (int tier = 1; tier <= price.length; tier++) prices.add(whole(b, "price" + tier, "mB of ichor for an upgrade of tier " + tier + ". A symbiote gets 20 for each experience point of a kill.", price[tier - 1], 0, 1_000_000));
            thickHide = number(b, "thickHide", "Thick Hide: armour points.", 2.0, 0.0, 30.0);
            quickHealing = number(b, "quickHealing", "Quick Healing: how many times faster it heals.", 2.0, 1.0, 20.0);
            chitin = number(b, "chitin", "Chitin: points of damage reduction, in percent.", 5.0, 0.0, 100.0);
            secondHeart = number(b, "secondHeart", "Second Heart: health left after a deadly hit.", 4.0, 1.0, 20.0);
            secondHeartCooldown = whole(b, "secondHeartCooldown", "Second Heart: seconds until it can save you again.", 300, 0, 86_400);
            longTendril = number(b, "longTendril", "Long Tendril: extra range in blocks.", 8.0, 0.0, 40.0);
            strongGrip = number(b, "strongGrip", "Strong Grip: pulls creatures with up to this much max health. Without it 40.", 80.0, 40.0, 10_000.0);
            deepEcho = number(b, "deepEcho", "Deep Echo: extra range in blocks. It also lasts twice as long.", 24.0, 0.0, 72.0);
            longWhip = number(b, "longWhip", "Long Whip: extra range of the lash in blocks.", 1.5, 0.0, 10.0);
            sharpClaws = number(b, "sharpClaws", "Sharp Claws: extra melee damage.", 2.0, 0.0, 100.0);
            bigFeast = number(b, "bigFeast", "Big Feast: health per kill. Without it 2.", 4.0, 2.0, 100.0);
            bigFeastFood = whole(b, "bigFeastFood", "Big Feast: food points per kill.", 2, 0, 20);
            heavyLash = number(b, "heavyLash", "Heavy Lash: extra damage of the lash.", 3.0, 0.0, 100.0);
            frenzy = number(b, "frenzy", "Frenzy: percent of attack speed per kill.", 10.0, 0.0, 500.0);
            frenzyMost = number(b, "frenzyMost", "Frenzy: percent of attack speed at most.", 50.0, 0.0, 500.0);
            frenzySeconds = whole(b, "frenzySeconds", "Frenzy: seconds it lasts after the last kill.", 8, 1, 3_600);
            devourBelow = number(b, "devourBelow", "Devour: works on mobs below this percent of their health.", 30.0, 0.0, 100.0);
            devourHeal = number(b, "devourHeal", "Devour: health it gives.", 6.0, 0.0, 100.0);
            longPounce = number(b, "longPounce", "Long Pounce: extra range in blocks.", 3.0, 0.0, 16.0);
            backstab = number(b, "backstab", "Backstab: multiplies the damage of a pounce from behind. Without it 2.", 2.5, 2.0, 20.0);
            lightFeet = number(b, "lightFeet", "Light Feet: percent of walking speed added.", 10.0, 0.0, 500.0);
            glide = number(b, "glide", "Glide: falling speed in blocks per second.", 2.5, 1.0, 20.0);
            shadeSeconds = whole(b, "shadeSeconds", "Shade: seconds unseen.", 8, 1, 3_600);
            shadeCooldown = whole(b, "shadeCooldown", "Shade: seconds until it can be used again.", 20, 0, 3_600);
            shadeHit = number(b, "shadeHit", "Shade: multiplies the damage of the first hit.", 2.0, 1.0, 20.0);
            skyDive = number(b, "skyDive", "Sky Dive: extra damage of a pounce per block fallen.", 1.0, 0.0, 100.0);
            skyDiveMost = number(b, "skyDiveMost", "Sky Dive: extra damage at most.", 15.0, 0.0, 1_000.0);
            longCall = number(b, "longCall", "Long Call: extra range of the blast in blocks.", 12.0, 0.0, 64.0);
            deepVoice = number(b, "deepVoice", "Deep Voice: extra damage of the blast.", 4.0, 0.0, 100.0);
            quickBreath = number(b, "quickBreath", "Quick Breath: seconds the blast charges.", 0.4, 0.1, 5.0);
            shockwave = number(b, "shockwave", "Shockwave: how hard the blast throws back. A strong Knockback sword has 2.", 2.0, 0.0, 10.0);
            shockwaveShield = number(b, "shockwaveShield", "Shockwave: seconds a shield stays down.", 5.0, 0.0, 60.0);
            openThroat = number(b, "openThroat", "Open Throat: seconds taken off the cooldown of the blast.", 1.0, 0.0, 60.0);
            resonance = whole(b, "resonance", "Resonance: how many more enemies the blast jumps to.", 2, 0, 20);
            resonanceDamage = number(b, "resonanceDamage", "Resonance: percent of the damage these take.", 50.0, 0.0, 100.0);
            resonanceRange = number(b, "resonanceRange", "Resonance: how far it jumps, in blocks.", 8.0, 1.0, 32.0);
            hushRange = number(b, "hushRange", "Hush: range in blocks.", 12.0, 1.0, 64.0);
            hushSeconds = whole(b, "hushSeconds", "Hush: seconds of silence.", 10, 1, 3_600);
            hushCooldown = whole(b, "hushCooldown", "Hush: seconds until it can be used again.", 20, 0, 3_600);
            biggerBrood = whole(b, "biggerBrood", "Bigger Brood: how many more creatures live at once.", 1, 0, 20);
            sharpTeeth = number(b, "sharpTeeth", "Sharp Teeth: extra damage of each creature.", 2.0, 0.0, 100.0);
            thickShells = number(b, "thickShells", "Thick Shells: extra health of each creature.", 12.0, 0.0, 1_000.0);
            archerDamage = number(b, "archerDamage", "Archers: percent of a walker's damage one arrow does.", 80.0, 0.0, 1_000.0);
            longLife = whole(b, "longLife", "Long Life: extra seconds each creature lives.", 20, 0, 3_600);
            burst = number(b, "burst", "Burst: damage of a dying creature.", 6.0, 0.0, 100.0);
            burstRange = number(b, "burstRange", "Burst: range in blocks.", 3.0, 1.0, 16.0);
            behemothHealth = number(b, "behemothHealth", "Behemoth: health.", 80.0, 1.0, 1_000.0);
            behemothDamage = number(b, "behemothDamage", "Behemoth: damage per hit.", 12.0, 0.0, 1_000.0);
            behemothSeconds = whole(b, "behemothSeconds", "Behemoth: seconds it lives.", 20, 1, 3_600);
            behemothCooldown = whole(b, "behemothCooldown", "Behemoth: seconds until the next one.", 60, 0, 3_600);
            longReach = number(b, "longReach", "Long Reach: extra range of strike and grab in blocks.", 3.0, 0.0, 24.0);
            longReachBlocks = number(b, "longReachBlocks", "Long Reach: extra range for breaking and placing blocks.", 4.0, 0.0, 32.0);
            heavyCatch = number(b, "heavyCatch", "Heavy Catch: holds creatures with up to this much max health. Without it see grabHealth.", 120.0, 1.0, 10_000.0);
            heavyCatchSeconds = number(b, "heavyCatchSeconds", "Heavy Catch: extra seconds it holds.", 4.0, 0.0, 600.0);
            swiftClimb = number(b, "swiftClimb", "Swift Climb: percent of climbing speed added.", 50.0, 0.0, 300.0);
            swiftClimbGrip = number(b, "swiftClimbGrip", "Swift Climb: how far away walls and ceilings are gripped, in blocks. Without it see gripRange.", 6.0, 1.0, 12.0);
            wrecker = number(b, "wrecker", "Wrecker: extra damage of slams and throws.", 4.0, 0.0, 100.0);
            fourHands = whole(b, "fourHands", "Four Hands: blocks broken or placed in a row.", 4, 1, 16);
            b.pop();

            b.comment("The blast of the Howler.").translation("scultech.config.blast").push("blast");
            blastDamage = number(b, "blastDamage", "Damage at stage I. It ignores armour.", 8.0, 0.0, 1_000.0);
            blastStage = number(b, "blastStage", "Extra damage for each further stage.", 2.0, 0.0, 1_000.0);
            blastRange = number(b, "blastRange", "Range in blocks.", 24.0, 1.0, 64.0);
            blastCharge = number(b, "blastCharge", "Seconds it charges.", 0.75, 0.1, 5.0);
            blastCooldown = number(b, "blastCooldown", "Seconds until the next blast.", 3.0, 0.0, 600.0);
            blastCost = whole(b, "blastCost", "mB of ichor. Multiplied by wornIchorCost.", 40, 0, 2_000);
            keenEars = number(b, "keenEars", "Keen Ears: outlines moving creatures this many blocks away. 0 = off.", 16.0, 0.0, 64.0);
            b.pop();

            b.comment("The creatures of the Brood.").translation("scultech.config.call").push("call");
            callHealth = number(b, "callHealth", "Health of a creature.", 24.0, 1.0, 1_000.0);
            callDamage = number(b, "callDamage", "Damage of a creature.", 5.0, 0.0, 1_000.0);
            callSeconds = whole(b, "callSeconds", "Seconds a creature lives.", 30, 1, 3_600);
            callMost = whole(b, "callMost", "Creatures that live at once.", 3, 1, 20);
            callCooldown = number(b, "callCooldown", "Seconds until the next call.", 5.0, 0.0, 600.0);
            callCost = whole(b, "callCost", "mB of ichor. Multiplied by wornIchorCost.", 60, 0, 2_000);
            bloom = whole(b, "bloom", "Bloom: seconds a kill adds to the life of every creature.", 5, 0, 600);
            b.pop();

            b.comment("The four tentacles of the Grappler.").translation("scultech.config.tentacles").push("tentacles");
            strikeRange = number(b, "strikeRange", "Strike: range in blocks.", 6.0, 1.0, 32.0);
            strikeDamage = number(b, "strikeDamage", "Strike: damage at stage I.", 6.0, 0.0, 1_000.0);
            strikeStage = number(b, "strikeStage", "Strike: extra damage for each further stage.", 2.0, 0.0, 1_000.0);
            strikeCooldown = number(b, "strikeCooldown", "Strike: seconds until the next one.", 0.8, 0.0, 600.0);
            strikeCost = whole(b, "strikeCost", "Strike: mB of ichor. Multiplied by wornIchorCost.", 20, 0, 2_000);
            poundReach = number(b, "poundReach", "Ground slam: how far away it can land, in blocks.", 6.0, 1.0, 32.0);
            poundDamage = number(b, "poundDamage", "Ground slam: damage at stage I.", 10.0, 0.0, 1_000.0);
            poundStage = number(b, "poundStage", "Ground slam: extra damage for each further stage.", 3.0, 0.0, 1_000.0);
            poundRange = number(b, "poundRange", "Ground slam: hits everything this many blocks around the spot.", 3.0, 0.5, 16.0);
            poundCooldown = number(b, "poundCooldown", "Ground slam: seconds until the next one.", 4.0, 0.0, 600.0);
            poundCost = whole(b, "poundCost", "Ground slam: mB of ichor. Multiplied by wornIchorCost.", 40, 0, 2_000);
            smashDamage = number(b, "smashDamage", "Slam of a held creature: damage at stage I. Others take half.", 8.0, 0.0, 1_000.0);
            smashStage = number(b, "smashStage", "Slam of a held creature: extra damage for each further stage.", 2.0, 0.0, 1_000.0);
            smashRange = number(b, "smashRange", "Slam of a held creature: hits others this many blocks around it.", 2.5, 0.0, 16.0);
            smashCooldown = number(b, "smashCooldown", "Slam of a held creature: seconds until the next one.", 1.5, 0.0, 600.0);
            smashCost = whole(b, "smashCost", "Slam of a held creature: mB of ichor. Multiplied by wornIchorCost.", 20, 0, 2_000);
            grabRange = number(b, "grabRange", "Grab: range in blocks.", 8.0, 1.0, 32.0);
            grabHealth = number(b, "grabHealth", "Grab: holds creatures with up to this much max health.", 60.0, 1.0, 10_000.0);
            grabSeconds = number(b, "grabSeconds", "Grab: seconds it holds.", 8.0, 0.5, 600.0);
            grabCooldown = number(b, "grabCooldown", "Grab: seconds from letting go until the next one.", 1.0, 0.0, 600.0);
            grabBreak = number(b, "grabBreak", "Grab: a hit of this much damage makes you let go.", 8.0, 0.0, 1_000.0);
            grabCost = whole(b, "grabCost", "Grab: mB of ichor. Multiplied by wornIchorCost.", 30, 0, 2_000);
            grabPlayers = flag(b, "grabPlayers", "Grab: also players, where PvP and teams allow it.", false);
            grabPlayerSeconds = number(b, "grabPlayerSeconds", "Grab: seconds it holds a player.", 3.0, 0.5, 60.0);
            throwDistance = number(b, "throwDistance", "Throw: how far at full strength, in blocks.", 20.0, 1.0, 64.0);
            throwDamage = number(b, "throwDamage", "Throw: damage on impact at full strength.", 10.0, 0.0, 1_000.0);
            gripRange = number(b, "gripRange", "Climbing: how far away walls, ceilings and the ground are gripped, in blocks.", 4.25, 1.0, 12.0);
            gripSpeed = number(b, "gripSpeed", "Climbing and walking on the tentacles: blocks per second.", 5.0, 0.5, 20.0);
            stride = flag(b, "stride", "The tentacles, once called with a double tap of jump, carry a Grappler over the ground too. Sneaking walks as usual.", true);
            strideHeight = number(b, "strideHeight", "Walking on the tentacles: how far above the ground, in blocks.", 1.1, 0.2, 3.0);
            gripCost = whole(b, "gripCost", "Climbing: mB of ichor per half second. Multiplied by wornIchorCost.", 2, 0, 2_000);
            blockReach = number(b, "blockReach", "Blocks: how far away you can break and place them, in blocks.", 10.0, 4.5, 60.0);
            b.pop();
        }

        private void scultech(ModConfigSpec.Builder b) {
            scultechEnergy = whole(b, "scultechEnergy", "FE the suit holds.", 8_000_000, 1_000, 1_000_000_000);
            scultechReserve = whole(b, "scultechReserve", "Reserve Cell: extra FE this suit holds.", 4_000_000, 0, 1_000_000_000);
            scultechDeploy = whole(b, "scultechDeploy", "FE from the suit for putting it on.", 40_000, 0, 1_000_000);
            scultechHit = whole(b, "scultechHit", "FE for every point of damage that hits the suit.", 300, 0, 100_000);
            scultechHeal = number(b, "scultechHeal", "Health the sculk half heals per second, from 3 seconds after a hit.", 1.0, 0.0, 100.0);
            scultechSolar = whole(b, "scultechSolar", "Solar Skin in a SculTech suit: FE per tick in daylight. Wearing that suit uses 60.", 120, 0, 10_000);
            scultechFlyer = new Flyer(whole(b, "scultechWorn", "FE per tick for wearing it.", 60, 0, 100_000),
                    whole(b, "scultechLaunchCost", "FE for a jump start.", 10_000, 0, 1_000_000),
                    whole(b, "scultechHoverCost", "FE per tick while hovering.", 160, 0, 100_000),
                    whole(b, "scultechFlyCost", "FE per tick while flying.", 320, 0, 100_000),
                    whole(b, "scultechBoostCost", "FE per tick while boosting.", 1_000, 0, 100_000),
                    number(b, "scultechHoverSpeed", "Blocks per second while hovering.", 9.0, 1.0, 40.0),
                    number(b, "scultechFlySpeed", "Blocks per second while flying.", 30.0, 1.0, 80.0),
                    number(b, "scultechBoostSpeed", "Blocks per second while boosting.", 54.0, 1.0, 120.0),
                    whole(b, "scultechBeamCost", "Beam: FE per tick.", 600, 0, 100_000),
                    number(b, "scultechBeamDamage", "Beam: damage every half second.", 12.0, 0.0, 1_000.0),
                    number(b, "scultechBeamMost", "Beam: damage after staying on the same target.", 20.0, 0.0, 1_000.0),
                    number(b, "scultechBeamRange", "Beam: how far it reaches, in blocks.", 64.0, 4.0, 128.0),
                    number(b, "scultechBeamHeat", "Beam: heat per tick. The suit cools by 0.5 per tick, and it overheats at 100.", 1.2, 0.0, 100.0));
            scultechBlade = number(b, "scultechBlade", "Nanoforge: attack damage of the blade, as written on a sword. The suit adds its own on top.", 12.0, 1.0, 1_000.0);
            scultechCharge = number(b, "scultechCharge", "Sculk charge the suit holds.", 100.0, 1.0, 10_000.0);
            scultechRefill = number(b, "scultechRefill", "Sculk charge that comes back per second.", 2.0, 0.0, 10_000.0);
            scultechKill = number(b, "scultechKill", "Sculk charge for every monster killed.", 20.0, 0.0, 10_000.0);
            scultechTendrilCost = whole(b, "scultechTendrilCost", "Tendril: sculk charge.", 10, 0, 10_000);
            scultechTendrilRange = number(b, "scultechTendrilRange", "Tendril: how far it reaches, in blocks.", 32.0, 1.0, 64.0);
            scultechTendrilPull = number(b, "scultechTendrilPull", "Tendril: creatures with up to this much health are pulled in. Others pull you.", 80.0, 0.0, 10_000.0);
            scultechTendrilHold = number(b, "scultechTendrilHold", "Tendril: seconds it holds what it pulled in.", 1.5, 0.0, 60.0);
            scultechTendrilCooldown = number(b, "scultechTendrilCooldown", "Tendril: seconds until the next one.", 0.8, 0.0, 600.0);
            scultechBlastCost = whole(b, "scultechBlastCost", "Sonic Blast: sculk charge.", 30, 0, 10_000);
            scultechBlastDamage = number(b, "scultechBlastDamage", "Sonic Blast: damage. It ignores armour.", 16.0, 0.0, 1_000.0);
            scultechBlastRange = number(b, "scultechBlastRange", "Sonic Blast: how far it reaches, in blocks.", 32.0, 1.0, 64.0);
            scultechBlastCharge = number(b, "scultechBlastCharge", "Sonic Blast: seconds the key is held.", 0.6, 0.2, 5.0);
            scultechBlastCooldown = number(b, "scultechBlastCooldown", "Sonic Blast: seconds until the next one.", 3.0, 0.0, 600.0);
            scultechInfestCost = whole(b, "scultechInfestCost", "Infest: sculk charge for every monster that rises.", 15, 0, 10_000);
            scultechInfestMost = whole(b, "scultechInfestMost", "Infest: how many fight for you at once. 0 turns it off.", 3, 0, 20);
            scultechInfestSeconds = whole(b, "scultechInfestSeconds", "Infest: seconds they last.", 30, 1, 3_600);
            scultechInfestTouch = number(b, "scultechInfestTouch", "Infest: seconds in which a monster has to die after the sculk arm touched it.", 5.0, 0.0, 600.0);
            crossfireEnergy = whole(b, "crossfireEnergy", "Crossfire: FE.", 60_000, 0, 100_000_000);
            crossfireCost = whole(b, "crossfireCost", "Crossfire: sculk charge.", 40, 0, 10_000);
            crossfireRange = number(b, "crossfireRange", "Crossfire: how far it reaches, in blocks.", 16.0, 1.0, 48.0);
            crossfireTargets = whole(b, "crossfireTargets", "Crossfire: enemies it holds at most.", 5, 1, 20);
            crossfireSeconds = number(b, "crossfireSeconds", "Crossfire: seconds it lasts.", 3.0, 0.5, 60.0);
            crossfireDamage = number(b, "crossfireDamage", "Crossfire: damage every half second, to each of them.", 12.0, 0.0, 1_000.0);
            crossfireCooldown = number(b, "crossfireCooldown", "Crossfire: seconds until the next one.", 20.0, 0.0, 3_600.0);
            confluenceEnergy = whole(b, "confluenceEnergy", "Confluence: FE.", 500_000, 0, 100_000_000);
            confluenceCost = whole(b, "confluenceCost", "Confluence: sculk charge.", 100, 0, 10_000);
            confluenceRange = number(b, "confluenceRange", "Confluence: how far it reaches, in blocks.", 16.0, 1.0, 48.0);
            confluenceSeconds = number(b, "confluenceSeconds", "Confluence: seconds it pulls before it bursts.", 2.5, 0.5, 60.0);
            confluenceDamage = number(b, "confluenceDamage", "Confluence: damage of the burst.", 60.0, 0.0, 10_000.0);
            confluenceCooldown = number(b, "confluenceCooldown", "Confluence: seconds until the next one.", 180.0, 0.0, 86_400.0);
            deepWell = number(b, "deepWell", "Deep Well: extra sculk charge.", 50.0, 0.0, 10_000.0);
            barbs = number(b, "barbs", "Barbs: damage of the tendril.", 8.0, 0.0, 1_000.0);
            barbsHold = number(b, "barbsHold", "Barbs: extra seconds the tendril holds.", 1.5, 0.0, 60.0);
            clearTone = number(b, "clearTone", "Clear Tone: extra damage of the blast.", 6.0, 0.0, 1_000.0);
            clearToneRange = number(b, "clearToneRange", "Clear Tone: extra range of the blast in blocks.", 12.0, 0.0, 64.0);
            wideInfest = whole(b, "wideInfest", "Wide Infest: how many more fight for you at once.", 2, 0, 20);
            wideInfestSeconds = whole(b, "wideInfestSeconds", "Wide Infest: extra seconds they last.", 15, 0, 3_600);
            echoChain = whole(b, "echoChain", "Echo Chain: how many more enemies the blast jumps to. Damage and range are those of Resonance.", 2, 0, 20);
            hive = number(b, "hive", "Hive: damage of an ally that falls. The range is that of Burst.", 10.0, 0.0, 1_000.0);
            undertow = number(b, "undertow", "Undertow: extra range of Confluence in blocks.", 8.0, 0.0, 48.0);
            undertowHeal = number(b, "undertowHeal", "Undertow: health for every enemy caught.", 2.0, 0.0, 100.0);
            liveWire = number(b, "liveWire", "Live Wire: damage per second to whatever a tendril holds.", 4.0, 0.0, 1_000.0);
            closedLoop = whole(b, "closedLoop", "Closed Loop: FE per second while the charge is full.", 2_000, 0, 20_000_000);
            fusedPower = whole(b, "fusedPower", "FE from the suit for each fusion upgrade, on top of the ichor of tier 4.", 1_000_000, 0, 1_000_000_000);
            fusionPower = whole(b, "fusionPower", "FE for fusing the suit. The chamber holds 32,000,000.", 30_000_000, 0, 32_000_000);
            fusionIchor = whole(b, "fusionIchor", "mB of ichor for fusing the suit, and what the chamber holds.", 16_000, 0, 1_000_000);
            fusionAgainCost = whole(b, "fusionAgainCost", "FE for putting a suit that was taken out into somebody.", 500_000, 0, 32_000_000);
            fusionInput = whole(b, "fusionInput", "FE per tick the fusion chamber takes from cables.", 40_000, 1, 32_000_000);
            fusionCharge = whole(b, "fusionCharge", "FE per tick the fusion chamber charges a suit with.", 10_000, 1, 32_000_000);
            fusionRange = number(b, "fusionRange", "How far from it the fusion chamber still charges you, in blocks.", 6.0, 0.0, 32.0);
            fusionSeconds = whole(b, "fusionSeconds", "Seconds a fusion takes at full speed.", 60, 5, 3_600);
            fusionSwing = whole(b, "fusionSwing", "Percent by which the pressure behind the valves changes.", 35, 0, 90);
            fusionClose = number(b, "fusionClose", "Percent the flows may be apart at full speed.", 8.0, 0.0, 100.0);
            fusionNear = number(b, "fusionNear", "Percent the flows may be apart at half speed.", 20.0, 0.0, 100.0);
            fusionRecover = number(b, "fusionRecover", "Percent of stability that comes back per second at full speed.", 6.0, 0.0, 100.0);
            fusionLoss = number(b, "fusionLoss", "Percent of stability lost per second at half speed.", 2.0, 0.0, 100.0);
            fusionHeavyLoss = number(b, "fusionHeavyLoss", "Percent of stability lost per second when the flows are further apart.", 8.0, 0.0, 100.0);
            fusionLost = whole(b, "fusionLost", "Percent of the FE and ichor used so far that a failed fusion costs.", 50, 0, 100);
        }

        private void silt(ModConfigSpec.Builder b) {
            siltEnergy = whole(b, "siltEnergy", "FE the suit holds.", 4_000_000, 1_000, 1_000_000_000);
            siltReserve = whole(b, "siltReserve", "Reserve Cell: extra FE this suit holds.", 2_000_000, 0, 1_000_000_000);
            implantCost = whole(b, "implantCost", "FE the nanobot fabricator needs to make a SILT and implant it. The machine holds 4,000,000.", 4_000_000, 0, 4_000_000);
            implantAgainCost = whole(b, "implantAgainCost", "FE for implanting a SILT that was taken out.", 400_000, 0, 4_000_000);
            fabricatorInput = whole(b, "fabricatorInput", "FE per tick the nanobot fabricator takes from cables.", 10_000, 1, 4_000_000);
            fabricatorCharge = whole(b, "fabricatorCharge", "FE per tick the nanobot fabricator charges a SILT with.", 10_000, 1, 4_000_000);
            fabricatorRange = number(b, "fabricatorRange", "How far from it the nanobot fabricator still charges you, in blocks.", 4.0, 0.0, 32.0);
            siltDeploy = whole(b, "siltDeploy", "FE from the implant for deploying the suit.", 30_000, 0, 1_000_000);
            siltHit = whole(b, "siltHit", "FE for every point of damage that hits the suit.", 300, 0, 100_000);
            nanobots = whole(b, "nanobots", "How many units of nanobots the suit is made of.", 1_000, 1, 1_000_000);
            nanobotShare = number(b, "nanobotShare", "Percent of the damage that still would hurt you that they absorb.", 60.0, 0.0, 100.0);
            nanobotsPerPoint = number(b, "nanobotsPerPoint", "Units lost for each point of damage they absorb.", 20.0, 0.0, 100_000.0);
            nanobotsPerSecond = number(b, "nanobotsPerSecond", "Units rebuilt per second, deployed or not.", 10.0, 0.0, 100_000.0);
            nanobotCost = whole(b, "nanobotCost", "FE for each unit that is rebuilt.", 500, 0, 1_000_000);
            nanobotWait = whole(b, "nanobotWait", "Seconds after the last hit until they rebuild.", 5, 0, 600);
            nanobotsScattered = whole(b, "nanobotsScattered", "Units a sonic boom scatters.", 300, 0, 1_000_000);
            siltFlyer = new Flyer(whole(b, "siltWorn", "FE per tick for wearing it.", 40, 0, 100_000),
                    whole(b, "siltLaunchCost", "FE for a jump start.", 8_000, 0, 1_000_000),
                    whole(b, "siltHoverCost", "FE per tick while hovering.", 120, 0, 100_000),
                    whole(b, "siltFlyCost", "FE per tick while flying.", 240, 0, 100_000),
                    whole(b, "siltBoostCost", "FE per tick while boosting.", 800, 0, 100_000),
                    number(b, "siltHoverSpeed", "Blocks per second while hovering.", 8.0, 1.0, 40.0),
                    number(b, "siltFlySpeed", "Blocks per second while flying.", 26.0, 1.0, 80.0),
                    number(b, "siltBoostSpeed", "Blocks per second while boosting.", 46.0, 1.0, 120.0),
                    whole(b, "siltDustCost", "Dust: FE per tick.", 500, 0, 100_000),
                    number(b, "siltDustDamage", "Dust: damage every half second.", 10.0, 0.0, 1_000.0),
                    number(b, "siltDustMost", "Dust: damage after staying on the same target.", 16.0, 0.0, 1_000.0),
                    number(b, "siltDustRange", "Dust: how far it reaches, in blocks.", 24.0, 4.0, 128.0),
                    number(b, "siltDustHeat", "Dust: heat per tick. The suit cools by 0.5 per tick, and it overheats at 100.", 1.3, 0.0, 100.0));
            siltDustReserve = whole(b, "siltDustReserve", "Dust: nanobots used up per second.", 20, 0, 1_000_000);
            siltDustSlow = whole(b, "siltDustSlow", "Dust: level of Slowness for what it hits. 0: none.", 2, 0, 10);
        }

        private void starling(ModConfigSpec.Builder b) {
            starlingEnergy = whole(b, "starlingEnergy", "FE the suit holds.", 1_600_000, 1_000, 1_000_000_000);
            starlingReserve = whole(b, "starlingReserve", "Reserve Cell: extra FE this suit holds.", 800_000, 0, 1_000_000_000);
            starlingWorn = whole(b, "starlingWorn", "FE per tick for wearing it.", 15, 0, 100_000);
            starlingWelding = whole(b, "starlingWelding", "FE per tick the gantry needs to weld it. A section takes 400 ticks.", 500, 0, 2_000);
            callingCost = whole(b, "callingCost", "FE from the suit for calling it.", 25_000, 0, 1_000_000);
            flight = flag(b, "flight", "Allow flying.", true);
            hoverSpeed = number(b, "hoverSpeed", "Blocks per second while hovering.", 6.0, 1.0, 40.0);
            flySpeed = number(b, "flySpeed", "Blocks per second while flying.", 20.0, 1.0, 80.0);
            boostSpeed = number(b, "boostSpeed", "Blocks per second while boosting.", 36.0, 1.0, 120.0);
            sinkSpeed = number(b, "sinkSpeed", "Blocks per second on the way down without power.", 8.0, 1.0, 20.0);
            hoverCost = whole(b, "hoverCost", "FE per tick while hovering.", 80, 0, 100_000);
            flyCost = whole(b, "flyCost", "FE per tick while flying.", 160, 0, 100_000);
            boostCost = whole(b, "boostCost", "FE per tick while boosting.", 500, 0, 100_000);
            launchCost = whole(b, "launchCost", "FE for a jump start.", 5_000, 0, 1_000_000);
            lowPower = whole(b, "lowPower", "Percent of the energy at which it starts to warn.", 20, 0, 100);
            lastPower = whole(b, "lastPower", "Percent of the energy at which boosting stops.", 8, 0, 100);
            cutterDamage = number(b, "cutterDamage", "Laser: damage every half second.", 8.0, 0.0, 1_000.0);
            cutterMost = number(b, "cutterMost", "Laser: damage after staying on the same target.", 12.0, 0.0, 1_000.0);
            cutterWarmUp = number(b, "cutterWarmUp", "Laser: seconds on the same target until then.", 2.0, 0.0, 60.0);
            cutterRange = number(b, "cutterRange", "Laser: how far it reaches, in blocks.", 48.0, 4.0, 128.0);
            cutterCost = whole(b, "cutterCost", "Laser: FE per tick.", 300, 0, 100_000);
            cutterHeat = number(b, "cutterHeat", "Laser: heat per tick. The suit cools by 0.5 per tick, and its vents open at 100.", 1.5, 0.0, 100.0);
            cutterVent = number(b, "cutterVent", "Laser: seconds the vents stay open.", 3.0, 0.0, 60.0);
            starlingFlyer = new Flyer(starlingWorn, launchCost, hoverCost, flyCost, boostCost, hoverSpeed, flySpeed, boostSpeed, cutterCost, cutterDamage, cutterMost, cutterRange, cutterHeat);
        }
    }

    /** Looks: each player's own. */
    public static final class Client {
        public final ModConfigSpec.BooleanValue cameraCuts;
        public final ModConfigSpec.BooleanValue flightRoll;
        public final ModConfigSpec.DoubleValue shake;
        public final ModConfigSpec.BooleanValue plainBars;
        public final ModConfigSpec.BooleanValue lessFlashing;
        public final ModConfigSpec.BooleanValue nodeWaves;
        public final ModConfigSpec.DoubleValue nodeWaveRange;

        private Client(ModConfigSpec.Builder b) {
            cameraCuts = flag(b, "cameraCuts", "Show the gantry scenes from outside.", true);
            flightRoll = flag(b, "flightRoll", "Tilt the view when you fly a curve in the STARLING.", true);
            shake = number(b, "shake", "Strength of camera shake. 0 = off.", 1.0, 0.0, 2.0);
            plainBars = flag(b, "plainBars", "Plain bars with numbers instead of the living display.", false);
            lessFlashing = flag(b, "lessFlashing", "Softer flashes and pulses.", false);
            nodeWaves = flag(b, "nodeWaves", "Show small waves between sculk nodes that move something.", true);
            nodeWaveRange = number(b, "nodeWaveRange", "Nodes farther apart than this show no wave, in blocks. They still move everything.", 16.0, 1.0, 64.0);
        }
    }

    public static final Synced SYNCED;
    public static final ModConfigSpec SYNCED_SPEC;
    public static final Client CLIENT;
    public static final ModConfigSpec CLIENT_SPEC;

    static {
        Pair<Synced, ModConfigSpec> synced = new ModConfigSpec.Builder().configure(Synced::new);
        SYNCED = synced.getLeft();
        SYNCED_SPEC = synced.getRight();
        Pair<Client, ModConfigSpec> client = new ModConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();
    }

    private static ModConfigSpec.DoubleValue number(ModConfigSpec.Builder b, String name, String comment, double value, double min, double max) {
        return b.comment(comment).translation("scultech.config." + name).defineInRange(name, value, min, max);
    }

    private static ModConfigSpec.IntValue whole(ModConfigSpec.Builder b, String name, String comment, int value, int min, int max) {
        return b.comment(comment).translation("scultech.config." + name).defineInRange(name, value, min, max);
    }

    private static ModConfigSpec.BooleanValue flag(ModConfigSpec.Builder b, String name, String comment, boolean value) {
        return b.comment(comment).translation("scultech.config." + name).define(name, value);
    }

    /** Counts up when a default changes. */
    static final int VERSION = 4;

    /**
     * A file keeps the values it was written with. Those that still are the old default move on to the new one, those somebody chose stay.
     * A file without a version is as old as version 1, and so is a new one until it was read once, which changes nothing in it.
     */
    public static boolean update() {
        int from = SYNCED.version.get();
        if (from >= VERSION) return false;
        if (from < 2) moved(SYNCED.growthIchor, 1_000, 4_000);
        if (from < 3) {
            moved(SYNCED.dustSeconds, 1.5, 10.0);
            moved(SYNCED.dustCooldown, 12, 40);
        }
        if (from < 4) {
            moved(SYNCED.gripRange, 3.5, 4.25);
            moved(SYNCED.swiftClimbGrip, 5.0, 6.0);
        }
        SYNCED.version.set(VERSION);
        return true;
    }

    private static <T> void moved(ModConfigSpec.ConfigValue<T> value, T old, T now) {
        if (!value.get().equals(old)) return;
        SculTech.LOGGER.info("Config: {} was the old default {}, now {}", value.getPath(), old, now);
        value.set(now);
    }

    private static void loaded(ModConfigEvent.Loading event) {
        if (event.getConfig().getSpec() != SYNCED_SPEC || event.getConfig().getFullPath() == null) return; // what a server sent is not ours
        if (update()) SYNCED_SPEC.save();
    }

    static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfig::loaded);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SYNCED, SYNCED_SPEC);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, CLIENT_SPEC);
    }

    private ModConfig() {}
}
