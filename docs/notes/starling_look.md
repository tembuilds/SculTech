# How the Starling looks

Code: `client/render/suit` (what both suits share), `client/render/starling` (table, plates, renderer). Textures and icons: `bash tools/starling_art.sh` after a passed check, never by hand.

## One lookup for both suits
- `SuitLook.of(kind)`: `pieces`, `carried(section)`, `plates()`. A piece (`SuitPiece`) knows its limb, section, grip, hook, turn on the hook and how a gripper takes it.
- `RivetMotion.docked(piece)` and `WeldMotion.plate / gripper / spark / each(look, section, frame, ..)` work for either suit. The old `WeldMotion` methods without a `SuitLook` are the Rivet's.
- `SuitPlates` draws any table of `SuitBox`es with eight textures (`X.png`, `_glow`, `_paint`, `_trim`, `_lamp`, `_flash`, `_wire`, `_seam`).
- The Rivet's choreography was compared number by number before and after the split (all scenes, both arms, welding, in half ticks): identical.

## The suit
- Eight pieces, one per section, in the order of `SuitSection.of(STARLING)`; `Piece.part` is the `BodyPart` whose lock tick counts.
- What a box cannot do, a tilt does: `SuitBox.Tilt` is a child part with a rotation. The boxes of a tilted part are measured from its pivot. Every piece needs at least one straight box, the welding torch goes around those.
- Shells take the first colour, the whole frame the second, lights the third. Nozzles and visor glass stay dark.
- `StarlingShape.NOZZLES`: six places and directions in limb space, for flames.
- The renderer draws only parts that are locked, `Flock` the others.
- Two faces in one plane: the later one vanishes. The light of the visor has to stand in front of the glass.

## Icons
0 core, from 1 section legs, from 4 torso, from 6 arms, 8 all of it.

`bash photo.sh Starling`: all sides, a Rivet from the same places, walking, three colours, half closed, first person, icons.

## Coming and going
- `Flock` draws every part that is not on its limb, in the world: `extract` reads players, scene and pad, `submit` draws. The player layer runs before it in the same frame and leaves the posed limbs there (`limbsAt`);
  for a player who is not drawn (own eyes, out of view) it takes a standing one. In first person the part for the empty hand flies to where that hand is seen.
- `Route` is the way of one part, worked out anew each frame from both ends, so it follows a walking player: 0 = far away or on its hook, up to 0.62 a curve, then it hangs in front of its place, swings and snaps in.
  `Route.along(scene, piece, frame, near)` is the only place with times. Nothing is remembered, so backwards and frozen scenes just work; flame and trail turn round with the sign of the rate.
- A pad at `scene.anchor()` (any `SuitDock`) means: the parts hang there before they start and after they arrive.
- The own helmet is not drawn for the last bit in first person, it would be all one sees; `StarlingVisor` takes over. `VisorLayer` calls it.
- `Sparks.ring`: sparks at a lock, in the colour of the lights.

## Flying
- `Flying`: one object per flying player on each client, eased once a tick from `FlightControl.mode` and from how they really move. `FlightPose` is one frame of it, in the render state.
- The body is turned in `RenderPlayerEvent.Pre`, around its middle. The name over the head is drawn from the same pose, so `FormLayer` sets it back (`Flying.after`) once the layers have their copy.
- Head and aiming arm: the turn of the body is taken off the look (`FlightPose.look`), so they point the same way however the body lies.
- The arms use the pose `FormPoses.SCENE`; an arm that swings, blocks or draws a bow stays vanilla's. With a drawn bow the legs hang and the head is not corrected.
- `Flames`: boxes as plain numbers, one draw for a player. Used for nozzles, parts in the air and the trail of a boost. While boosting the feet have no flame of their own: the
  trail starts at their nozzles (`Flock.footAt`) and burns like one (`Flames.trail`).
- Lighting: faces of an entity render type seen from behind are lit by the flipped normal, so a wrong winding looks dark, not wrong. For something that is its own light give all faces the world's up, also in a turned space.

`bash photo.sh StarlingCall`: call, leaving, backwards, walking, off a pad, own eyes, then really flown: hover, laser, fast, curve, boost, landing, sinking, with a sword and painted.
