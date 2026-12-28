# V6: the nanobot suit

Status: **approved on 2026-12-27** as written, under the name SILT. All phases are built, see the end of this file.
Replaces the nanobot plan in DESIGN.md 4.3 and 4.4 (nanite vat, four-arm gantry, holes in the suit).

The name is SILT. All numbers go into the config unless section 7 says otherwise.

## 1. Name and look
| Name | Why |
|---|---|
| **SILT** (recommended) | Fine grains that flow and settle into a solid layer. One short word, like RIVET |
| **MOTE** | One speck of dust. The suit is billions of them |
| **UNDERTOW** | It comes from inside you and pulls back in |

- **Body:** smooth slate grey, no plates, screws, fins or thrusters. Darker graphite bands follow the muscles.
- **Surface:** single pixels wander along the bands, slowly at rest, faster in flight and after a hit.
- **Lights:** lime. RIVET is amber, STARLING violet, sculk cyan. A thin forked seam runs from the breastbone over the shoulders. No round chest light.
- **Face:** blank. A few light pixels gather into two eyes where you look and drift apart when you stand still.
- **Not a symbiote:** grey instead of black, square grains instead of veins, no claws or tendrils.
- **Reserve:** full, the suit has raised shoulders, forearms and calves. As it runs low they sink in and the surface gets coarser. At zero a thin dark layer is left, still closed everywhere.
- **Flight:** no nozzles. Grains stream off palms, soles and back.
- **Paint:** primary = body, secondary = bands, emissive = lights.

## 2. Stats
| | RIVET | STARLING | SILT |
|---|---|---|---|
| Armour / toughness / reduction | 20 / 8 / 30% | 20 / 12 / 50% | 20 / 16 / 50%, plus the reserve |
| Taken from a hit of 20 | 5.6 | 3.6 | 1.3, with an empty reserve 3.3 |
| Energy | 200,000 FE | 1,600,000 FE | 4,000,000 FE |
| While worn | 5 FE/t | 15 FE/t | 40 FE/t, retracted 0 |
| Per point of damage | 200 FE | 200 FE | 300 FE, plus rebuilding the reserve |
| Melee / walking / mining | +4 / -10% / +25% | +6 / +10% / +50% | +8 / +20% / +75% |
| Knockback resistance | 50% | 40% | 50% |
| Fall damage | 12 blocks more | none with power | none with power |
| Put on | on the gantry, 6 s, later from your back, 1 s | called from its pad, 4 s, 25,000 FE | anywhere, 2 s, 30,000 FE |
| Hover | | 6 blocks/s, 80 FE/t | 8 blocks/s, 120 FE/t |
| Fly | | 20 blocks/s, 160 FE/t | 26 blocks/s, 240 FE/t |
| Boost | | 36 blocks/s, 500 FE/t | 46 blocks/s, 800 FE/t |
| Laser, every half second | | 8 to 12 damage, 48 blocks, 300 FE/t | 10 to 16 damage, 64 blocks, 500 FE/t |
| Laser until it overheats | | 5 s | 6 s |
| Module places | 3 | 5 | 7 |
| A full charge lasts, on foot / flying | 33 min / - | 89 min / 7.6 min (9 km) | 83 min / 12 min (19 km) |

**Reserve:** 1,000 units, shown in the HUD beside the energy.
- Absorbs 60% of what would still hurt you, 20 units per point. Full, it takes 50 points (25 hearts).
- Rebuilds 10 units per second for 500 FE each, from 5 s after the last hit, also while retracted. Empty to full: 100 s, 500,000 FE.
- Death leaves 20% of it, as with a symbiote's ichor. A sonic boom cuts the power for 2 s, as today, and scatters 300 units.
- At 0 FE it absorbs nothing and does not rebuild. The suit stays closed and is dead weight, like the others.

**Keys** stay as they are: G deploy and retract, R laser, V boost, Sneak + V lamp. In flight G says "Land first".

**Armour** stays on when you deploy: the swarm stores all four pieces in the implant and puts them back when it retracts. This works with a full inventory and with cursed pieces. Stored armour does not protect. On death it is back in its slots before anything drops.

