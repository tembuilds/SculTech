# Update 10: the SculTech suit

Status: **waiting for approval.** Nothing of it is built.
All numbers go into the config unless section 7 says otherwise. Section 6 lists what to decide.

## 1. Look
![Concept beside the logo](images/scultech_concept.png)

The drawing shows shapes and colours, not the final model.

| | Logo | Suit |
|---|---|---|
| Sides | Seen from the front: tech left, sculk right | The same. So the wearer's **right arm is tech, the left arm is sculk**. From behind it is the other way round |
| Tech half | Iron plates, copper crest and cheek, amber eye slit, grille | All four on the helmet. Angular plates with copper edges and amber lines on the body |
| Sculk half | Near black, cyan veins, three uneven eyes, two feelers | All four on the head. Lumpy shoulder that sits higher, claws, one thick calf |
| Seam | Torn, cyan edge | Torn over head, chest and back. Every few pixels a tendril grips the plate or a circuit runs into the sculk. White where both glows meet |

- **Front:** in the middle of the chest sits the heart, half amber, half cyan. It beats with the veins.
- **Side:** seen from one side only, it looks like a pure suit or a pure symbiote.
- **Back:** one thruster on the tech shoulder, two folded tendrils on the other.
- **In flight:** amber exhaust right, the tendrils trail behind on the left.
- **First person:** tech arm right, sculk arm left, also for left-handed players.
- **Paint:** three colours for the tech half, as on the other suits. The sculk half stays cyan. The item shows the split and the paint.

**Putting it on, 2.5 s:** sculk grows from the left foot while plates lock on from the right foot. Both reach the chest at 2 s, the seam closes upwards, and the heart flashes. Taking it off is the reverse in 1.25 s. Sounds: wet growth on the left, soft clicks on the right, one shared deep tone at the flash.

## 2. Stats
| | RIVET | STARLING | SILT | **SculTech** |
|---|---|---|---|---|
| Armour / toughness / reduction | 20 / 8 / 30% | 20 / 12 / 50% | 20 / 16 / 50% | **24 / 20 / 70%** |
| Taken from a hit of 20 | 5.6 | 3.6 | 1.3, with an empty reserve 3.3 | **1.2**, without FE 2.6 |
| Energy | 200,000 FE | 1,600,000 FE | 4,000,000 FE | **8,000,000 FE** |
| While worn | 5 FE/t | 15 FE/t | 40 FE/t | **60 FE/t** |
| Melee / walking / mining | +4 / -10% / +25% | +6 / +10% / +50% | +8 / +20% / +75% | **+10 / +25% / +100%** |
| Knockback resistance | 50% | 40% | 50% | **60%** |
| Healing | none | none | none | **1 health per second, from 3 s after a hit** |
| Fly / boost, blocks per second | - | 20 / 36 | 26 / 46 | **30 / 54** |
| Beam, every half second | - | 8 to 12, 48 blocks | 10 to 16, 24 blocks | **12 to 20, 64 blocks** |
| Module places | 3 | 5 | 7 | **7** |
| A full charge, on foot / flying | 33 min / - | 89 / 7.6 min | 83 / 12 min | **111 / 17 min** |

| | Reaver | Stalker | Howler | Brood | Grappler | **SculTech** |
|---|---|---|---|---|---|---|
| Armour / toughness / reduction | 18 / 6 / 25% | 15 / 4 / 20% | 16 / 4 / 20% | 14 / 4 / 15% | 16 / 5 / 20% | **24 / 20 / 70%** |
| Taken from a hit of 20 | 7.6 | 10.7 | 10.0 | 12.0 | 9.7 | **1.2** |
| Melee / walking | +2 / +10% | 0 / +25% | 0 / +5% | +1 / 0 | +1 / -5% | **+10 / +25%** |

**Each weakness hits one half only:**
- At 0 FE: no flight, beam or tools, and half the reduction. The sculk half goes on working.
- A sonic boom switches the tech half off for 2 s.
- While you burn, the sculk charge does not refill.

The old forms keep their specialities: climbing and building (Grappler), stealth (Stalker), passing through walls (SILT).

## 3. Abilities
**One rule: R is the tech arm, V is the sculk arm, both together is fusion.** Tap is small, hold is big. No new keys, and nothing needs Sneak, so all of it works in flight.

