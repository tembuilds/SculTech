# Gantry

Pad, two arms, the suit item and everything RIVET looks like. Code: `gantry` (both sides), `client/gantry` (renderers, screen, effects),
`client/render/rivet` (suit, choreography, helmet from inside), `client/render/SceneCamera` + `SceneBeats`.

## How it works
- **One choreography.** `RivetMotion` answers for any frame: where is every plate, where is each gripper and how is it turned. `WeldMotion` does the
  same for building a section. Pure maths in the pixels of the player's model (+y down, -z front). `GantrySpace` turns that into the world:
  a player is drawn upside down, scaled by 0.9375, 1.501 above the feet. Plates, arms, sparks and sounds all ask the same functions, so they meet.
- **Who draws what.** Plates of a running scene: the player's layer (`RivetRenderer`). In first person that layer is not drawn, so the pad draws
  them. Docked suit, half-built suit, refused boot, foot clamps, belt lift, marks for missing arms: `GantryPadRenderer`. Arms: `GantryArmRenderer`
  on the lowest block of a column.
- `RivetRenderer` computes in the space of the scene's anchor, not of the player: else hanging plates swing while the player still turns to the front.
- `ArmRig` is the two-bone reach. Elbow goes up and to the front; the other way it vanished behind its column.
- `ArmMind` holds what an arm remembers: glides about 9 ticks between idle, welding and scenes; watches the nearest person within 9 blocks, two snaps of
  the jaws for a new face, looks away for 45 to 75 ticks when stared at.
- `ArmShape`/`RivetShape` are tables of boxes. `tools/ArtMaker.java` paints their textures, the blocks, icons and the screen from the same tables
  (`bash tools/art.sh`, pad and arms `bash tools/gantry_art.sh`, after a passed check). Do not edit the PNGs by hand.
- **Server.** `GantryPadBlockEntity` checks in the order of its enum `Status`; the screen shows exactly that. Ingredients are taken when a section is
  finished, energy while it is welded. Clients get a small `View` only when something changes and count the welding ticks themselves.
- `Forms` decides about scenes and asks the pad through `SuitDock`. Broken arm or pad: `intact()` or the missing block ends the scene.

## Decided where the design was silent
- Slots are typed, exactly one for each material (`SuitSection.Supply.slot`). A hopper full of plates cannot block the servos. Pads saved with three slots for plates keep
  everything: `GantryPadBlockEntity.Items.tidy` moves it into the slot there is now as soon as there is room; parts of the other suit show up once nothing is being built.
- Charging: `gantryCharge` 5,000 FE/t, input `gantryInput` 10,000 FE/t, buffer 800,000 FE. One line of flux conduits still carries `pipeEnergy` (2,000 FE/t).
- Welding pauses while someone stands on the pad. Charging a docked suit leaves 10,000 FE in the buffer, the price of dressing.
- Sneak-use with an empty hand takes the docked suit off. Arms turn to a pad placed later.
- Creative players are dressed for free. The refusal costs nothing.
- The refusal is shown from outside as well (config `cameraCuts`), since nobody sees their own boot in first person.
- Undressing: shoulder and gauntlet leave as one arm, greave and boot as one leg. Only that way two arms manage in 60 ticks.
- The core hangs on the left column until the torso is built, and hovers over the pad while the left arm is missing.

- Three colours (`SuitPaint`): the primary is the vanilla component `dyed_color`, as when there was one colour only; secondary and lights are the component
  `scultech:suit_colours`. 0 or no component = as it was built. While there is no secondary colour the big copper plates take the primary one, as before. They are chosen in the pad's screen only. Grey textures
  (`rivet_paint`, `rivet_trim`, `rivet_lamp`, `rivet_suit_N_paint`) lie over the first and are tinted. The item icon of the Rivet shows the primary colour only, that of the STARLING all three (tint `scultech:paint`, one grey layer per colour, in its own colour while it is not painted; a clear tint would draw black).
- The picker sends one menu button per stroke: `GantryMenu.paintButton(channel, rgb)`.
- **Hologram** (`Hologram`): the same plates with bright edges, missing ones as edges only, orange on the parts of a module (`Hologram.pieces`). In the screen it is a
  picture of its own (`HologramPicture`, a picture-in-picture renderer), so it cannot leave the monitor; above the pad it is drawn small, not while someone stands there.
- The screen is 310 x 230, just inside the smallest window (320 x 240): state left, monitor in the middle, three tabs right.
- **A module goes in**: the server sends a block event; clients answer with sparks at the parts, noise and a flash (`PadEffects.fitted`). Whoever has the screen open hears it at once
  from the screen, which watches the suit in the slot. 0.7 s, only drawn, nothing waits. `lessFlashing` halves it.
- The pack (`RivetShape.Pack`) shares the texture of the suit; its boxes come last in the table so the old ones keep their place.
- The five `rivet_suit_N` icons were touched up after painting. `ArtMaker` leaves them alone while they exist.

## Learned about 26.4.1
- `submitModel` copies the pose stack but reads the parts of a model later. Two poses of one model in one frame = both drawn like the last. So every
  rigid piece is its own `Model.Simple`, placed by the pose stack only.
- Screens, block entity renderers and item model properties are client registries: `DependentDeferredRegister.createMenuScreens` / `...BlockEntityRenderers`,
  and a `DeferredRegister` for `RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE`. They want a `DeferredHolder`, not a `Supplier`.
- Block models: `light_emission` per element instead of an emissive render type; cutout is detected from the texture.
- `entityCutout` does not cull back faces, good for thin plates.
- Vanilla sparks can be recoloured: `particleEngine.createParticle` returns the particle (`Sparks`). Scaled down near the camera, else they fill the view.
- `ParticleTypes.LAVA` trails a lot of black smoke.
- `items.set` of a transfer handler does not ask `isValid`; `insert` does.

## Photos
`bash photo.sh gantry` (front), `GantryScene` (the player's own camera, on and off), `GantryFirst`, `GantryOff` (undress, refusal, eject), `GantryWeld`
(marks, screen, all four sections, icons), `rivet` (frozen frames of the suit), `paint` (the picker used with the mouse, a painted suit everywhere, folding, the pack, unfolding), `pad` (the pad from all sides, at night, its screen at every GUI scale), `modules`.

## Needs
- hud part: loot tables for `gantry_pad` and `gantry_arm` (each drops itself; only the lowest arm block drops), both in `mineable/pickaxe`,
  recipes, iron plates in `c:plates/iron`.
