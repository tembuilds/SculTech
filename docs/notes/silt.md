# The SILT and its table

Design: `docs/PHASE10_DESIGN.md`. Package `silt` (table, items, menu), `form/Implanting` (the rules), `client/silt` (table, swarm, screen), `client/render/silt` (the suit itself).

## Rules
- `Implanting` is the only one that moves an implant between a table and a player. `form/ImplantTable` is all it knows of the table.
- The implant is an attachment (`ModAttachments.implant`), an item stack with `SuitData`. It is not synced: clients know `Host.NANITES` from `FormState`, the screen gets the
  stack through a hidden slot (`FabricatorMenu.SHOWN`), and the colours of the grains come with `FabricatorBlockEntity.View`.
- Nothing changes hands before the last tick of IMPLANT and EXTRACT. Whatever ends the scene earlier ends in `Implanting.interrupted`.
- `ImplantStation` and `StationMenu` hold what the fabricator shares with the fusion chamber (scultech.md): the implant inside, stepping in and out, charging, modules, colours. `ImplantTable` is what the scenes ask.
- Saving in the last tick: the side that gives is written last. A crash can leave a second implant, `FabricatorBlockEntity.dropCopy` throws the one in the table away.
- The grains are always slate and only their lights take the colour of the implant: painted red it looked like blood.
- Lying is a forced pose, not vanilla sleep: no spawn point, no skipped night. The server forces it in `Implanting.tick`, the client of that player in `SceneHold.lie`.

## The table in the world
- Two blocks like a bed. The block entity is in the foot. `FACING` points from the foot to the head.
- `FabricatorRenderer` and `Swarm` work in pixels of the model, head to the north, the foot block at z 0..16 and the head block at z -16..0. A lying player goes from z 16.3 (soles) to -13.7.
- `Swarm` is a function of the frame, nothing is remembered. The marks `SHUT`, `SHELL`, `SUNK`, `OPENS`, `OUT`, `PACKED` stand in `SceneType`, the sounds in `SceneType.surgery`.
- An implant that was taken out goes in at twice the rate: same scene, same sounds, 10 s.
- `FormVisual.of` gives null in both scenes: no renderer of a form may draw then. `FormStateModifier.lie` lays the model down and takes armour, cape and items off it.
- A module: `FabricatorBlockEntity.fitted` tells all clients, `Swarm.devour` plays 56 ticks. Whoever has the screen open hears it at once and sees it in the hologram.

## Screens
`SuitScreen` is what the gantry and the table have in common: tabs, paint, modules, monitor, power. A machine says the rest (`state`, `parts`, `burst`, `noise`). Its menu implements `SuitMenu`.

## Pictures
- `bash tools/silt_art.sh`: textures, models, icons, background, and the skin of the suit (`SiltSuitArt`, painted by where a pixel is on the body). Run it again after any change of `SiltShape`.
- `all.sh fabricator implant extract`: table and screen, the way in, the way out and in again in other colours.
- `lan.sh lanSilt lanSiltGuest`: a second player watches. `server.sh dedicatedSilt 0`: on a dedicated server, with death and the Nether in between.

## The suit: rules
- `form/Deploying`: out, in and back again. The implant never leaves the player, only its energy moves, into `Vitals` while the suit is out. `Implanting.current` and `change` know where it is.
- Armour goes into `Implant.armour` in the first tick of the way out and back in the last tick of the way in. Whatever ends it early (death, relog, crash, portal, spectator, command) goes through `Deploying.store`. On death it is back in its slots before anything drops.
- `form/Nanobots`: absorbs after armour and reduction, rebuilds, tells everybody in tenths (`FormState.swarm`), its owner exactly (`Vitals.nanobots`).
- `ModAttachments.CHARGE`: FE of an implant that is not out, for its owner's display only. Never saved.
- Numbers of flying and the dust stream (the STARLING's laser): `ModConfig.SYNCED.flyer(suit)`, one set for each suit that flies.

## The suit: look
- `SiltShape`: three layers. UNDER is thin, dark, always closed and moves with every limb: this one keeps skin from showing. SHELL and RELIEF lie over it and sink with the reserve.
- `SiltShape.reach`: the tick at which the swarm gets to a place. The painted mask `suit_spread.png` and the grains of `SiltGrains.front` come from the same function. All is covered at tick 37.
- `SiltRenderer.extract` takes hat, jacket, sleeves and trousers off as soon as the swarm is above them, and swaps the skin for a dark one when all is covered.
- `SiltBody` has a model for each tenth of the reserve. No two skins of limbs that meet may lie in one plane: `rank` and `SUNK` see to it, `bash tools/flat_check.sh` checks all levels, wide and slim.
- `SiltMotion`: what is followed on each client: thickness, the pace of the pixels, the last hit. `SiltGrains`: front, hit, streams. All of it a function of time.
- The face (visor slits, plate, chest light) is painted by `tools/SiltSuitArt.java`; only brow and jaw are raised, in `SiltShape`. After a change: `silt_art.sh`, `flat_check.sh`, `skin_check.sh`.
- Dust stream: `ability/Cutter` as for the laser, with `Cutter.dust(player)` where they differ (Slowness, damage type `dust`, nanobots used up). Drawn by `DustStream`. Config keys `siltDust…`; the old `siltCutter…` ones are not read any more.
- First-person shield: its pose is built anew, so it needs the camera's rotation (`SiltRenderer.submitArm`). Without it the shield faces one side of the world.
- Item: `items/silt_implant.json` and its model are written by hand, tinted with `scultech:paint` like the STARLING.
- `Flying`, `FlightPose` and `Flock` are shared with the STARLING. The trail is `SiltTrail`, the view closing `SiltVisor`.
- Sounds are worked out in `FlightSynth` (SWARM, RUSTLE, HUSH, SCATTER), played by `FlightView` and `SwarmSound`.
- HUD: energy outside, heat inside as on the others, the swarm in the middle (`hud/swarm.png`) and as a number. Retracted: only the swarm and the charge.

## Pictures of the suit
- `all.sh silt siltPoses siltFlight siltHud siltGuide`. Then `bash tools/skin_check.sh build/photos/siltPoses`: the bodies there wear a bright magenta skin with every outer layer, and no pixel of it may be left.
- `lan.sh lanSuit lanSuitGuest`, `server.sh dedicatedSuit 0`.

## Making it
- Lattice Crystal (the first by hand, more in the crystallarium) -> Layered Wafer (by hand) -> Nano Wafer (press) -> Nanobot Canister (focuser). SILT Core by hand from two star cores. The implant has no recipe file: `GuideRecipes.implant` and the JEI page `Implants` read `FabricatorBlockEntity.Part`.
- `data_silt_chain` counts the exact materials and 19,348,400 FE. `SiltCostTests`: FE of the table and the modules, running costs above the STARLING's, the advancement *Grain by Grain* (awarded in `Implanting.finish`).
- Modules: see upgrades.md.
