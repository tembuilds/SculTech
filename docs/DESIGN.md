# SculTech: design

Minecraft 26.4.1, NeoForge 26.4.1.5-beta, Java 25. Mod id `scultech`.

**In one paragraph.** You can become one of two things. You can build a powered suit, first bolted onto you by a robot gantry, later carried on your back, and finally grown out of nanobots living in your chest. Or you can raise a sculk symbiote, decide what it becomes, and let it wear you. You can own both. You can never wear both.

20 ticks = 1 second. FE is the standard NeoForge energy unit. mB is the standard fluid unit (1,000 = one bucket).

---

## 1. Pillars

1. **Putting it on is the event.** Every suit-up has a wind-up, a hit, a settle and a moment where it comes alive. A body part is protected from the tick it closes.
2. **One body, one resident.** Exclusivity is a rule of the world, with its own scene, not an error message.
3. **The factory ends on your body.** Every machine exists to make, feed or change what you wear.
4. **Everything is visible.** Rams fall, arms weld, vats churn, the culture watches you. No machine is only a box with a progress bar.
5. **Few parts, deep rules.** No new ores or dimensions. Three suits, three strains, one shared set of keys.

### How the paths feel

| | Tech suit: "I built this, and it obeys" | Symbiote: "It chose me back" |
|---|---|---|
| Resource | FE. Charged at home, spent outside | Ichor. Gained by killing, drains while worn |
| Good trip | Leave full, be back before empty | Never stop hunting |
| Fighting | At range, charged shots, watch the heat | Up close, instant, no charge-up at all |
| Movement | Leap, later true flight. Straight lines | Tendrils, walls, momentum. Curves |
| Information | Exact numbers in a visor | A living body: bristles, veins, heartbeat |
| Sound | Clank, hiss, rising motors | Heartbeat, wet snaps, clicks, silence |
| Failure | Goes dead and heavy | Starts eating you |
| Factory puzzle | Power, cooling, throughput | Vibrations and growth |

The two share one origin: suit builders copy how sculk conducts and spreads, hosts simply let it in. Both roads lead to the deep dark.

---

## 2. The choice

The server keeps two facts per player:

- **Host**, what lives in your body: `EMPTY`, `SYMBIOTE` or `NANITES`.
- **Active**, what you are wearing: nothing, or exactly **one** form.

There is only one "active" slot, so wearing two at once cannot even be stored. All changes go through one function on the server.

| You have | Rivet or Courier suit | Bond a symbiote | Nanobot implant |
|---|---|---|---|
| Nothing in you, nothing worn | Yes | Yes | Yes |
| Wearing a suit | Take it off first | **No** | At the gantry, after taking it off |
| A symbiote in you, even hidden | **No** | Already have one | **No** |
| Nanobots in you | Yes, while the nanobot suit is off | **No** | Already have it |

Building, owning and carrying things of both paths is always allowed.

**What happens if you try**
- *A suit while you host a symbiote:* the gantry reaches out with the first boot, tendrils burst from your leg and slap it away, the arms recoil. "It will not share you." 4 damage (never lethal), nothing is lost.
- *Bonding while you wear a suit or carry nanobots:* the symbiote flees to the far side of the glass and flattens itself. "It can taste the metal." No damage, nothing is lost.

**Switching** costs a visit, not progress. There is no waiting period.

| | Where | Time | Cost | Afterwards |
|---|---|---|---|---|
| Severance | Incubation cradle | 100 ticks | nothing | The symbiote is back in the glass, with strain, stage, organs, colour and ichor |
| Extraction | Gantry | 100 ticks | 200,000 FE | The implant is an item again, with its modules. Implanting again starts at 30% nanomass |

**Normal armour.** A form fills all four armour slots.
- On suit-up, worn armour moves to your inventory. On suit-down it is put back on, if it is still there.
- Inventory full: at the gantry the armour goes into the pad's four armour slots. In the field you get a message, and holding G again within 60 ticks drops it at your feet.
- Curse of Binding blocks the suit-up.
- While a form is on, anything put into an armour slot (dispenser, command, other mod) moves to your inventory or to the ground.
- Suits are not wearable armour items, so nobody can skip the gantry by dragging a piece into a slot.

---

## 3. Symbiote path

### 3.1 Getting one
1. Craft a `biopsy_probe`. Used on sculk, a sensor, a shrieker or a catalyst it lifts the block intact, so **Silk Touch is never needed**. Lifting makes a vibration.
2. Find a natural shrieker, one that can call a warden. Set it off, with the usual consequences, and use the probe on it **while it shrieks** (90 ticks). You get a `symbiote_spore`, and that shrieker can never summon again.
3. Put the spore in an `incubation_cradle` and feed it 4,000 mB of ichor (config `growthIchor`).

**Since update 2 only growing a symbiote takes ichor.** The prices per second and per ability in this document apply when the config `wornIchorCost` is above 0.

**Ichor is experience in liquid form: 1 XP point = 20 mB.** A zombie is 5 XP, so 100 mB. The cradle drinks the XP of anything that dies within 8 blocks, no player kill needed, and does so before sculk catalysts can. You can also pour in your own XP. 3,000 mB is 30 zombies or 150 XP points.

While it grows, the culture turns towards the nearest person, flattens on the glass when someone comes close, and flinches at noise.

### 3.2 "Of your choosing"

**Replaced in V3:** strands (once called strains) are no longer woken by sounds. They are researched, see [notes/research.md](notes/research.md). The Howler is now the sonic strand, and the Brood is new: see [notes/abilities.md](notes/abilities.md).
What follows about *Listen* and the tally is history.

You **raise** the strain, then you **pick** it.

- Press *Listen* on the cradle. From then on it hears vibrations within 8 blocks, at most one per 10 ticks. Before that, nothing counts.
- 64 matching vibrations **wake** a strain. Several strains can be awake at once.
- The screen shows the live tally, and for every strain its look, abilities and weaknesses.
- When the culture is grown you choose **one awake strain** and confirm. Nothing is ever chosen for you.
- Sneaking makes no footsteps and wool blocks noise, as in vanilla.

