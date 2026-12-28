# V5 phase 6: new machines

Status: **built on 2026-12-27**, approved on 2026-12-26, with two answers: "sculk generator" was a typo, so only cradles catch kills; a full growth stays at 4,000 mB.

For scale: a Thermal Dynamo makes 40 FE/t, 120 on blue ice. One zombie gives 100 mB today, 200 after this update.

## 1. Machines
| Machine | What it does | Uses | Gives | When you get it |
|---|---|---|---|---|
| **Symbiote Generator** | A symbiote runs in a spinning wheel | Nothing, or 1 mB ichor per tick | 40 FE/t unfed, 240 FE/t fed, up to 480 with upgrades | After your first cradle and Flux Core |
| **Laser Focuser** | Burns the Star Core together at one point | 2,000 FE/t for 75 s = 3,000,000 FE (today 1,500,000 in the Die Press) | 1 Star Core | After the Nether and a Cutter Emitter, right before the STARLING |
| **Ichor Geode** | Grows the crystal you choose | Ichor, see 2. No FE | The material | After the first ancient city |
| **Core Drill** | Brings up random ores, breaks no blocks | 200 FE/t, 30 s each = 120,000 FE | 1 ore block | After the Nether |

| Recipe | Made from |
|---|---|
| Symbiote Generator | 2 resonant membranes, 2 copper coils, 2 iron plates, 2 glass, flux core |
| Laser Focuser | cutter emitter, 2 flux cores, logic board, 3 cindersteel plates, 2 tinted glass |
| Ichor Geode | 3 amethyst blocks, 2 resonant membranes, 2 bone blocks, echo shard, cauldron |
| Core Drill | 3 diamonds, 2 cindersteel plates, 2 servos, flux core, logic board |

- **Symbiote Generator:** takes any grown symbiote and gives it back unchanged, upgrades included. Each upgrade it has learned adds 10% to the fed rate, up to double. FE leaves through one marked face only. Every other face takes ichor and opens the machine. Fed, one zombie is worth 48,000 FE; a piece of coal is 64,000.
- **Laser Focuser:** takes the same items as today: 4 cindersteel plates, 4 flux cores, 1 nether star, put in directly. The Star Core leaves the Die Press, and the Dormant Star Core can no longer be crafted. One you already have still works in the Focuser. Beam and items are visible while it works.
- Without enough FE, the Focuser and the Drill pause and keep their progress.

## 2. What the resource machines make
| Ichor Geode | Ichor | Time |
|---|---|---|
| Amethyst shard, quartz, redstone, glowstone dust | 100 mB | 1 min |
| Lapis | 150 mB | 1.5 min |
| Emerald | 1,000 mB | 8 min |
| Diamond | 1,500 mB | 10 min |
| Echo shard | 2,000 mB | 15 min |

| Core Drill | Chance | About per hour |
|---|---|---|
| Copper, iron | 34% each | 41 each |
| Redstone | 14% | 17 |
| Gold | 10% | 12 |
| Lapis | 5% | 6 |
| Diamond | 2% | 2 |
| Emerald | 1% | 1 |

- Both lists are data files, so a datapack can add, change or remove entries.
- No coal: one coal gives up to 192,000 FE, more than the 120,000 it would cost. No ancient debris: the Nether stays worth the trip.
- Both work with pipes and sculk nodes, and stop when the output is full.

## 3. Ichor from kills
- **Twice as much:** 40 mB instead of 20 for each point. Points are the creature's experience or a quarter of its health, whichever is more. At most 100 points per kill, as today.

| | Cow | Zombie | Enderman | Blaze | Ravager | Wither | Warden |
|---|---|---|---|---|---|---|---|
| Today | 20–60 | 100 | 100 | 200 | 400 | 1,000 | 100 |
| New | 100–120 | 200 | 400 | 400 | 1,000 | 3,000 | 4,000 |

- All blocks within 8 blocks share a kill equally. If one is full, its share goes to the others.
- Today a kill by a symbiote wearer counts twice beside a cradle: fully for the symbiote and fully for the cradle. New: half each. With the doubled amount, a zombie still gives both what they get today.
- Pouring in your own experience stays at 20 mB per point. A broken cradle gives back 1 point per 40 mB instead of 20, or kills would double your experience.
- Amount and radius are set separately for each kind of block.

## 4. Tanks
| | Ichor Tank | Fluid Tank |
|---|---|---|
| Holds | 16,000 mB, only ichor | 16,000 mB, anything except ichor |
| Look | Sculk and bone | Iron and copper |
| Made from | 4 bone blocks, 4 glass, resonant membrane | 4 iron plates, 4 glass, cauldron |

- The rule holds for buckets, bottles, pipes, nodes, machines and other mods' pipes. What is refused stays where it was.
- Level and fluid show through the glass, the exact amount when you look at the tank and in the tooltip.
- Broken and picked up, a tank keeps its contents.

## 5. Please decide
1. **"Sculk generator"**: the mod has no block of that name. I take it as the **Ichor Geode**, so cradle and Geode catch kills. The Symbiote Generator then gets its ichor by bucket, pipe or node. Or should it catch kills too?
2. **A full growth** costs 4,000 mB today; you wrote 5,000. I leave it at 4,000. The tank holds more than three either way.

## 6. For the build (not for the player)
- Lists: recipe types `scultech:focusing`, `growing`, `drilling` (weight), modelled on `PressingRecipe`; property sets, `sendRecipes`, JEI categories, `GuideRecipes.shown`, `ComponentTests`.
- Generator: whole `ItemStack` in a slot, never through automation. Energy handler only for the port side; do not copy the dynamo, which pushes to all sides. Wheel as `ThermalDynamoRenderer`, symbiote as `CultureBlob`.
- Kills: `Cradle.absorb` becomes a share-out over an index of loaded receivers, one call per death from `FormEvents.shareExperience`. Remainders of the division go to the nearest. Creatures without experience still give nothing.
- Tanks: filter inside the `ResourceHandler` itself. `collectImplicitComponents`, `applyImplicitComponents`, `removeComponentsFromTag`, `copy_components` in the loot table.
- Texts with fixed numbers: guide.json, cradle.json, hud.json, upgrades.json. `ModConfig.VERSION` up if a default changes. `data_starling_chain` gets a new total.
- Old worlds: a Star Core half pressed in a Die Press must give its Dormant Star Core back.
