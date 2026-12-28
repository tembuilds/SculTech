# Phase 8: modules

Status: **approved and built on 2026-12-26.**

The Rivet keeps 3 module places, the Starling 5. No module twice in one suit. Installed on the Gantry Pad, as today.

## 1. Existing modules on the Starling
| Module | On the Rivet | On the Starling |
|---|---|---|
| Focus Lens | Arc lance +3 damage, charged +6 | Laser +3 damage |
| Shock Plating | Melee attackers take 3 damage and are pushed back, 500 FE | same |
| Cooling Vents | Heat cools 2 times as fast | same: the laser fires 10 s without a break instead of 5 |
| Servo Boosters | +20% walking speed | same, on foot only |
| Leap Jets | One more leap in mid-air | **Does not fit.** It extends the servo leap. The Starling has no servo leap, it flies |
| Reserve Cell | +100,000 FE | +800,000 FE |
| Solar Skin | +10 FE/t in daylight | **Changed: +40 FE/t.** With 10 it does not even cover the 15 FE/t for wearing it |
| Boring Gauntlet | Mines 3x3, 200 FE for each extra block | same |
| Sealed Helmet | Breathe under water and swim at full speed | Breathe under water. It swims at normal speed anyway |
| Ore Scanner | Sneak + R shows ores | same, on foot only: in flight R is always the laser |

## 2. New, only for the Starling
| Module | Built around | What it does | FE | Made from: blank module and |
|---|---|---|---|---|
| **Overdrive Thrusters** | Flight | Boost 48 blocks/s instead of 36 | Boost 800 per tick instead of 500 | 2 thrusters, 2 breeze rods |
| **Quarry Lens** | Laser | Hold a pickaxe: the laser mines, up to 24 blocks away, as fast as that pickaxe does on the ground, also in flight and under water | the laser's 300 per tick | cutter emitter, diamond pickaxe |
| **Shrike Fins** | Flying parts | Adds two fins to your back. They fly off and strike whoever fights you, within 10 blocks: together 5 damage each second (players 3) | 1,000 per hit | 2 homing chips, 2 thrusters, 2 cindersteel plates |
| **Reflex Beacon** | Flying parts | The parts arrive in 2 s instead of 4 and protect you fully from the moment they set off. When a hit leaves you at 3 hearts or less, the Starling comes by itself | 25,000 per call, as today | 4 homing chips, compass |

- **Quarry Lens:** without a pickaxe in hand the laser breaks nothing, as today. Drops, enchantments and wear are those of the pickaxe. Nothing that it cannot harvest, nothing in protected areas. Mining does not heat the laser. With the Boring Gauntlet it takes 3x3.
- **Shrike Fins:** they go for creatures that attacked you or that you hit in the last 5 s, if they can see them. Never pets, villagers, team mates or the target of your laser. Your sword does full damage right after them. The fins are only drawn, so they cannot get lost.
- **Reflex Beacon:** by itself it comes at most once every 30 s, and not within 30 s after you sent it away. It does not come if you wear or carry a Rivet, if a symbiote lives in you, if your armour would drop or is cursed, or if the suit has less than 25,000 FE.
- One charge gives 98 s and 4.7 km of overdrive (normal boost: 155 s and 5.6 km), or 4 minutes of mining on foot. Overdrive is faster, but does not get as far.

## 3. New, for both suits
| Module | What it does | FE | Made from: blank module and |
|---|---|---|---|
| **Long Arm** | Extended reach: +3 blocks for mining, building and using (4.5 to 7.5), +1 for hits (3 to 4, not with spears) | none, but the suit needs power | 2 servos, ender pearl |
| **Gyro Frame** | Mine by hand at full speed in the air and under water (without it a fifth, swimming a twenty-fifth) | none, but the suit needs power | compass, nautilus shell, servo |
| **Magnet Coil** | Items and experience within 8 blocks fly to you. Not what you threw away, and only what you have room for. Sneak to stop it | 10 per tick while it pulls | 2 copper coils, iron block |
| **Deflector** | An arrow or other projectile bounces off, at most one every 2 s | 1,000 each | shield, 2 wind charges |

## 4. Tooltip
Below its kind, every module says which suits it fits: "Fits: Rivet, Starling", "Fits: Rivet" or "Fits: Starling". "Rivet only." goes out of the text of the Leap Jets.
In the gantry a module that does not fit cannot be put in, as today.

## 5. Also
- For each: icon, marks on the hologram (Rivet orange, Starling violet), recipe, JEI, guide text, creative tab, all numbers in the config, game tests.
- Guide: the page "Modules" stays, two new ones: "For Starling" and "For Both Suits".
- Old modules, suits and worlds stay as they are.
- 18 modules in all: 14 fit the Rivet, 17 the Starling.

## 6. For the build (not for the player)
- New modules at the end of `SuitModule` (sent by ordinal, saved by name). `Hologram.pieces` has two switches that need them. Kinds: Overdrive mobility; Shrike, Deflector combat; the rest utility.
- Overdrive: `Flight.speed`, `cost` and `price` take the player; HUD, `FlightControl` and guide ask the same functions. Config as additions: +12 blocks/s, +300 FE/t. Look at new land at that speed: chunks may not keep up.
- Quarry Lens: progress on the server in `Cutter.tick` (Pre), as `getDestroyProgress` without the factors for air and water. Check pickaxe tag, `canHarvestBlock`, `mayInteract`, `blockActionRestricted`, 24 blocks; reset on another block, state or tool. Cracks under an id of their own, cleared at the end. `gameMode.destroyBlock`, then the particles to the player as the Boring Gauntlet sends them. 5 ticks between blocks, in creative too. Hand the hit side to the Boring Gauntlet, whose own look only reaches as far as the arm. No heat while mining; creatures and bare walls heat as today. The guide's "Breaks no blocks" changes.
- Shrike Fins: an own list (entity, time, 100 ticks) in `Motion`, both directions, without the fins' own hits. `Aim.hurtable`, `isAlliedTo`, pets as in `Brood.mayHurt`, line of sight. Strike only at `damageCooldownTime` <= 10 and put that value back afterwards. Own damage type without knockback, through `AbilityServer.hurt`. FE only for a hit that landed. Own small model on the back, not a ninth `Piece`; new `Show` kind at the end.
- Reflex Beacon: same scene with rate x2, also in `turnAround`. Trigger in `LivingDamageEvent.Post`, not in creative. No flag in `Home`: an automatic call loads the pad and ends silently if the suit there lacks the module. It never goes through `mayPutOn`, which would arm the dropping of armour. `share` and `fall` count as full while it comes. The 30 s start at each automatic try, at sending home and at turning around. The 2 s start when the home is loaded.
- Long Arm: both interaction range attributes in `FormAttributes`. Gyro Frame: `PlayerEvent.BreakSpeed` on both sides, both factors, only with power (the own client knows it from `Vitals`).
- Magnet Coil: server; skips pickup delay, items for others, own throws, a full inventory and `PreventRemoteMovement`. Range for experience must beat vanilla's weak 8 blocks.
- Deflector: small mixin on `Entity.deflection` for players instead of the impact event, which clients also fire and which names only the first one hit. Shulker bullets burst. Explosions beside you still hurt.
- Solar Skin needs a second config value and a tooltip with both numbers, like the Reserve Cell.