| Strain | Woken by | Silhouette | Strike (R) | Passive | Special (Sneak+R, stage II) |
|---|---|---|---|---|---|
| **Reaver** | Things being hurt (frequency 7) | Hunched, one huge forearm, jagged left shoulder | **Lash**: 180° sweep, 5 blocks, 8 / 10 / 13 damage, 20 mB, 20 t cooldown | *Feast*: a melee kill heals 2 health | **Devour**: finish a mob below 30% health, heal 6, double ichor. 40 mB, 100 t. Not on bosses or players |
| **Stalker** | Footsteps (frequency 1) | Thin, long back tendrils, low head | **Pounce**: 8-block dash, 11 / 14 / 17 damage, ×2 from behind, 25 mB, 30 t cooldown | *Cling*: climb walls at 0.2 blocks/t, 2 mB per 10 t. Steps make no vibration | **Shade**: 160 t unseen and silent, next hit ×2 (does not stack with "from behind"). 200 mB, 400 t |
| **Howler** (milestone 3) | Note blocks, opening things (frequency 10) | Ribbed throat, crown of spines | **Shriek**: 10-block cone, 8 / 10 / 12 damage that ignores armour, 40 mB, 40 t cooldown | *Pulse*: moving mobs within 16 blocks are outlined | **Hush**: no vibrations within 12 blocks for 200 t. 120 mB, 400 t |

Three damage numbers mean stage I / II / III. All strains share:

- **Tendril (V)**: 24 blocks, 20 mB, 10 t cooldown.
  - *On a block:* hold to be reeled in at up to 24 blocks/s, release to keep the momentum. From milestone 3 you can also swing.
  - *On a mob:* up to 40 max health it flies to you. Anything bigger pulls you to it.
- **Echo (Sneak+V)**: outlines living things within 24 blocks for 100 t. 40 mB, 200 t cooldown. It is a real vibration, so wardens hear it.

The other choices are **organs** (which powers) and **glow colour** (any dye).

### 3.3 Organs: the vibration puzzle (milestone 3)
A `memory_comb` turns a repeated vibration into an organ. Set its frequency, supply 600 matching vibrations (at most one per 10 ticks, so 5 minutes at best) and 4,000 mB. The puzzle is building a contraption that keeps making that noise.

| Organ | Frequency | Effect |
|---|---|---|
| `membrane` | 2, landing | Glide. Jumping in mid-air flaps 8 blocks up, 80 mB |
| `chitin` | 7, damage | +10 percentage points damage reduction |
| `maw` | 8, eating (sheep on grass count) | Kills also feed you 2 hunger, +50% ichor from kills |
| `echo_chamber` | 9, things closing | Echo reaches 48 blocks and also shows containers and spawners |
| `sunder_claw` | 12, blocks breaking | An empty hand mines like netherite and eats up to 16 connected blocks of one kind, 4 mB each |

### 3.4 Stages

| | I Graftling | II Grown | III Apex |
|---|---|---|---|
| Price | 1,000 mB | 16,000 mB, 4 echo shards | 128,000 mB, 1 warden heart |
| Rite | First bond | *Molt*: 200 ticks in the cradle | Survive a warden's sonic boom while wearing it |
| Ichor it holds | 2,000 mB | 8,000 mB | 24,000 mB |
| Armour / toughness / reduction | 18 / 6 / 25% | 20 / 8 / 35% | 20 / 10 / 45% |
| Speed | +10% | +15% | +20% |
| Fall protection | 8 blocks | 16 blocks | Full |
| Organs | 0 | 2 | 4 |
| Healing price per health point | 40 mB | 60 mB | 80 mB |

A farm that kills one zombie every 2 seconds makes 3,000 mB per minute. That is 5 minutes for stage II and 43 minutes for stage III. Killed by hand, stage III is 1,280 zombies. It asks for a farm.

### 3.5 The living factory (milestone 3)
Ichor becomes a real fluid that other mods can pipe. **Sculk is the cable**: sculk machines touching the same connected patch (up to 256 blocks) share ichor, so vanilla catalysts grow your wiring.

| Block | Job |
|---|---|
| `ichor_gland` | Drinks the XP of deaths within 8 blocks. Buffer 4,000 mB |
| `ichor_sac` | Stores 32,000 mB, visibly swells |
| `memory_comb` | Makes organs |
| `incubation_cradle` | Hatches, tunes, grows, severs |

### 3.6 Needs and weaknesses
- **Hunger:** 2 mB per second while worn, nothing while hidden. A stage I symbiote lasts 16 minutes 40 seconds without a kill.
- **It takes your XP.** While it is worn, the XP of your kills goes into it until it is full. Only the rest drops as orbs. Enchanting and feeding compete.
- **Healing:** 1 health per 20 ticks, only after 60 ticks without damage. In a fight, healing comes from kills.
- **Below 10%:** abilities lock, the heartbeat gets loud. **At 0:** it bites for 1 damage per 40 ticks. When you reach 4 health it lets go and hides.
- **Fire** does ×1.5 damage and burns 2 mB per tick. The Nether is hostile.
- **Sonic booms** do ×1.5 damage.
- **Dissonance** (milestone 3): a bell within 8 blocks or an explosion hit locks its abilities and halves its reduction for 60 ticks.
- Its abilities are vibrations, except Shade and Hush. Near shriekers that matters.

### 3.7 Upgrades (built in update 2)
A symbiote learns 8 shared upgrades and 7 of its strain. They cost ichor from a reserve of its own, which has no limit and is used for nothing else.
- **Prices** by tier: 200, 500, 1,200, 3,000 and 5,000 mB. A zombie gives 100 mB on top of its experience, and a cradle can feed the reserve.
- **Two last upgrades** per strain: Frenzy or Devour, Shade or Sky Dive. Both can be learned, one works at a time, switching is free.
- Reserve and upgrades belong to the symbiote: they stay through death, relog and letting go, which still costs nothing.

### 3.8 Look
A slightly swollen near-black teal layer with glowing veins in your colour that pulse with the ichor level. Uneven shoulders. Two back tendrils that idle, lean towards the last vibration, and bristle on the side a hostile within 16 blocks comes from. Eyes are a small uneven cluster, three on the left and one on the right, in the glow colour. No white eye patches and no toothed grin, so it does not resemble any known character. Hidden, it shows only as faint veins on the neck and hands. When you sleep, it sits at the foot of the bed (milestone 5).

---

## 4. Tech path

### 4.1 Machines
All use the standard NeoForge energy, item and fluid capabilities.

| Block | Milestone | Job and numbers |
|---|---|---|
| `thermal_dynamo` | 1 | 40 FE/t from furnace fuel. **Cooling:** the best block touching it counts: water ×1.5, packed ice ×2, blue ice ×3 |
| `flux_conduit` | 1 | Moves 2,000 FE/t |
| `die_press` | 1 | A visible falling ram. 1 iron ingot to 1 plate in 60 t at 40 FE/t (2,400 FE) |
| `gantry_pad`, `gantry_arm` | 1 | Builds suits, dresses you, charges, fits modules, implants |
| `alloy_crucible` | 2 | Melts and visibly pours alloys |
| `capacitor_bank` | 2 | 1,000,000 FE each, up to 8 on one pad, glass front fills with light. Suits charge at 5,000 instead of 1,000 FE/t |
| `nanite_vat` | 4 | 3×3×4 glass multiblock, see 4.4 |