## 3. Making it
| Step | Where | From | Gives | FE |
|---|---|---|---|---|
| 1 | Ichor Geode | 3,000 mB ichor, 10 min | Lattice Crystal | 0 |
| 2 | Crafting | Lattice Crystal, 2 logic boards, cindersteel plate | 2 Layered Wafers | 0 |
| 3 | Die Press | Layered Wafer, 20 s | Nano Wafer | 200,000 |
| 4 | Laser Focuser | 2 Nano Wafers, 2 homing chips, shulker shell, 37.5 s | Nanobot Canister | 1,500,000 |
| 5 | Laser Focuser | as today | Star Core | 3,000,000 |
| 6 | Crafting | 2 Star Cores, 2 Nano Wafers, 4 netherite ingots, cutter emitter | SILT Core | 0 |
| 7 | Nanobot Fabricator | SILT Core, 4 canisters, 8 cindersteel plates, 4 thrusters, 20 s | the implant, in you | 4,000,000 |

**Nanobot Fabricator:** gantry pad, 2 homing chips, 2 thrusters, cutter emitter, 3 cindersteel plates. 310,800 FE with its parts, once.

| In all | STARLING | SILT |
|---|---|---|
| **FE to make** | 6,306,400 | **19,348,400** (3.1 times) |
| With the first charge | 7,906,400 | 23,348,400 |
| Four dynamos on blue ice, making only | 11 min | 34 min |
| Nether stars | 1 | 2 |
| Netherite scrap | 18 | 29 |
| Echo shards | 4 | 4 |
| Shulker shells | 0 | 4 |
| Ichor | 0 | 15,000 mB (75 zombies beside a cradle) |
| Cindersteel plates | 36 | 26 |
| Iron ingots | 55 | 72 |
| Growing time | 0 | 50 min in one Geode, 10 min in five |

Few basic materials, many steps. New compared to the STARLING: a trip to the End, the Ichor Geode, a second Wither.

## 4. Modules
Seven places, none twice. 16 of the 18 existing modules fit.

**Do not fit:**
- **Leap Jets:** extend the servo leap of the RIVET. This suit flies.
- **Strike Fins:** two solid fins, on a suit without solid parts. The Swarm does their job.

**Fit, with other numbers:**
| Module | On the SILT |
|---|---|
| Focus Lens | Laser +3 damage |
| Cooling Vents | Laser runs 17 s instead of 6 |
| Reserve Cell | +2,000,000 FE |
| Solar Skin | +80 FE/t in daylight |
| Overdrive Thrusters | Boost 58 blocks/s for 1,100 FE/t |
| Reflex Beacon | Deploys in 1 s instead of 2, and by itself when a hit leaves you at 3 hearts or less |

**Fit unchanged:** Shock Plating, Servo Boosters, Boring Gauntlet, Sealed Helmet, Ore Scanner, Quarry Lens, Long Arm, Gyro Frame, Magnet Coil, Deflector.

**New, only for the SILT:**
| Module | What it does | Costs to use | Made from: blank module and | FE to make |
|---|---|---|---|---|
| **Nanoforge** | With an empty hand. Hit: a blade, 10 damage at sword speed (netherite sword: 8). Mine: a pickaxe as good as netherite. Hold use: a shield that stops hits from the front | 200 FE per hit or block. Shield: 10 reserve per point stopped | 2 Nano Wafers, diamond sword, diamond pickaxe, shield | 468,800 |
| **Adaptive Plating** | Each hit of the same kind hurts 10% less than the last, up to 40%. Another kind, or 20 s without a hit, starts anew. Kinds: melee, projectile, fire, explosion, magic, other | 1,000 FE per step | 2 Nano Wafers, 2 cindersteel plates | 557,200 |
| **Swarm** | Sneak + R: grains attack up to 5 enemies within 10 blocks, 4 damage a second for 6 s. Never pets, villagers or team mates | 250 reserve, 20,000 FE, every 20 s | Nanobot Canister, 2 homing chips | 1,978,400 |
| **Reconstruction** | A killing blow leaves you at 3 hearts. A totem in your hand goes first | 600 reserve, 500,000 FE, every 10 min | Nanobot Canister, totem of undying | 1,973,600 |
| **Spare Swarm** | Reserve 1,500 instead of 1,000 | rebuilding it | 2 Nanobot Canisters | 3,923,200 |