| Ability | Side | Keys | What it does | Cost | Ready again |
|---|---|---|---|---|---|
| **Beam** | Tech | Hold R | Laser, 12 damage every half second, 20 after 2 s on one target. Overheats after 7 s | 600 FE/t | 3 s after overheating |
| **Nanoforge** | Tech | None, with an empty hand | Hit: blade, 12 damage. Mine: the right tool. Hold use: shield | 200 FE per use | - |
| **Thrusters** | Tech | As on the other suits: Jump twice. Boost: press Sprint again while flying, and hold it | Full flight, see below | 160 / 320 / 1,000 FE/t | - |
| **Tendril** | Sculk | Tap V | Pulls in an enemy of up to 80 max health and holds it 1.5 s. Anything heavier, or a block, pulls you. 32 blocks | 10 charge | 0.8 s |
| **Sonic Blast** | Sculk | Hold V for 0.6 s, let go | 16 damage through armour, 32 blocks | 30 charge | 3 s |
| **Infest** | Sculk | None | Monsters that the sculk arm touched in the last 5 s rise again when they die and fight for you. 3 at once, 30 s | 15 charge each | - |
| **Crossfire** | Fusion | Tap R and V | Tendrils hold up to 5 enemies within 16 blocks for 3 s. The beam sweeps across them, 12 damage every half second | 60,000 FE, 40 charge | 20 s |
| **Confluence** | Ultimate | Hold R and V for 1.5 s | The seam opens. For 2.5 s everything hostile within 16 blocks is dragged to you, then light and sound burst: 60 damage. What dies rises, without the limit of 3. Breaks no blocks | 500,000 FE, 100 charge | 3 min |

- **Charge:** 100. Refills 2 per second, also while the suit is off, and 20 per monster killed. Ichor is never used.
- **Infest:** never players, pets, villagers or bosses. The first death drops everything as usual, the second nothing.
- **Players** take 0.6 times the damage, as with all abilities. Teams and the PvP rule count.
- **Passive:** night vision in the dark, no fall damage with power, 1 block step. Wardens, shriekers and sensors take you for their own, also while the suit is off. Warden darkness does not touch you.
- **Left out:** the sense of the symbiotes and the ability cards. Both would need a third key.

**Flight:** the suit flies fully from the moment you have it, without any module.

| | Keys | Speed |
|---|---|---|
| Start, also out of a fall | Jump twice | - |
| Hover | Walk keys, Jump up, Sneak down | 9 blocks/s |
| Fly | Sprint and forward, you go where you look | 30 blocks/s |
| Boost | Sprint again, hold | 54 blocks/s |
| Stop | Land, or Jump twice | - |

- Every ability works in the air. A tendril to a block pulls you there, then you fly on. During Confluence you hover on the spot.
- Without FE, or for 2 s after a sonic boom, you sink slowly and land unhurt, as with the other suits.

**HUD:** one dial beside the hotbar, split like the chest. Left half tech: FE, and heat as a thin line. Right half sculk: charge. In the seam the two fusion cooldowns. It uses the same place as the other panels.

## 4. Making it: the Fusion Chamber
| Step | Where | From | Gives | FE |
|---|---|---|---|---|
| 1 | Cradle, researcher | 3 spores, 12,000 mB ichor, 3 DNA samples | Howler, Brood, Grappler | 0 |
| 2 | Wear each one and hunt | 6,900 mB from kills each | All three **fully grown**: one last upgrade learned | 0 |
| 3 | Nanobot Fabricator | everything for the SILT | SILT Implant | 19,348,400 |
| 4 | Laser Focuser | Nano Wafer, 2 resonant membranes, echo shard, 37.5 s | Living Circuit, 4 needed | 4 x 1,724,500 |
| 5 | Crafting | Star Core, 4 Living Circuits, 2 netherite ingots, 2 sculk catalysts | Seam Core | 3,244,000 |
| 6 | Fusion Chamber | 3 symbiotes, 16,000 mB ichor, SILT Implant, Seam Core, 8 cindersteel plates | **SculTech suit** | 30,353,600 |

| In all | SILT | SculTech |
|---|---|---|
| **FE** | 19,348,400 | **59,844,000** (3.1 times, as SILT to STARLING) |
| Four dynamos on blue ice | 34 min | 104 min |
| Ichor | 15,000 mB | 49,000 mB, plus 20,700 mB from kills for the upgrades |
| Nether stars | 2 | 3 |
| Netherite scrap | 29 | 44 |
| Echo shards | 4 | 8 |
| Grown symbiotes | 0 | 3 |

Each symbiote teaches one ability: the Grappler the tendril, the Howler the blast, the Brood the infesting.