**Dynamo towers** (milestone 2). Dynamos stacked up to 4 high work as one: each extra level adds 25% to all of them, and one coolant block serves the tower.

| Height | Uncooled | Blue ice |
|---|---|---|
| 1 | 40 FE/t | 120 FE/t |
| 2 | 100 | 300 |
| 3 | 180 | 540 |
| 4 | 280 | 840 |

A tower burns fuel as fast as that many single dynamos. The cooling rule is learned in the first hour and returns on the nanite vat at the end.

**Materials:** iron plate (`c:plates/iron`, so plates from other mods work), servo, cindersteel (as built: composite plate, netherite scrap and 2 blaze powder make 2 layered cindersteel, pressed to plates), nanite slurry.

### 4.2 The gantry
A low round pad and two robot arms, each on a 3-block column, standing on opposite sides with one empty block between column and pad. A second pair on the other two sides (milestone 2) makes everything 1.4 times as fast: 86 ticks instead of 120.

It is one machine with one personality:
- **It builds.** Dock a suit core, supply plates and servos by hand or hopper, and the arms weld section after section in front of you. Finished sections hang on the columns.
- **It dresses you.** Stand on the pad, or press *Suit up* in its screen.
- **It charges** the docked suit, or the suit you are wearing while you stand on the pad.
- **It operates.** The nanobot implant is done here.
- **It has manners.** An idle arm follows the nearest person with its gripper, and looks away when they look back.

A suit is always **one item**. It carries its energy, sections, colour and modules, and exists in exactly one place: an inventory, a pad, or on you. A suit is worn whole or not at all.

### 4.3 Suits

**Built in V3 phase 7: the Starling** (`docs/PHASE7_DESIGN.md`) takes the place of the Courier below. Its numbers there are the ones that count.

| | **Rivet** | **Courier** | **Swarm** |
|---|---|---|---|
| Milestone | 1 | 2 | 4 |
| Goes on by | **Gantry only** | Field pack, anywhere, also while falling | Nanobots from your implant |
| Made from | Iron, a diamond | 24 cindersteel plates, 2 echo shards | 8,000 mB slurry, 8 cindersteel plates, 1 nether star |
| Armour / toughness / reduction | 20 / 8 / 30% | 20 / 12 / 50% | 20 / 16 / 60% |
| Energy | 200,000 FE | 1,600,000 FE | 4,000,000 FE |
| Drain while worn | 5 FE/t (33 min) | 15 FE/t | 30 FE/t |
| Per point of incoming damage | 200 FE | 200 FE | 200 FE and 4 nanomass |
| Speed | -10% | normal | +10% |
| Knockback resistance | 0.5 | 0.3 | 0.3 |
| Fall protection | 12 blocks | Full | Full |
| Module sockets | 1 (from milestone 2) | 2 | 4 |
| Look | Bulky, raw copper and dark iron, amber glow, visible rivets | Slim, pale ceramic over graphite, orange seams | Graphite hexagons, cold blue-white seams |

"Reduction" is taken off after normal armour. It works on all damage except void, starvation, `/kill` and sonic booms. No form accepts enchantments, so a lower suit can never overtake a higher one.

**Abilities**

| Key | Rivet | Courier | Swarm |
|---|---|---|---|
| **R** tap | **Arc lance**: 8 damage, 64 blocks (config), 1,500 FE, 12 heat, 12 t cooldown | 10 damage, 32 blocks, 2,000 FE | 12 damage, 32 blocks, 2,500 FE |
| **R** hold 20 t | **Charged lance**: 16 damage and a strong push to everything in line, 6,000 FE, 40 heat | 20 damage, 8,000 FE | **Shape blade**: +9 melee damage for 200 t, 100 nanomass |
| **Sneak+R** | none | **Salvo**: 4 homing darts of 5 damage, 8,000 FE, 40 heat, 100 t cooldown | **Cloud**: 6-block radius, 3 damage per 10 t for 80 t, 300 nanomass |
| **V** | **Servo leap**: hold up to 15 t, release. 3 to 6 blocks up, 4 ahead, 2,000 FE, 15 heat | On foot: leap. In flight: **boost** | Same |
| **Sneak+V** | **Visor lamp** on/off: night vision, 10 FE/t | Same, or a scan with the lidar module | Same |
| Double-tap jump | none | **Flight** | **Flight** |

**Flight.** The drain while worn is already included in the minutes.

| | Cruise | Range | Boost | Range |
|---|---|---|---|---|
| Courier | 18 blocks/s, 120 FE/t | 9.9 min, 10.7 km | 28 blocks/s, +200 FE/t | 4.0 min, 6.7 km |
| Swarm | 26 blocks/s, 160 FE/t | 17.5 min, 27.4 km | 38 blocks/s, +300 FE/t | 6.8 min, 15.5 km |

Hovering costs 60 FE/t.

**Heat** runs from 0 to 100 and cools 0.5 per tick. At 100 the vents slam open, and R and V lock for 60 ticks. Constant lance fire overheats on the 16th shot, after 9 seconds. Flight and boost make no heat.

**Modules as built in update 2:** the Rivet has three places and ten modules to choose from (focus lens, shock plating, cooling vents, servo boosters, leap jets, reserve cell, solar skin, boring gauntlet, sealed helmet, ore scanner). Changing them gives the old one back.

**Modules, first plan** (milestone 2), fitted by the gantry. Two sockets out of five modules is a real decision.

| Module | Effect |
|---|---|
| `boring_gauntlet` | Mines 3×3 with the tool in your hand, 200 FE per block. Sneak for a single block |
| `ore_lidar` | Sneak+V outlines ores and containers within 24 blocks for 200 t. 20,000 FE, 400 t cooldown |
| `sealed_system` | Breathe under water, immune to fire and lava, 40 FE/t while needed |
| `aegis` | Hold use with an empty hand: blocks damage from the front, 1,000 FE per point. On Swarm from all sides |
| `reserve_cell` | +50% energy |

### 4.4 Nanobots (milestone 4)

**The vat keeps a population, not a recipe.** Seed it with 1 echo shard (100 mB). The slurry grows 5% every 100 ticks, eating 1 iron nugget and 1,000 FE per 10 mB. Heat rises with the population, and the dynamo's cooling rule applies. Above 100 heat, 10% dies every second. A comparator reads heat or population. Capacity is 16,000 mB.
- Seed to full takes about 105 steps: 8.8 minutes, 1.6 million FE and 177 iron ingots.
- Near full it needs 800 FE/t. A 4-high dynamo tower on blue ice makes 840.
- Harvest too much and it regrows slowly, too little and it cooks.

