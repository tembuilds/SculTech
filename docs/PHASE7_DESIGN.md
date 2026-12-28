# Phase 7: the Starling suit

Status: **approved on 2026-12-26 and built.** How each part works: `docs/notes/starling_{rules,look,flight,gantry}.md`.
Replaces the "Courier" of DESIGN.md 4.3 and the cindersteel recipe of 4.1.

Name: its eight parts fly like a flock and become one shape on you.
Look: slim, pale ceramic shells over a graphite frame, violet seams and thrusters, swept-back fins on shoulders and calves, a narrow visor. No red and gold, no round chest light.

## 1. Calling it
- Hold **G** anywhere: standing, running, falling, swimming, in any dimension. 80 ticks (4 s). You can move at 60% speed, but not attack.
- Eight parts, each on its own curved path with a thruster trail, from the direction of the suit's home (other dimension: from above). They lock at ticks
  14 right arm, 22 left arm, 32 chest, 38 back, 46 pelvis, 54 left leg, 62 right leg, 74 helmet. Each lock: its own metal sound, one semitone higher than the last, a ring of sparks, a short push.
  From then on that part protects.
- Costs 25,000 FE from the suit. With less: "Your Starling has no power."
- G again while it comes: the parts turn around. G while wearing it: the parts fly off (30 ticks). In flight: "Land first."
- **Where it is while you do not wear it:**
  1. **Home**: the gantry pad where you last put it on or hung it up. It comes from there at any distance and flies back when you take it off, if the pad is free. At home it charges from your base, while someone is near.
  2. **With you**: home is taken, broken, or not there. It waits unseen. It uses the same place as the folded Rivet, so meanwhile no other suit and no symbiote. Sneak + G gives it to you as an item, G on an empty pad hangs it up.
  3. **An item**, when you or someone else took it off a pad. Hang it on a pad and put it on once: that pad is its new home.
- Only its owner can call it, and a pad does not dress a stranger in it. Whoever takes it off the pad by hand can become the new owner.
- G does the first that fits: running scene, worn suit, folded Rivet, pad under you, symbiote, then the Starling. So Rivet and symbiotes work as before.

### Never lost, never doubled
The flying parts are only drawn. The suit is one item that changes place within one server tick.

| What happens | Result |
|---|---|
| Logout or dimension change while parts fly | The call ends, the suit is with you |
| Death, worn or coming | It flies home if home is loaded and free, else it stays with you through the respawn. It never drops. keepInventory: stays on. Hardcore without a home: drops |
| Armour on, inventory full | You are asked first, as today: G again drops the armour |
| Home far away | The server loads it without stopping and only then sends the parts. No answer after 5 s: a message, nothing changed |
| Server crash | You are saved right after a call, so at worst a second copy stays at home. It is recognised by its id and removed. After sending it home the gap is the one a vanilla chest has too |

## 2. Flight
| | Keys | Speed | FE per tick |
|---|---|---|---|
| Start | double-tap jump, or V (jump start, also catches a fall) | | V: 5,000 once |
| Hover | W A S D, jump = up, sneak = down | 6 blocks/s | 80 |
| Fly | sprint + forward: goes where you look | 20 blocks/s | 160 |
| Boost | hold V | 36 blocks/s | 500 |
| Stop | touch the ground, or double-tap jump | | |

(Elytra with rockets: about 33 blocks/s.)
- Body upright in a hover, flat in fast flight, banks up to 35 degrees into turns, three-point landing after a fast one. The camera banks 8 degrees, can be turned off.
- Thrusters at boots, palms and back: pixel flames that grow with speed, a trail while boosting.
- **Low power**: at 20% amber gauge, beep and "Flight left 1:31" in the HUD. At 8% red, a beep each second, no more boost. At 0 you do not drop: you sink at 8 blocks/s and land unhurt.
- A sonic boom cuts the power for 2 s. You sink, then it catches you.
- Server setting: flight allowed.

## 3. Laser: the Cutter
- Hold **R**, on foot, hovering or flying, not while boosting. Range 48 blocks. Stops at the first creature or block. Breaks no blocks.
- 8 damage every half second, rising to 12 after 2 s on the same target. Sets it on fire. Armour counts. Players take x0.6, as with all abilities.
- 300 FE per tick. After 5 s without a break the vents open: laser off for 3 s, heat back to 0. Flight goes on.
- Look: solid pixel beam with a stepped violet shell and moving notches, sparks and a glowing spot where it hits, no smooth glow. A hum that rises with the damage.

## 4. Stats
| | Rivet | Starling |
|---|---|---|
| Armour / toughness / reduction | 20 / 8 / 30% | 20 / 12 / 50% |
| Taken from a hit of 20 | 5.6 | 3.6 (netherite 7.2) |
| Energy | 200,000 FE | 1,600,000 FE |
| While worn | 5 FE/t | 15 FE/t |
| Fall damage | 12 blocks more | none while powered |
| Melee, walking, mining, step | +4, -10%, +25%, none | +6, +10%, +50%, +0.4 |
| Knockback resistance | 50% | 40% |
| Module places | 3 | 5 |

