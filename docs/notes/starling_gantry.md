# The Starling on the gantry

Code: `client/gantry`, for both suits. Which one is docked: `GantryPadBlockEntity.View.kind()` in the world, `GantryMenu.kind()` in the screen, and from there
`SuitLook.of(kind)`. Only a few places ask for the Starling by name: the core, the refused leg, `Hologram.pieces`, bare colours and the chip in the screen.

- `GantryStage` carries the `SuitLook`. It also finds the scenes of a Starling: they have no machine, so a pad compares their anchor with its own
  (half a block). `flying()`: the hooks are empty, the arms open and watch that player. A weld on the pad goes first.
- A piece with `inPad()` (belt, pelvis) lifts the ring while its section is welded, whichever section that is.
- The bare core is drawn as its item (`starling_suit_0`), until the chest is built. Its stack is made when it is first needed: with one made in the constructor of the
  block entity renderer the one run hung before the title screen, without an error in the log. Probably the components of items are not known there yet.
- Refused by a symbiote: the left leg goes the way of the Rivet's left boot.
- Marks of modules are violet (`Hologram.hot`). Leap Jets have no place, they do not fit.
- Screen: one row and one slot for each material, name and count (3/8) beside it. Counts stop at what is needed. A red frame around a supply
  slot = parts left over from the other suit. Five modules fill the panel, "Put modules in here." is a tooltip there.
- Ghost icons: `tools/ArtMaker.java`, `bash tools/art.sh`.

`StarlingDress`: putting it on from the pad through its own camera, broken off halfway, then the display and the trail in flight.
`bash photo.sh StarlingPad`: half built, six sections at three moments each, finished, painted, hologram, screen, the call from the pad. It sets the progress with `/data`.