**The implant.** Stand on a gantry with four arms. A 160-tick operation: a ring is lowered to your sternum, you drop to 2 health (never lethal), and a hexagon lights up under the skin. It stays visible without the suit. You now host `NANITES`.

**Nanomass (0 to 1,000) is the suit's body.** 1 nanomass is 8 mB of slurry. It regrows 1 per 5 ticks for 50 FE. One in ten lost nanobots is gone for good until the gantry tops you up with slurry, so the vat keeps its job. The lost share never exceeds half of the total. Missing mass shows as real holes. Below 300 the suit sheds limbs, feet first, and with them their protection.

### 4.5 Weaknesses
- **At 0 FE** the suit is dead weight: -40% speed, no abilities, armour 10 / 4, no reduction. In flight you sink at 8 blocks/s and that landing does not hurt. Never an instant drop.
- **Sonic boom:** power is cut for 40 ticks, also in mid-air. On Swarm it also scatters 400 nanomass.
- **Lightning** takes 25% of the energy.
- Tech **cannot heal you**.
- Rivet needs its gantry. Take it off in the field and it stays off until you are home.

---

## 5. Transformations

### 5.1 Rules for all scenes
- **Eight body parts**, each with a **lock tick**, the moment it starts to protect. Shares: head 15%, chest 25%, back 10%, pelvis 10%, each arm 10%, each leg 10%. Total 100%. A smaller visual piece such as a boot may land earlier.
- **Abilities** work once the scene has ended.
- **Contact rule for hard plates:** 4 ticks wind-up, 5 ticks travel, *contact*, 2 ticks overshoot and settle, 1 tick seam glow. On contact the body dips 0.03 blocks and the camera kicks 0.4°. Each contact sounds one semitone higher than the last, so a suit-up plays like a scale.
- **The server only stores** form, phase, start time, direction, speed and a random seed. Every client works out the frame from that, so someone who arrives halfway sees the right moment.

**Interruptions, the same for every scene**

| What happens | Result |
|---|---|
| You take damage | Nothing stops. Closed parts already protect. Clamped on the gantry you are not knocked back |
| Hold G again | Plays backwards from the current point at double speed |
| You are teleported or pushed more than 1.2 blocks off the pad | The scene ends and the suit item is in your inventory |
| Pad or arm is broken | Same |
| Power fails | Cannot matter: the pad takes its 10,000 FE before the first tick, and refuses if it has less |
| Logout, crash, dimension change | An unfinished scene counts as "not worn". A suit goes to your inventory, a symbiote or implant is simply hidden |
| Death | The scene ends. A suit drops once, like armour, and respects `keepInventory`. A symbiote stays in you at 20% ichor, nanobots at 30% mass |

### 5.2 Rivet at the gantry, on: 120 ticks
You are clamped. The camera shows you from the front, circling slowly, and cuts to first person at tick 98 for the helmet. F5 overrides this, and a setting turns it off.

| Tick | What you see | First person | Sound (pitch), particles |
|---|---|---|---|
| 0-10 | Clamps close on the feet, the pad's light ring wakes | Glow from below | `block.piston.extend` (0.6) |
| 6-13 | Arms stretch and take the boots off the columns | Arms rise at the screen edges | `block.piston.extend` (0.8) |
| **22, 28** | Left boot, right boot | Visible when looking down | `block.iron_door.close` (0.70, 0.74), 6 `electric_spark` each |
| **36, 40** | Left shin and thigh (**locks left leg 36**), right (**locks right leg 40**) | Same | `block.iron_door.close` (0.79, 0.83) |
| **46** | The pad ring rises and cinches the belt (**pelvis**) | A ring passes the lower view | `block.chain.place` (0.88) |
| 50-53 | Both arms pause wide, holding chest and back. Everything goes quiet | Two plates hang left and right | none |
| **58** | **They clap chest and back shut** (**chest, back**) | The biggest camera kick | `block.anvil.land` (0.93), 20 `electric_spark` |
| **70, 74** | Left, right upper arm | Plates slide up your arms | `block.iron_door.close` (0.99, 1.05) |
| **82, 86** | Left, right gauntlet (**left arm 82, right arm 86**), fingers flex | Your own hands disappear in metal | `block.iron_trapdoor.close` (1.11, 1.18) |
| 88-95 | **Rivet run**: 8 rivets, one per tick, by the right arm | Sparks at the edges | `block.grindstone.use`, rising, 2 `electric_spark` each |
| **102** | Left arm lowers the helmet | The view narrows to a slit, sounds become muffled | `item.armor.equip_netherite` (1.25) |
| **108** | The visor drops (**head**) | Black | `block.copper_door.close` (1.32), one sharp clack |
| 108-112 | Stillness | Black and silent | silence |
| 112-118 | Amber glow runs from the chest to hands, feet and eyes | The HUD starts line by line | `block.beacon.activate` (1.4) |
| 118-120 | Clamps open, steam ring, you stomp free. Control returns at 120 | HUD full | `block.fire.extinguish`, 16 `cloud` |

Each arm has at least 12 ticks between its contacts, enough to fetch the next piece.

### 5.3 Rivet off

**At the gantry, 60 ticks.** Every part stops protecting when it leaves you.

| Tick | Event |
|---|---|
| 0-4 | Glow drains to the chest, visor up |
| 10 | Helmet lifted off |
| 10-14 | Rivets spin out |
| 20, 24 | Left arm, right arm |
| 34 | Chest and back open like a shell |
| 40 | Belt ring sinks |
| 46, 50 | Left leg, right leg |
| 56-60 | Clamps open. The suit hangs on the columns and charges |

**In the field, 24 ticks.** Bolts blow from top to bottom (0-4, protection ends at 4). Plates burst 0.6 blocks outward and hang in the air (4-14), fold into one block behind you (14-22), and the suit item is in your inventory (24). With a full inventory it drops at your feet.

### 5.4 Courier on: 70 ticks, off: 40

Replaced by the Starling: 80 ticks on, 30 off, see `docs/PHASE7_DESIGN.md` 1.
Walk at 40% speed, or **do it while falling**. The pack is drawn on your back and has no block or entity to lose. Its plates are thrown out on thin glowing cables, circle around you and snap home. The cables are its signature.

| Tick | Event |
|---|---|
| 0-8 | The pack unfolds on your back, cables whip out. You reach forward |
| **12** | The right gauntlet snaps onto your open hand and knocks the arm back |
| **20, 24** | Chest, back (lock) |
| **28, 30** | Right upper arm (**right arm**), left upper arm |
| **33, 36** | Left gauntlet (**left arm**), belt (**pelvis**) |
| **40, 43** | Greaves |
| **47, 50** | Boots (**left leg, right leg**), with a 3-tick hop |
| **57, 62** | Helmet halves, visor (**head**) |
| 62-70 | Thrusters cough twice, then catch. At 70 you can fly |

