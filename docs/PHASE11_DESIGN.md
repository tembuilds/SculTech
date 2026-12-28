# V9: the strand with four tentacles

Status: **approved on 2026-12-27** as written, under the name GRAPPLER; players are not grabbed by default.
**Built** the same day. Checklist: `docs/TEST_CHECKLIST.md`, section V9. Notes: `docs/notes/abilities.md`, `symbiote.md`.
Everything marked "config" can be changed there. No existing strand, world or symbiote changes.

## 1. Name
| Name | Why |
|---|---|
| **GRAPPLER** (recommended) | Grips walls and wrestles enemies. Same form as Reaver, Stalker, Howler |
| **WEAVER** | Four limbs, each doing its own work. Sounds calmer, fits the building side |
| **KRAKEN** | Understood at once, but it is a sea creature |

## 2. Look
- Four tentacles from a ridge along the spine: two at the shoulder blades, two at the lower back. Thick at the root, thin at the end, each with a three-fingered claw.
- Tight dark second skin like the others, bare forearms, suckers and veins in the player's glow colour. DNA sample colour: rose.
- Folded: about 2 blocks long, the upper two over the shoulders, the lower two near the ground. They stretch to reach things.

## 3. Stats (config)
| | Grappler | Reaver | Stalker | Howler | Brood |
|---|---|---|---|---|---|
| Armour / toughness / reduction | 16 / 5 / 20% | 18 / 6 / 25% | 15 / 4 / 20% | 16 / 4 / 20% | 14 / 4 / 15% |
| Knockback resistance | 40% | 20% | 0 | 30% | 10% |
| Safe fall | +10 | +8 | +12 | +8 | +8 |
| Melee / attack speed | +1 / 0 | +2 / +20% | 0 / 0 | 0 / 0 | +1 / 0 |
| Walking / step | -5% / 1 block | +10% / - | +25% / 1 block | +5% / - | 0 / - |
| Mining | +25% | 0 | 0 | 0 | 0 |

Weak to fire and sonic booms, like every symbiote. Its own weakness: slow on open ground, and only one enemy at a time.

## 4. Controls
No new keys.

| Keys | Hands free | Holding a creature |
|---|---|---|
| **R** | Strike | Slam it into the ground |
| **R**, hold | Grab what you look at | Throw it. Longer = farther |
| **Sneak + R** | Ground slam | Set it down |
| **Left click / right click** | Break and place blocks up to 10 blocks away | the same |
| **V**, **Sneak + V** | Tendril and Echo, as with every strand | the same |

**Climbing**
| Keys | |
|---|---|
| Jump twice quickly (within 7 ticks) | The tentacles take hold: on the ground, at a wall, in the air. Again: they let go. Never by themselves |
| The same in Creative | Sneak as well; without it the two taps are for flying |
| Then: walk on the ground | They lift you about a block and carry you. Sneaking: your own feet |
| Then: walk into a wall, or fall near a wall or ceiling | Grip |
| W A S D | Move where you look: up, down, sideways, around corners, across ceilings |
| No key | Hang still |
| Jump once | A normal jump, and they catch you again. On a wall with W: leap where you look |

## 5. Abilities (config)
| | Range | Effect at stage I / II / III | Ready again |
|---|---|---|---|
| Strike | 6 blocks | 6 / 8 / 10 damage to one enemy | 0.8 s |
| Ground slam | 6 blocks | 10 / 13 / 16 damage within 3 blocks of the spot | 4 s |
| Slam, holding | - | 8 / 10 / 12 to the held one, half to others within 2.5 blocks | 1.5 s |
| Grab | 8 blocks | Holds up to 60 max health for 8 s | 1 s after letting go |
| Throw | about 20 blocks | up to 10 damage on impact, also to whoever it hits | - |
| Climb | grips 4.25 blocks away | 5 blocks/s | - |
| Blocks | 10 blocks | Normal mining speed, also while hanging | - |

`abilityDamage` and `pvpDamage` apply as for all abilities. Ichor: 20 to 40 mB each, free by default (`wornIchorCost` = 0).

