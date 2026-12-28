# symbiote: how it looks on the body

Everything is in `client/render/symbiote`. Nothing is keyframed in files: one table of pieces, and maths from the scene's frame.
All of it is a function of the frame alone (it may run backwards), except the back tendrils, which are a small simulation.

- `SymbioteShape`: the table. Every piece: limb, pivot, rotation, boxes, tick of `symbiote_manifest` at which it is out (`on`), tick of `symbiote_retract` at which it is gone (`off`).
  Kinds: COVER second skin, VEIN the same veins on bare skin, HOST faint veins of a hidden one, GROWTH, RIDGE, CLAW, FEELER, EYE, and LUMP, DRIP, LACE, SPLASH which only exist during a scene.
- `tools/SymbiotePainter` + `bash tools/symbiote.sh`: paints all textures from that table. **Run it after every change to a box**, texture places move.
- `Phase`: turns scene + frame into "how far out". First bond = 30 ticks of its own, then manifest. Severance while worn = retract at 0.6 speed.
- `SymbioteMotion`: place and size of a piece, eyelids, heartbeat, reach of the veins. `SymbiotePose`: stances of the body. `SymbioteScenes`: slap, grip, wisp.
- `SymbioteParts.Canvas`: draws. solid, shine (veins, eyes), spread (dissolve in or out along a mask, with a glowing front), veins.
- `Tendrils`: chains simulated in the world each client tick from `ThreatSense.tick`, shown in the player's model space. `Strands`: draws any polyline as a tapering tube.
- `SymbioteWorld`: what is between cradle and player (leap of the first bond, strands of severance, and the creature in the glass meanwhile), drawn from level events so first person sees it too.
- `SymbioteScreen`: HUD layer for first person: corner veins, laces, lids. `lessFlashing` = no blink, slower opening, weaker rim and tint, no trembling light.
- `CultureModel.submit(...)`: the creature in the glass, also used for the leap, the grip on the chest and the wisp.

Choices where the design is silent: a settled one replaces vanilla's EMPTY and ITEM arm poses by our stance and re-applies vanilla's numbers first; every other pose
(bow, shield, trident...) and swimming, riding, gliding, sneaking stay vanilla. Severance kneels at 0-9, stands up from 88.
Vigor 0: light almost out, eyes dim. Vigor 1: fast thin pulse. Invisible: only light, at 30%.
Camera jolts come from `SymbioteWorld.JOLTS` through `SceneCamera.kick`. Kneeling and stance are visual only: hitbox and eye height do not change.

## Photo scripts
`bash photo.sh Symbiote` takes everything (about 160 pictures, give it 240 s). Parts of it: `SymbioteWorn`, `SymbioteOut`, `SymbioteCradle`, `SymbioteLive` (real scenes, not frozen, and
checks how they end), `SymbioteOwnEyes`, `SymbioteHost` (slim, wide, colours, hungry, invisible), and by itself `SymbioteCulture`.
`java -Dfrom=DIR tools/SymbioteSheet.java` = `tools/sheet.sh` for a kept copy of the screenshots.

## Learned about 26.4.1
- Drawing is delayed: the PoseStack is copied when something is submitted, but fields of a ModelPart are not. So every piece is its own `Model.Simple` with a zero pose, placed by the PoseStack.
- `RenderTypes.eyes` takes a tint: alpha = strength, rgb = colour. The dissolve type of the ender dragon compares the tint's alpha with a mask's alpha; for glowing skin we register our own pipeline.
- `submitCustomGeometry` has no outline parameter, so strands do not get the glowing effect's outline; the pieces do.
- The player's own skin is drawn as a blending type after everything solid: whatever is solid must lie outside the jacket (0.25) and the hat (0.5).
- HUD "gui layers" are now `HudLayer`, `RegisterHudLayersEvent`, `VanillaHudLayers`. Layers draw through `GuiGraphicsExtractor`; negative source sizes in `blit` mirror a texture.
- `overrideModelPartVisibility` hides the player's own limb without touching models of our own.
- Arm poses only run when chosen for that arm, crouching is added after them, swimming overrides them.
- `SubmitCustomGeometryEvent` draws in the world for both views; data goes there with `setRenderData` in `ExtractLevelRenderStateEvent`.
- A symbiote without ichor has vigor 0 and hardly glows. In pictures give the player ichor first.
- The genome leaves the player at tick 80 of severance, so the last 20 ticks must work without one.

## Needs
- forms: nothing blocks. If SceneType beats of the symbiote ever get their own `kick`, remove `SymbioteWorld.JOLTS`, or they add up.
- gantry: the refused boot must be 6 pixels outside the left foot at tick 24 (`RivetMotion.refuse`), that is where the tendrils hit.
- cradle: `CultureMood.acting` tells `CradleRenderer` to leave the creature to us during 0-4 of the first bond and from 40 of severance; keep it so. The two shapes differ
  (`CultureBlob` there, `CultureModel` here), which shows at the moment of change. `CultureModel.submit` with `feelers` 0 to 0.22 could replace `CultureBlob`; it is public now.

## A new strand (since V3)
- `SymbioteShape`: an `Owner` of the same name as the `FormType` and a builder, called after all others so that what exists keeps its texture. Then `bash check.sh` and `bash tools/symbiote.sh`.
- `SymbioteMotion.cover` (how tight the skin sits), `SymbiotePose.rest` (stance), `Tendrils.kinds`, `SymbioteRenderer.STRAINS`.
- `Piece.slow` (ticks): the piece grows out and in smoothly instead of popping; used by the crown of the Howler. Its two tentacles do the same in `SymbioteRenderer.back`.
- `FormVisual.open` (0..1) opens a Howler's chest and a Brood's back: pieces named `flap*`, `lid_up*`, `lid_down*`, `jaw`, `sac*`, `glow_*`.

## The Grappler's tentacles
- `Limbs`: what each of the four does (`Task`), for every player in sight, worked out on each client alone. Sent are only strikes, slams, whom they hold and whether they grip.
- `Limbs` picks the blocks they grip: points on the side of the limb, neither too near nor stretched. Only one limb lets go at a time.
- `Tendrils` moves the chains to the targets, `Strands.claw` and `fingers` draw the claws. First person: `client/ability/LimbDrawing`, nothing within 1.5 blocks of the eyes.
- A step of a limb goes from hold to hold in a bow (`Limb.from`, `time`). On the ground each has its own foothold (`Limbs.foothold`). `grapplerWalk` writes down every tick and fails when the speed jumps.
- The four grow from tick 20 to 50 of the manifest, one after the other, and draw back in reverse in the first 17 ticks of the retract (`SymbioteRenderer.back`).
- Seen: `all.sh grappler grapplerFight grapplerClimb grapplerBuild grapplerScreens`, `lan.sh lanGrappler lanGrapplerGuest`, `server.sh dedicatedGrappler 0`.