First person: plates streak past the screen edges and cover your own arms. Sounds: `entity.fishing_bobber.throw` for cables, `block.iron_trapdoor.close` for contacts, `entity.firework_rocket.launch` at low volume for the thrusters. **Off:** cables pull the plates back in reverse order, helmet first, and the item returns to your inventory.

### 5.5 Swarm on: 36 ticks, off: 24
No slowdown. Works while sprinting, falling or swimming.

| Tick | Event |
|---|---|
| 0-5 | A hand taps the sternum, the hexagon flares |
| 5-10 | Hexagons spread over the chest with a bright leading edge (**chest 10**) |
| 9-16 | Back and pelvis (**14**), down both arms (**16**). First person: cells tile over your hands towards the fingertips |
| 14-22 | Legs and feet (**22**) |
| 22-31 | The helmet climbs from the nape and meets in a centre seam (**head 31**) |
| 31-36 | Eyes light, one pulse sweeps down, matte turns to metal |

Sounds: `block.amethyst_block.resonate` in quick rising grains, ending in complete quiet. **Off:** everything drains back into the hexagon, feet first.

### 5.6 Symbiote on: 50 ticks, off: 24
40% slower, no attacks. `entity.warden.heartbeat` at 0, 12, 24 and 36.

| Tick | What you see | First person | Sound, particles |
|---|---|---|---|
| 0-6 | You hunch, veins glow outward from the sternum | Veins creep in from the corners | heartbeat |
| 6-14 | Mass wells up over the chest in uneven surges (**chest 14**) | The lower view darkens | `block.slime_block.place` (0.5) |
| 14-22 | Spine ridges pop up one by one, it closes round the waist (**back, pelvis 22**) | Eight small jolts | `entity.warden.tendril_clicks` |
| 18-28 | It runs down the arms, drips past the fingers and **snaps back into claws** (**left arm 26, right arm 28**) | Your hands are swallowed, then claws | `entity.slime.squish` (0.6) |
| 24-34 | Legs and feet, a dark splash on the ground (**left leg 32, right leg 34**) | Visible when looking down | `block.sculk.spread`, 12 `sculk_charge_pop` |
| 35, 38, 41 | Strands cross the face from left, right, left | The screen is laced shut, black at 41 | everything fades out |
| **44** | **The eyes open** (**head 44**) | The screen tears open with a tint of your colour | one `entity.warden.tendril_clicks` after silence |
| 47 | One blink, not all eyes at once | none | none |
| 48-50 | A shudder through the whole body, back tendrils unfold | A short shake | `block.sculk_shrieker.shriek` (0.7, quiet), 6 `sculk_soul` |

**Off:** eyes close (0-4), the head peels back (4-10), arms and legs drain (8-16), the torso sinks into the spine (14-20), a last wisp on your shoulder looks at you and slips in (20-24). Protection ends at tick 4.

### 5.7 First bond: 80 ticks
| Tick | Event |
|---|---|
| 0-4 | The culture throws itself at the glass, the cradle rattles |
| 4-10 | It bursts out, crosses the room and **hits your chest**. From tick 10 it is yours, whatever happens |
| 10-30 | You stagger and fight it. 2 damage at 12, 17, 22 and 27, never below 4 health |
| 30-80 | The normal 50-tick transformation |

G does nothing during this scene. The new symbiote starts with 1,000 mB.

### 5.8 Refusals and severance
- **Suit refused, 30 ticks.** 0-10 the left arm takes the boot. 10-20 it comes closer. 20 tendrils burst from your left leg. **24 the slap**: the boot flies back to its hook, 4 damage. 24-30 both arms recoil. The clamps never close.
- **Symbiote refused, 20 ticks.** It darts to the far glass, flattens and turns its eyes away.
- **Severance, 100 ticks.** You kneel at the cradle. 0-40 veins retreat from limbs to chest. 40-80 it pulls away in strands into the glass. 80-100 it curls up and looks back at you. Moving more than 1.2 blocks away or pressing G cancels it at no cost until tick 80.

---

## 6. Balance

**Damage taken from one hit**, calculated with the armour formula in the 26.4.1 code. A unit test generates this table so it stays true.

| Wearing | 10 damage | 20 damage | 40 damage |
|---|---|---|---|
| Diamond | 3.0 | 8.0 | 24.0 |
| Netherite | 2.8 | 7.2 | 20.8 |
| Netherite, Protection IV on all pieces | 1.0 | 2.6 | 7.5 |
| Same with an elytra instead of the chestplate | 3.2 | 7.4 | 18.7 |
| Reaver stage I | 3.0 | 7.6 | 22.1 |
| Stalker stage I | 4.3 | 10.7 | 28.2 |
| Rivet | 2.1 | 5.6 | 16.8 |
| Symbiote stage II | 2.0 | 5.2 | 15.6 |
| Symbiote stage III | 1.6 | 4.2 | 12.2 |
| Courier | 1.4 | 3.6 | 10.4 |
| Swarm | 1.1 | 2.7 | 7.5 |
| Rivet without power | 7.3 | 17.3 | 36.8 |

| | Netherite + elytra | Tech | Symbiote |
|---|---|---|---|
| Defence | Best raw armour without the elytra, only fair with it | Matches it at the top tier, and flies | Lower, but heals |
| Flight | About 33 blocks/s with rockets, no hover | True flight, limited by energy | None: reel, swing, climb, glide |
| On foot | Normal | Heavy, with bursts | Best |
| Damage | Enchanted weapons | Ranged, limited by heat | Close, limited by hunger |
| Exploration | Rockets | Open sky, ocean, Nether | Caves, deep dark, long trips without a base |
| Mining | Enchanted tools | 3×3 with your own tool | Vein eating by hand |
| Limit | Durability, rockets | FE | Ichor, fire |

- The first forms protect like diamond or a little better, and add powers. The top forms win through what they can **do**.
- The symbiote deliberately never truly flies. Tech deliberately never heals.
- Hunting pays for itself. A zombie gives 100 mB. Killing it takes three Lashes (60 mB) or two Pounces (50 mB).
- Ichor from one kill is capped at 2,000 mB, so huge modpack mobs do not skip the path.
- Against players, ability damage is ×0.6 (setting).

---

## 7. Controls and HUD

Three keys, with the same meaning on both paths, and one that opens the symbiote's upgrades. All can be changed.