**The chamber:** 5 wide, 5 high, 3 deep, 26 blocks, 731,800 FE with its parts, once.

| Block | Count | Made from |
|---|---|---|
| Fusion Casing | 23 | 4 from cindersteel plate, 2 composite plates, 2 resonant membranes |
| Fusion Heart, in the floor | 1 | incubation cradle, cutter emitter, 2 homing chips, sculk catalyst, 3 cindersteel plates |
| Flux Injector, tech side | 1 | 2 flux cores, thruster, 2 cindersteel plates |
| Ichor Injector, sculk side | 1 | ichor tank, 2 resonant membranes, 2 bone blocks, sculk catalyst |

- There is only one kind of casing. When the chamber is complete, each one turns into plating, sculk or seam, depending on where it stands.
- **Ghost outline:** place the Heart and every missing block shows as a ghost in the world, a wrong one in red. The Heart's screen counts what is missing and turns the outline off.
- Items go in at the Heart, FE at the Flux Injector, ichor at the Ichor Injector, by hand or pipe.

**Fusing, about 1 to 2.5 minutes:**
1. All items, 30,000,000 FE and 16,000 mB must be in the chamber. Then it starts.
2. Each side has a valve. The pressure behind it keeps changing, so the same valve setting gives more or less flow. Open the weaker side and throttle the stronger one until both needles meet.
3. Two players can share it, one at each valve.

| The flows are | Speed | Stability |
|---|---|---|
| Less than 8% apart | full, 60 s in all | recovers 6% per second |
| Up to 20% apart | half | falls 2% per second |
| Further apart | a fifth | falls 8% per second |

With both valves low nothing is lost, but it is slow. At 0% stability the fusion fails: progress is gone, and so is half of the FE and ichor used so far. **The items always stay.**

**In the world:** the plates hang on the right, the sculk creeps up on the left, and they grow towards each other with the progress. Bad balance makes the chamber shake and spark. Finale, 4 s: both halves snap together, a pulse of light runs through the chamber, and the suit stands there.

| It is interrupted by | Result |
|---|---|
| No player at the screen, logout, death, walking away | It pauses. Progress, FE and ichor stay. Go on whenever you like |
| Power or ichor cut off | Nothing: all of it is inside before it starts |
| A casing or injector broken | It pauses until the chamber is whole again |
| The Heart broken | Everything in it drops. The Heart keeps its FE, ichor and progress are gone |
| Server crash | Items are only used up in the last tick, in which the suit appears |

## 5. Storing, deploying, death
- **It lives in you, like the SILT.** Step into the finished chamber: the halves close around you in 4 s. From then on hold G anywhere: on in 2.5 s for 40,000 FE, off in 1.25 s.
- **Never with another form.** Before you step in, put other suits away and let your symbiote go. With it in you, gantry, cradle and fabricator refuse, and you get a message saying why.
- **Normal armour** is stored while the suit is on and put back afterwards, also with a full inventory. Stored armour does not protect.
- **The chamber is its dock:** paint, modules, upgrades, charging within 6 blocks. The sculk coil charges it too, also while it is off.
- **Taking it out:** in the chamber, 10 s, free. You get one item with modules, upgrades, colours and FE. Putting it back in, into you or someone else: 500,000 FE.

| What happens | Result |
|---|---|
| Death | The suit stays in you, FE too. Charge falls to 0. Your stored armour goes back into its slots before anything drops |
| Gravestone mod | It finds only your normal items and armour. The suit is never in the inventory, so it cannot be lost or doubled there |
| Hardcore | The suit drops as an item |
| Relog, other dimension, crash while it forms | It counts as off. Nothing is lost |

## 6. Please decide
1. **Is the SILT used up?** I recommend yes: it makes the suit the end of the tech path, and its modules come back to you. Otherwise the chamber takes a SILT Core and 4 Nanobot Canisters instead, for 4,000,000 FE less, and you keep your SILT.
2. **Three symbiotes, used up?** I recommend yes, one for each sculk ability. The cheaper version takes only one fully grown symbiote of any strand.
3. **Boost on Sprint.** V boosts on the other suits, but here V is the sculk arm. I recommend pressing Sprint a second time and holding it. Not Jump: that already means up, and twice means stop.