**Climbing**
- Needs a wall or ceiling with room for at least two tentacles. The floor alone does not hold you, so it is not flight.
- No fall damage while gripping. Does not work in water or lava.
- All other abilities work while hanging.

**Grabbing**
- Creatures only: no items, boats or carts. The creature hangs 4 blocks in front of you, where you look. It cannot walk or bite, but a skeleton still shoots and a creeper still explodes.
- Never: bosses (`c:bosses`), and anything in our own tag `scultech:cannot_be_grabbed`.
- Your own pets can be carried and set down, not hurt.
- You lose your grip after 8 s, on a hit of 8 damage or more, or when a wall comes between you.
- **Players: off by default** (`grabPlayers`). When on: 3 s at most, and only where PvP and teams allow it.

**Blocks**
- It is your normal reach made longer, so tool requirements, claims, spawn protection, adventure mode and game rules apply by themselves.
- Places the block in your hand. When the stack runs out, the next one of the same block comes from your inventory.
- Chests, doors and levers work from there too. Hits with a weapon keep their normal reach.

## 6. Upgrades
The shared branch (Thick Hide, Long Tendril and so on) stays. Own branch, same prices as the others:

| Tier | Fighting | Building |
|---|---|---|
| 1 | **Long Reach**: strike and grab +3 blocks, blocks +4 | (same) |
| 2 | **Heavy Catch**: holds up to 120 max health, 4 s longer | **Swift Climb**: climbs 50% faster, grips 6 blocks away |
| 3 | **Wrecker**: slams and throws +4 damage | **Fetch**: what you break from afar goes into your inventory |
| 5, one at a time | **Double Grasp**: holds two at once. R smashes them together | **Four Hands**: breaks or places up to 4 blocks in a row. Sneak = one |

## 7. Animation
| State | What the tentacles do |
|---|---|
| Idle | Each sways at its own pace and looks towards enemies |
| Climbing | Each grips a real block, lets go when it is stretched too far and reaches for the next. Never all at once |
| Holding | One or two wrap around the creature, the others go on |
| Attacking | Draw back, shoot out, hit, swing back |
| Blocks | One reaches the block; placing carries it there |
| On and off | Grow out of the spine one by one, fold back in the reverse order |

First person: nothing is drawn within 1.5 blocks of your eyes or over the crosshair. You see claws that grip, hold or work.

## 8. Everything the other strands have
- **Research puzzle**, new rule: *"Reach every anchor from the side its arrow shows."* 64 new dishes, with hints.
- Preview in the researcher and cradle, DNA sample, symbiote item, own shape on the body and stance.
- **HUD:** four small claws right of the hotbar show what each tentacle does. For a held creature: its health and the seconds left. Corners at the crosshair when something can be grabbed.
- Guide page, upgrade page, JEI, creative tab, commands, config section `tentacles`, own sounds from vanilla ones.

## 9. For the build (not for the player)
- `FormType`, `Strain`, `Upgrade`, `Wish`, `Kind`, `Law`: new constants at the end only (sent by number, saved by name).
- Climbing: the client moves, as with `cling`; the server looks for the grips itself (`Aim`, same code on both sides) and calls `carry`. Otherwise it ends.
- Which block each tentacle grips is worked out by every client from what it sees; only "gripping", "holding whom" and strikes are sent.
- Holding: state in `Motion`, moved each server tick. Ends with death, logout, dimension change, retracting, unloaded chunk. The creature keeps no trace of it in the save.
- Grab, strike and slam ask the attack event first, so claim mods can forbid them. Slams break no blocks.
- Blocks: `BLOCK_INTERACTION_RANGE` in `FormAttributes`, as Long Arm. Mining in the air: as `Mining.steady`. Four Hands: each block by itself through `gameMode`, as `BoringGauntlet`.
- Tentacles: `Tendrils` and `Strands`, with a target for each chain.
- Law: `Dish.turned` must turn the arrows too. Growth from two sides on the same beat counts as wrong.