| Key | Meaning | Tech | Symbiote |
|---|---|---|---|
| **G**, hold 10 t | Form on or off | Suit up or down | Let it out, call it back |
| **G**, tap (milestone 2) | Loadout wheel | Modules | Organs |
| **R** | Strike | Lance, hold to charge | Lash, Pounce or Shriek, instant |
| **Sneak+R** | Special | Salvo, Cloud | Devour, Shade or Hush |
| **V** | Move | Leap, boost | Tendril |
| **Sneak+V** | Sense | Lamp, lidar | Echo |
| **K** | Upgrades | none | The tree |

Jump and use keep their vanilla meaning. None of the three keys collides with a vanilla key during play. Vanilla uses R only inside recipe and trading screens.

**What holding G does**, first match wins:
1. You wear something: take it off (gantry scene on its pad, eject elsewhere).
2. You stand on a pad with a finished suit docked: the gantry dresses you, or you get the refusal.
3. You host something: it comes out.
4. You carry a charged Courier: it unfolds. The rightmost hotbar slot wins.
5. Otherwise: "Nothing answers."

**HUD.** One panel left of the hotbar: main gauge, second gauge, small symbols for R and V with cooldown sweep, and a filling ring while G is held.
- *Tech:* segmented arcs with exact numbers for energy and heat (nanomass on Swarm). It flickers when you are hit.
- *Symbiote:* a vein instead of numbers. It beats faster and thinner with hunger, and veins grow in from the screen corners below 25%.
- *Settings:* plain bars for both, panel position, less shake, less flashing, camera cuts off, particle amount.

---

## 8. World, progression, endgame

**World:** no new ores, structures or dimensions. Shriekers, sensors, echo shards and wardens gain a purpose. Wardens drop one `warden_heart` (milestone 5).

```
Iron, a diamond -> dynamo -> press -> gantry -> RIVET -> deep dark, Nether -> cindersteel -> COURIER -> vat -> implant -> SWARM
Copper, amethyst -> probe -> deep dark -> cradle -> STAGE I -> colony, organs -> STAGE II -> warden -> STAGE III
Both ends -> the Hollow Host
```

| Around hour | Tech | Symbiote |
|---|---|---|
| 1 | Dynamo on water, first plates | Gathering for a careful trip down |
| 3 | Rivet | First bond |
| 8 | Courier, dynamo tower | Sculk network, first organs |
| 20 | Vat in balance, implant | Warden hunt, Apex |

These hours are targets to test against, not measurements.

**Boss: the Hollow Host** (milestone 6). The only thing that ever wore both. Build a gantry in the deep dark, dock a charged Rivet, and place a symbiote item on the pad. Your own gantry dresses *it*. Suit and symbiote are used up.
- 400 health. It switches between a suit phase (weak to charged hits and being pulled) and a sculk phase (weak to fire and noise).
- Between phases it returns to the gantry to be dressed again. Break the arms and it cannot.
- It uses the players' own forms, abilities and animations. That makes it affordable, and a fair test of both paths.
- It drops a `concord_core`. *Symbiote:* **sculk walk**, where Move aimed at a sculk block within 48 blocks takes you there. *Tech:* a fifth module socket. The strain and the one-form rule stay as they are.

**Advancements are the guide**, about 18 in total. Later recipes at outline level:

| Item | From |
|---|---|
| Crucible | Blast furnace, bricks, plates, servo |
| Capacitor bank | Plates, copper blocks, glass, redstone block |
| Courier | Core of 1 diamond, 2 echo shards and 4 servos, then 24 cindersteel plates welded at the gantry |
| Gland, sac, comb | Catalyst or sensor + sculk + bucket, slime block or honeycomb |
| Vat glass and frame | Cindersteel plates, glass, servos |

---

## 9. Data model

| Where | What |
|---|---|
| **Attachment `form_state`** on a living entity | Host record, active form (form id, the suit item itself, phase, start time, start point, direction, speed, seed), heat, cooldowns, list of moved armour. Saved and kept through death. Everyone nearby gets the visible part, only you get resources and cooldowns. The boss uses the same attachment |
| **Item component `suit_data`** | Unique id, sections (0 to 4), energy, modules, colour |
| **Item component `genome`** | Strain, stage, ichor, organs, colour |
| **Block entities** | Dynamo (fuel, energy). Press (items, energy, progress). Pad (suit, ingredients, armour slots, energy, session). Arm (link to its pad). Cradle (spore or symbiote, ichor, DNA sample) |
| **Datapack registries**, synced | `form`, `strain`, `ability`, `timeline` (length, lock ticks), later `organ` and `module` |
| **Resource pack** | Timeline looks: path, easing, sound and particle, timed relative to the lock ticks |

- **Ability types are code, abilities are data.** Type `leap` with `{charge: 15, up: 6, forward: 4, cost: 2000}` is the servo leap. Later suits and the boss reuse types with other numbers.
- **One owner.** The suit moves from the pad to the player at tick 0 of the dressing scene. If a crash ever leaves two copies with the same id, the one in the pad is discarded.
- **XP order.** Handled in the death event, before the game tells sculk catalysts: the killer's worn symbiote, then a cradle or gland, then the catalyst, then orbs.
- **Movement** is predicted by the client. The server checks cost, range, cooldown and line of sight, and allows the extra speed for a short time so leaps and tendrils do not trip vanilla's movement checks. Suit flight uses NeoForge's own flight attribute.
- **Server settings:** scene speed (0.5 to 2), energy, ichor and damage factors, PvP factor, flight on/off, tendril on/off, loss of the symbiote on death.

---

## 10. Milestones

| | Content | Done when |
|---|---|---|
| **1 First Suit, First Skin** | Section 11 | Section 11.9 |
| **2 Courier** | Crucible, cindersteel, dynamo towers, capacitor banks, 4-arm gantry, Courier with flight and falling suit-up, salvo, 5 modules, loadout wheel, JEI and Jade if they exist for 26.4.1 | The full cruise time (9.9 min) flown without desync. A suit-up started in a 150-block fall ends in flight |
| **3 Colony** | Ichor fluid, sculk network, gland, sac, comb, 5 organs, stage II, specials, Howler, swinging, dissonance | A contraption-fed comb makes an organ unattended. Three strains play differently in a blind test |
| **4 Swarm** | Vat, implant operation, nanobot suit, nanomass and shaped tools | The vat runs 30 minutes on automation. Holes and lost limbs look right to a second player |
| **5 Apex** | Warden heart, stage III, sonic rite, symbiote at rest, extraction polish | Switching both ways with top-tier forms loses no data |
| **6 The Hollow Host** | Boss, capstones, final balance, complete advancements | Either path beats it alone. A full playthrough of each path inside a large modpack |