- Sneak + R with both Swarm and Ore Scanner: Swarm if an enemy is within its range, else the scan.
- **Putting one in:** a drone lifts the module over the table, the swarm climbs over it, takes it apart and flows back into you. A ring of light runs through the suit from there, with a flash and a deep hum.

## 5. Implanting
The Fabricator is two blocks long, like a bed, in the look of the gantry pad: dark iron, copper edge, light ring. Four drones sit on a rail at the head.

1. Place it, connect FE. It takes 10,000 FE/t and holds 4,000,000.
2. Put in the SILT Core, 4 canisters, 8 cindersteel plates and 4 thrusters, by hand or pipe.
3. Take off any RIVET or STARLING and put it away, and let your symbiote go. Your armour can stay on.
4. When all 4,000,000 FE are there, use the table to lie down. If something is missing, it says what.
5. **0 to 3 s:** light bands close over you, the drones take off.
6. **3 to 15 s:** the drones circle you. Their beams draw grains out of the canisters and build a shell of them around you, ring by ring, from the feet up.
7. **15 to 18 s:** the shell comes apart, streams to your breastbone and sinks in. No wound, no blood, no damage.
8. **18 to 20 s:** the drones land, the light under your chest beats twice, the HUD starts.
9. Only in the last tick the materials and the FE are used up and you have the implant, with 0 FE. The table charges you from then on.

You can look around meanwhile. Sneak to stop.

| It is interrupted by | Result |
|---|---|
| Damage, sneaking, being moved, logout, dimension change, death, server stop | Nothing has changed in you. Materials and FE are still in the table |
| Power loss | Hardly possible, since all FE is there before it starts. Otherwise the same |
| Broken table | The materials drop. The table item keeps its FE |
| Server crash | Either all in the table or all in you, never both |

**Afterwards the table is this suit's gantry.** Use it with the implant in you: hologram, three colours, modules, charge. It charges you at 10,000 FE/t within 4 blocks (gantry pad 5,000). The sculk coil works too, also while retracted.

**Taking it out:** a button in the same screen, 10 s, free. The implant lands in the table as an item, with modules, colours, energy and reserve. The same interruptions apply. Putting it back in, into you or somebody else: 10 s, 400,000 FE, no materials.

## 6. Please decide
1. **Name:** SILT, MOTE or UNDERTOW?
2. **Other suits with the implant in you:** I would not allow RIVET and STARLING meanwhile. G then always means one suit. They stay on their pads and work again once the implant is out. The old design allowed them while the nanobots are hidden.
3. **Your spec breaks off** at "never lose or duplicate the". I read it as: the implant, its modules, colours and energy, your armour and the materials. Did more come after it?