## 7. Upgrades, for phase 6
**Modules that fit:** Focus Lens, Shock Plating, Cooling Vents, Servo Boosters, Reserve Cell, Solar Skin, Boring Gauntlet, Sealed Helmet, Ore Scanner (Sneak + R), Overdrive Thrusters, Quarry Lens, Reflex Beacon, Long Arm, Gyro Frame, Magnet Coil, Deflector, Adaptive Plating. Not the nanobot modules, they need a SILT, and not Strike Fins and Leap Jets.

**Sculk branch**, in the tree on K, paid from kills as with the symbiotes:

| Tier | | |
|---|---|---|
| 1 | **Deep Well**: 150 charge | |
| 2 | **Barbs**: the tendril does 8 damage and holds 1.5 s longer | **Clear Tone**: blast +6 damage, +12 blocks |
| 3 | **Wide Infest**: 5 allies, 45 s | **Echo Chain**: the blast jumps to 2 more enemies |
| 5, one at a time | **Hive**: allies burst when they fall, 10 damage | **Undertow**: Confluence reaches 24 blocks and heals you for each enemy caught |

**Fusion upgrades** need a module in the suit and a sculk upgrade. 3,000 mB from kills and 1,000,000 FE each:

| | Needs | Does |
|---|---|---|
| **Living Beam** | Focus Lens, Clear Tone | The beam infests too |
| **Live Wire** | Shock Plating, Barbs | Whoever a tendril holds takes 4 damage per second |
| **Closed Loop** | Reserve Cell, Deep Well | While the charge is full, it makes 2,000 FE per second |

Guide: a chapter of its own with a large turning model, and a place on the opening page. Advancement: *Concord*, after *Grain by Grain* and *Second Skin*.

## 8. For the build (not for the player)
- **Order:** phase 3 brings the form, its data and the scenes, reachable by `/scultech` and the creative tab. Phase 4 abilities, 5 chamber, 6 upgrades and guide. No recipes before phase 5.
- **Names:** `FormType.SCULTECH`, `Host.FUSED`, scenes and modules: new constants only at the end, they are sent by ordinal. `SuitModule.MOST` stays 7.
- **Path:** the form is tech for energy and modules (`isTech`), and `FormEvents.kin` also says yes to `FUSED`. Every place that reads `path == SYMBIOTE` or `genome()` has to be looked at by hand. Places that ask for `FormType.SILT` become `implanted()` or stay SILT only, all old tests passing, before anything new goes in.
- **Implant:** the same attachment as the SILT's. `Implanting`, `ImplantTable` and `Deploying` move it, no second way in or out. Charge is a new field of `Vitals`; `Vitals.STREAM_CODEC` still has room, `FormState.STREAM_CODEC` does not (11 of 11): pack into the levels.
- **Learned upgrades** are a `Growth` in the suit's own component, not a `Genome`: a new `Strain` would appear in research, cradles and samples.
- **Keys:** the second key that goes down while the first is held makes it fusion. V acts when it comes up (tap) or after 0.6 s (hold). R starts the beam at once and gives it up when V follows.
- **Flight:** `FormType.flies()` says yes, its own `Flyer` in the config (`flyer()` gives every unknown suit the numbers of the STARLING). `FlightControl.press` is called by V today: boost needs its own way in, from the raw sprint key as `GrappleControl.listen` reads jump, so that "toggle sprint" works too. `AbilityClient.key` sends both keys of a flying suit to laser and boost before it looks at a tendril: branch off earlier. Reeling has to pause `FlightControl.steer`. Tests: start from the ground and out of a fall, all three speeds and prices, each ability in the air, empty, relog in the air, dedicated server.
- **Infest:** the creature itself comes back with a marker attachment and its targets replaced. Those with a brain instead of goals (piglins, hoglins, breeze) rise as a `Broodling`. Never saved, as the Brood's. Whom they may hurt: `Brood.mayHurt`. Tag `scultech:cannot_be_infested`.
- **Reuse:** `Cutter` beam, `Howl` blast, `Grapple` and `Tendrils`, `Multitool`, `NanoCombat`, `Flight`, `Swarm` targets. Nano Multitool and Combat Kit count as built in.
- **Seam:** one closed under layer over the whole body as in `SiltShape`, both halves above it at different heights. `flat_check.sh` and `skin_check.sh` for wide and slim.
- **Chamber:** the Heart holds everything and checks the shape; casings only point at it. Valves are sent, flows are worked out on the server. Energy per transfer fits an int: 30,000,000, buffer 32,000,000.
- **Cost test** beside `data_silt_chain`: 59,844,000 FE, chamber 731,800.
- Fixed in the code: scene lengths, module places, shape of the chamber.