---

## 11. Milestone 1 in detail: "First Suit, First Skin"

### 11.1 Blocks (6)

| Id | Details |
|---|---|
| `thermal_dynamo` | 40 FE/t, 1 fuel slot, furnace burn times (coal: 1,600 ticks, 64,000 FE uncooled). Buffer 50,000 FE. Pushes to neighbours. Cooling: water ×1.5, packed ice ×2, blue ice ×3, best one counts, fuel use unchanged |
| `flux_conduit` | 2,000 FE/t, joins to anything with the energy capability |
| `die_press` | 40 FE/t, 60 ticks. 1 input slot, 1 output slot, buffer 20,000 FE. The ram falls on tick 50 |
| `gantry_pad` | One block, 4 pixels high. Slots: 1 suit, one for each material, 4 armour. Buffer 800,000 FE, accepts 10,000 FE/t. Charges a suit at 5,000 FE/t |
| `gantry_arm` | 3 blocks tall, placed as one. Must stand exactly 2 blocks from the pad's centre, on opposite sides (left and right of the pad's front), at the same height. Two needed. Shoulder at 2.6 blocks, two bones of 1.6 and a 0.4 gripper |
| `incubation_cradle` | 2 blocks tall: bone basin, glass above. Holds 8,000 mB of ichor as a number (the fluid comes in milestone 3) |

### 11.2 Items (6)
`iron_plate` (tag `c:plates/iron`), `servo`, `rivet_suit` (starts as a bare core with 0 of 4 sections), `biopsy_probe`, `symbiote_spore`, `symbiote`.

### 11.3 Recipes

Crafting table. A dot is an empty slot.

| Output | Pattern | Key |
|---|---|---|
| `thermal_dynamo` | `CIC` `IFI` `CRC` | C copper ingot, I iron ingot, F furnace, R redstone |
| 8 `flux_conduit` | `GGG` `CRC` `GGG` | G glass, C copper ingot, R redstone |
| `die_press` | `IPI` `CBC` `IRI` | I iron ingot, P piston, C copper ingot, B iron block, R redstone |
| 2 `servo` | `.C.` `RPR` `.C.` | C copper ingot, R redstone, P iron plate |
| `gantry_pad` | `...` `SRS` `PPP` | S servo, R redstone block, P iron plate |
| `gantry_arm` | `PSP` `.K.` `PSP` | P iron plate, S servo, K piston |
| `rivet_suit` (core) | `GRG` `RDR` `GRG` | G gold ingot, R redstone, D diamond |
| `biopsy_probe` | `.A.` `.C.` `.B.` | A amethyst shard, C copper ingot, B glass bottle |
| `incubation_cradle` | `GGG` `BSB` `BUB` | G glass, B bone block, S sculk sensor, U cauldron |

Press: 1 iron ingot to 1 `iron_plate`.

Gantry, in this order, starting by itself when a core is docked and the ingredients are there. Each section takes 200 ticks at 100 FE/t:

| Section | Plates | Servos | Other |
|---|---|---|---|
| Legs | 6 | 2 | none |
| Torso | 7 | 1 | none |
| Arms | 5 | 2 | none |
| Helmet | 4 | 1 | 1 glass pane |
| **Total** | **22** | **6** | 800 ticks, 80,000 FE |

The Starling's eight sections and its recipes: `docs/PHASE7_DESIGN.md` 5.

**Sum for pad, two arms and suit:** 33 plates and 12 servos, which is 39 plates in all.

| Energy | FE |
|---|---|
| Pressing 39 plates | 93,600 |
| Welding | 80,000 |
| First full charge | 200,000 |
| First dressing | 10,000 |
| **Total** | **383,600** |

One uncooled dynamo needs 8.0 minutes and 6 coal, with water 5.3 minutes and 4 coal. The time sink is mining and building, not waiting.

### 11.4 Cradle
- **Use** opens the screen: ichor, growth, a slot for a DNA sample, one display of its strand, *Bond*, *Let go*. The symbiote in the tank is clicked to take it.
- **Sneak+use with an empty hand** pours in 10 of your XP points (200 mB), repeating every 5 ticks.
- **Dye** sets the glow colour (default cyan).
- A spore grows through 4 visible stages of 1,000 mB each, 4,000 mB in total.
- *Bond* needs full growth, a chosen awake strain, an `EMPTY` host and no suit on.
- Clicking the tank turns a grown symbiote with a chosen strain into the item `symbiote`, for storage. It can be put back into any cradle. Bonding happens only at a cradle.
- *Let go* is severance, with an empty cradle, at no cost. It ships in milestone 1 so nobody is trapped by the choice.

### 11.5 Forms

| | `rivet` | `reaver`, stage I | `stalker`, stage I |
|---|---|---|---|
| Armour / toughness / reduction | 20 / 8 / 30% | 18 / 6 / 25% | 15 / 4 / 20% |
| Resource | 200,000 FE | 2,000 mB | 2,000 mB |
| Drain | 5 FE/t, 200 FE per point of incoming damage | 1 mB per 10 t | 1 mB per 10 t |
| Speed | -10% | +10% | +25% |
| Melee damage | +4 | +2 | 0 |
| Attack speed | -10% | +20% | 0 |
| Jump height | 0 | 0 | +1 block |
| Step height | 0 | 0 | full blocks |
| Mining speed | +25% | 0 | 0 |
| Swimming speed | -20% | 0 | +20% |
| Knockback resistance | 0.5 | 0.2 | 0 |
| Fall protection | 12 blocks | 8 blocks | 12 blocks |
| Empty | -40% speed, 10 / 4 / 0%, no abilities | 1 damage per 40 t, hides at 4 health | same |

### 11.6 Abilities

| Id | Input | Cost | Cooldown | Effect |
|---|---|---|---|---|
| `arc_lance` | R tap, Rivet | 1,500 FE, 12 heat | 12 t | 8 damage, 64 blocks (config `repulsorRange`), instant beam |
| `arc_lance_charged` | R hold 20 t, release | 6,000 FE, 40 heat | 12 t | 16 damage and knockback 2 to everything in line |
| `servo_leap` | V hold 1 to 15 t, release | 2,000 FE, 15 heat | 20 t | 3 to 6 blocks up, 4 in the look direction |
| `visor_lamp` | Sneak+V, Rivet | 10 FE/t | none | Night vision on/off |
| `lash` | R, Reaver | 20 mB | 20 t | 180° sweep, 5 blocks, 8 damage to everything hit |
| `feast` | Passive, Reaver | none | none | A melee or Lash kill heals 2 health |
| `pounce` | R, Stalker | 25 mB | 30 t | Dash of up to 8 blocks, 11 damage to the first target, 22 from behind |
| `cling` | Push against a wall, Stalker | 2 mB per 10 t | none | Climb 0.2 blocks/t, sneak to hold still |
| `tendril` | V, hold to reel | 20 mB | 10 t | 24 blocks. Block: up to 24 blocks/s, momentum kept. Mob: yank up to 40 max health, otherwise you go to it |
| `echo` | Sneak+V | 40 mB | 200 t | Outlines living things within 24 blocks for 100 t, makes a vibration |