## 7. For the build (not for the player)
- **Order:** phase 2 brings the data (form type, implant, saving) with the table, or nothing could be implanted. Phase 3 the suit, 4 modules, 5 recipes, guide, JEI, advancements. Until 5 the parts come from the creative tab.
- `FormType`, `SceneType`, `SuitModule`: new entries only at the end, they are sent by ordinal. `Host.NANITES` exists already, and `Forms.wear`, `host` and `bond` know it. `SuitModule.MOST` becomes 7. `GantryScreen:473` compares `slots(kind)` with `MOST` and means the STARLING: that breaks, change it first.
- About 90 places ask for `FormType.STARLING`. Before adding anything split them into questions (`flies()`, `hasLaser()`, `calledFromAfar()`), all tests passing, then add the new kind.
- **Implant:** an attachment of its own (saved, `copyOnDeath`, never synced): item, reserve, armour by slot. Not the wardrobe: `unstow`, `handOut`, `bare`, `clear` and sneak + G would hand it out. Energy moves to `Vitals` while deployed, as with the others.
- Reserve: exact in `Vitals`, five steps in `FormState` for everybody else. `FormState.STREAM_CODEC` has 11 fields already, combine some.
- Armour: move each stack in one tick, never copy. In `Forms.died` back into the slots before the drops, so that keepInventory and Curse of Vanishing work as in vanilla. `FormEvents.sweep` must store what slips in, not drop it. Hardcore: the implant drops.
- **Scenes:** IMPLANT 400 and EXTRACT 200 (NEUTRAL, clamped), DEPLOY 40 (ON), RETRACT 20 (OFF). Damage ends the first two in `LivingDamageEvent.Post`. Lying is a pose of the scene, not vanilla sleep: no spawn point, no skipped night.
- **Crash:** the core gets its id when the procedure starts. Finish: slots empty, implant set, player saved in the same tick; a table that finds its core's id in an online player deletes core and materials. Taking out: the player keeps a receipt (table, id) until the chunk was saved, and gets the implant back at login if the table does not have it.
- Slots are locked for hands and pipes while a procedure runs. FE is reserved, not used, until the last tick.
- **No skin:** our own closed body, wide and slim, instead of covers over the skin. `overrideModelPartVisibility(limb, false)` takes hat, jacket and sleeves along. Collars at neck, shoulders and hips overlap inside the body. Per limb the skin goes when the front has passed it. Test each pose: walking, sneaking, swimming, crawling, riding, gliding, sleeping, bow, crossbow, trident, spear, shield, map, dead.
- Spreading: `entityCutoutDissolve` with a mask in 2x2 pixel blocks, distance from the breastbone, as `SymbioteTypes`. Moving surface: frames painted by a tool in `tools/`, chosen by age. `lessFlashing` slows it down.
- First person: `hidesArm` true, both arms, also with a map.
- Sounds: worked out by the mod like `FlightSynth`, grains of filtered noise over a low hum.
- `Forms.room` and `charge` learn about the retracted implant; the coil then needs nothing else. FE per point of damage is a constant today, it becomes one per suit.
- Nanoforge: `BreakSpeed` and `HarvestCheck` on both sides, blade through the attributes, shield before `FormDamage.taken`. A chest or door in view opens as usual, no shield then.
- Reconstruction: beside `FormDamage.secondHeart`, same priority. Swarm: targets as `Shrike` and `Brood.mayHurt`.
- Cost test beside `data_starling_chain`: 19,348,400 FE.
- Laser heat 1.3 per tick (STARLING 1.5): 6 s, with Cooling Vents 17 s.
- Fixed in the code: scene lengths, module places.

## 8. Built so far
**Phase 2, the table (2026-12-27).** How it works inside: `docs/notes/silt.md`.
- Nanobot Fabricator, SILT Core, Nanobot Canister, SILT Implant. No recipes before phase 5: creative tab, `/give`, or `/scultech host silt`.
- Lying down, the procedure (20 s, again 10 s), removal (10 s), every kind of interruption, painting, modules, charging, pipes and cables.
- Decided while building: no recipe pages in the guide before phase 5. The table does not give the implant to hoppers. While someone lies on it nothing goes in or out.
- A player who lies there is drawn without armour, cape and held items, so that the swarm lies on them and not under the armour. They still wear it.

**Phase 3, the suit (2026-12-27).** How it works inside: `docs/notes/silt.md`.
- Deploying and retracting anywhere with the form key, armour stored meanwhile, all stats of section 2, the reserve, flight, boost, laser, charging at the table and the coil.
- The look of section 1 on wide and slim bodies, in first and third person. HUD, plain bars, hints, own sounds, two guide pages.
- Decided while building: the reserve is a picture in the middle of the dial and a percentage in the window; heat has only its scale on the dial and a thin line. Retracted, the hint shows the charge and the nanobots that are left.
- They can walk and fight while it comes out. The view closes to a slit for about half a second.
- The skin below is swapped for a dark one while it is out, so that not even another mod that draws the body shows skin.

**Phase 4, the modules (2026-12-27).** How it works inside: `docs/notes/upgrades.md`.
- 16 of the 18 old modules fit, with the numbers of section 4. Leap Jets and Strike Fins do not.
- Nanoforge, Adaptive Plating, Swarm, Reconstruction, Spare Swarm: rules, looks, sounds, HUD, icons, guide page.
- A module that is taken in sends a ring of light through the body, with a flash and a hum.
- Decided while building: the Nanoforge needs no key to change tools, it looks at what is hit. Its blade has no sweep attack. The shield does not slow down. The Quarry Lens still wants a pickaxe in the hand. With an enemy in range Sneak + R is always the Swarm, also while it recharges, never a scan. A Swarm that is out goes on if the suit retracts.
- Making one: the prices of section 4 count whole crafts. On the average of many, four modules take 4,200 FE less.
- Stopping a hit costs FE before Reconstruction is paid, so a monstrous blow (thousands of damage) can use up what it needs.