A full charge: 89 min on foot, 14 min hovering, 7.6 min flying (9 km), 2.6 min boosting (5.6 km), 4.2 min of laser. Protection costs 200 FE per point of damage, as with the Rivet. Lamp on sneak + V.

## 5. Making it
| New item | From |
|---|---|
| 2 Layered Cindersteel | composite plate, netherite scrap, 2 blaze powder |
| Cindersteel Plate | press, 40,000 FE (200 t at 200 FE/t) |
| 2 Homing Chips | echo shard, ender pearl, 2 logic boards, copper coil |
| 2 Thrusters | breeze rod, 2 blaze rods, 2 cindersteel plates, 2 servos |
| Cutter Emitter | 2 diamonds, amethyst block, flux core, cindersteel plate |
| Dormant Star Core | nether star, 4 flux cores, 4 cindersteel plates |
| Star Core | press, 1,500,000 FE (1,500 t at 1,000 FE/t) |
| Starling Core | star core, cutter emitter, 2 logic boards, 4 gold ingots |

The gantry then welds eight sections, 400 ticks at 500 FE/t each:

| Section | Cindersteel | Chips | Thrusters | Other |
|---|---|---|---|---|
| Left leg, right leg | 3 each | 1 each | 1 each | |
| Pelvis | 2 | 1 | | |
| Chest | 5 | 1 | | |
| Back | 4 | 1 | 2 | |
| Left arm, right arm | 3 each | 1 each | 1 each | |
| Helmet | 2 | 1 | | tinted glass |
| **Total** | 25 | 8 | 6 | 1 |

In all: 1 nether star, 18 netherite scrap, 4 echo shards, 3 breeze rods, 36 cindersteel plates, 28 composite plates, 41 iron plates, 10 logic boards, 5 flux cores, 24 blaze rods, 2 diamonds.
Energy: 4,806,400 FE + first charge 1,600,000 = 6.4 million (Rivet counted the same way 0.38 million: 17 times as much).
One dynamo with the best cooling: 45 min. Four: about 18 min with one press.

## 6. Gantry
- Same pad and arms. Same hologram, three-colour painting (shells, frame, lights) and module tab.
- Same supply slots; what they take follows the docked core: 1-3 cindersteel, 4 thrusters, 5 chips, 6 tinted glass. Leftover Rivet parts stay and can be taken out.
- Stepping on the pad: the parts leave the hooks and fly onto you. 10,000 FE from the pad, nothing from the suit.
- Existing modules fit from the start, except Leap Jets (flight replaces them). Focus Lens strengthens the laser, Reserve Cell gives +50%. Phase 8 goes through all of them and adds new ones.

## 7. Also
- HUD: the tech panel, in flight also speed and flight time left. Guide page, recipes, JEI, advancements, creative tab, commands.
- Config: section `starling` with the stats, energy, prices, speeds and laser numbers above. Fixed in the code: weld time, module places, scene lengths, and what it shares with the Rivet (10,000 FE for dressing, cooling, 200 FE per point of damage, the 2 s power cut).
- Rivets, pads, old worlds unchanged.

## 8. For the build (not for the player)
- `SuitData` gets a kind (missing = Rivet). It decides sections, needs, weld time and power, capacity, module places. Saved ranges widen to 8 sections and 5 modules. Do this split first with the Rivet alone and all tests passing.
- Pad slot numbers stay. Count only supplies that fit the docked kind.
- Home = dimension + position + suit id with the player, server only, never sent. Owner + id in the item. The pad decides: no match, no call. Taking the suit out by hand clears the owner. A returned suit does not dress anyone until the pad was empty once, and by stepping on it only its owner.
- Call: own ticket type (3x3, timeout), poll `getChunkNow` in the player's tick, check every condition again in the tick of the move, armour off first, empty the pad slot, then wardrobe + vitals + form, then save the player.
- Send home: ticket at the start of the scene; forget on the player, dock, else keep with the player. `Forms.died`: before the line that hands stowed suits to the inventory.
- "With you" is `stowed` plus the kind in `FormState`; never drawn as the Rivet pack.
- Scenes have no machine; their anchor is the point the parts come from, at most 48 blocks away. Loose parts are drawn in the world (level render events), locked ones by the player layer.
- Flight: `CREATIVE_FLIGHT` modifier only, never `mayfly` or the fly speed. The client moves, as leap and pounce do. Mode and laser are synced, unsaved fields of `FormState`.
- Price by what the server measures over 10 ticks, never less than what the client says. In the air for 80 ticks without the flag = flying.
- Power cut and open vents are two separate locks. Sinking is a state of its own until ground, water or power, also when the suit is taken away by command.
- V needs a new press after the jump start. In flight R always fires; sneak + V stays the lamp.
- Laser: wish on/off like CLING, server aims each tick, damage type `cutter` in the tags of `arc_lance`; next hit 10 ticks after the last one that landed; also the ender dragon.
- Lying flat is only the picture: elytra fields of the render state, hitbox as standing.
- `c:plates/cindersteel`, not `c:plates/iron`.