A swing, dash or reel resets fall distance while it lasts. In creative mode nothing costs anything, but scenes still play.

Also in milestone 1: heat, hunger, starvation, healing (40 mB per health point, 1 per 20 t after 60 t without damage), XP going to the symbiote, fire ×1.5 and 2 mB per tick, sonic boom ×1.5 on symbiotes and a 40-tick power cut on Rivet, 25% energy loss from lightning.

### 11.7 Scenes

| Timeline id | Ticks | Beats in |
|---|---|---|
| `rivet_dress` | 120 | 5.2 |
| `rivet_undress` | 60 | 5.3 |
| `rivet_eject` | 24 | 5.3 (folds up into the pack) |
| `rivet_unfold` | 24 | the pack back into the suit |
| `symbiote_first_bond` | 80 | 5.7 |
| `symbiote_manifest` | 50 | 5.6 |
| `symbiote_retract` | 24 | 5.6 |
| `refuse_suit` | 30 | 5.8 |
| `refuse_symbiote` | 20 | 5.8 |
| `severance` | 100 | 5.8 |

Loops: arms idle (following you), arms welding, press ram, four culture stages, back tendrils idle and bristling, veins pulsing.

### 11.8 Also included
- Keys G, R and V. HUD for both paths. Creative tab. Advancements: *SculTech*, *Some Assembly Required* (finish a Rivet), *Riveted* (be dressed), *It Shrieked Back* (take a spore), *Second Skin* (first bond), *It Will Not Share* (be refused).
- Commands for testing: `/scultech form`, `/scultech host`, and `/scultech timeline`, which freezes any scene at any tick for screenshots.

**Not in milestone 1:** alloys, flight, modules, four arms, dynamo towers, ichor as a fluid, sculk network, organs, Howler, specials, stages II and III, swinging, dissonance, JEI, Jade.

### 11.9 Done when
1. From a new survival world, both paths can be completed without commands, each in about 2 to 3 hours.
2. All nine scenes are right in first and third person, with wide and slim skins, and for a second player who arrives halfway. Each key frame has been photographed and judged by eye.
3. A dedicated server starts without client classes, and leaps and tendrils cause no "moved too quickly" kicks or rubber-banding.
4. The user has played it and likes the gantry and the first bond.
5. Every row below passes as an automated game test:

| Case | Expected |
|---|---|
| Suit while hosting, bond while suited, both by command | Refused, nothing lost |
| Every scene stopped at every beat | Exactly one suit, exactly one symbiote |
| Death, with and without `keepInventory` | Suit dropped once or kept once. Symbiote stays at 400 mB |
| Logout, dimension change, respawn | Finished forms stay, unfinished ones are off, attributes rebuilt |
| Full inventory, Curse of Binding | As in section 2 |
| Dispenser or command into an armour slot | Moved out, never deleted |
| Pad or arm broken mid-scene | Suit in the player's inventory |
| Spectator, invisibility | Form paused and hidden. When invisible, the shell hides and the glow stays at 30% |
| Catalysts next to a cradle | The XP is counted once, by the cradle |
| Damage table in section 6 | Matches within 0.05 |

### 11.10 Order of work
1. **Proof:** one plate flies from a dummy arm onto a walking player's arm, seen in first person, third person and by a second client. Nothing else starts before this looks right.
2. Form state, timelines, the freeze command, the one-form rule and its tests.
3. Pad, arms and `rivet_dress` in plain grey boxes. Then real textures.
4. Symbiote shell and its scenes.
5. Abilities and HUD.
6. Dynamo, conduit, press, welding, probe, cradle, recipes.
7. Photo review, dedicated server test, play test by the user.

---

## 12. Riskiest assumptions, and what goes first

1. **Rendering on a beta loader.** First-person hands changed recently. The needed hooks exist in the 26.4.1 code (`RenderArmEvent`, render-state modifiers, HUD layers), but nobody has tried them here yet. That is why the proof comes first.
2. **The arms must look as if they touch you.** Hence fixed arm positions, a locked pose and one choreography.
3. **Art made by code can look flat.** Three-colour palettes, big shapes, strong glow, constant small motion, and judging frozen frames early.
4. **Six seconds must stay fun.** It only happens at home, and four arms cut it to 86 ticks. There is also a speed setting.
5. **Tendrils must feel good, also with lag.** They need the most tuning by hand. Fallback: a fixed-speed pull.
6. **Listening may confuse people.** The live tally has to explain it alone. Fallback: strains woken by an item.
7. **Other mods that change player models or armour slots.** Best effort, no promise.

**Cut in this order if needed:** `echo_chamber` organ, Salvo, `ore_lidar`, symbiote at the foot of the bed, Howler, the boss.
**Never cut:** the one-form rule and its refusal scenes, the gantry, the nanobot flood, choosing the strain, the eyes opening.

---

## 13. Decisions the user may want to change

| Question | Picked |
|---|---|
| Can you switch paths later? | Yes, at a machine, for a fee, without losing progress |
| Which suits does the robot gantry put on you? | Only Rivet, the first one. The two higher suits go on anywhere |
| How do you choose a symbiote? | By the noises you raise it with, then you confirm. Three strains, organs and a colour |
| Can the symbiote fly? | No. It climbs, reels, swings and glides. Flight belongs to tech |
| Does the gantry scene show you from outside? | Yes, with a cut to first person for the helmet. Can be turned off |
| How long is the first suit-up? | 6 seconds, 4.3 with four arms |
| Do you lose anything on death? | The suit drops like armour. Symbiote and nanobots stay in you, but weakened |
| How expensive is the nanobot tier? | A nether star, netherite scrap and a running nanite vat |
| Do suits take enchantments? | No. Modules and organs do that job |
| Is there a boss? | Yes, last, and optional |
| Names | Rivet, Courier, Swarm. Reaver, Stalker, Howler |

---

*Checked in the unpacked 26.4.1 and NeoForge 26.4.1.5-beta code: vibration frequencies, armour formula and values, the order of death event and sculk catalyst, Silk Touch on sculk blocks, shriek length, default keys, the sound and particle names used here, and the NeoForge hooks for flight, arm rendering, attachments and energy. Speeds, costs and play hours are design values and still need play testing.*
