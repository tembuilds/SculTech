# The SculTech suit

Design: `docs/PHASE12_DESIGN.md`. Built so far: phase 3, the look. Abilities, crafting and upgrades follow. The rules of deploying are those of the SILT, see silt.md.

## Rules
- `FormType.SCULTECH`, `Host.FUSED`. Ask `FormType.implanted()`, `FormState.deployed()` and `asleep()`, not for SILT, wherever both suits are meant.
- `Implanting.settle`: a right-click in creative, out of the hand. In survival nothing gives it yet.
- `FormDamage.SCULK_HALF`: without FE half of the protection stays. `Upkeep.mend`: heals, without FE too. `FormEvents.kin`: wardens, sensors and shriekers know it even while it is inside.
- Until phase 4 it uses the keys and the HUD of the STARLING: V boosts, R is the beam.

## Look
- `ScultechShape`: the box table. Right (x < 0) is tech, left is sculk, for left-handed players too. UNDER is closed and keeps skin from showing. SCULK and TECH go round head, chest and pelvis as whole shells at two heights,
  and `tools/ScultechArt.java` paints only one half of each, along `ScultechShape.seam`. So there is never a gap, and nothing flickers.
- PLATE boxes slide in as pieces, LIVING boxes breathe, SEAM boxes (heart and fingers) close last.
- `ScultechShape.reach`: the tick at which both halves get to a place. The mask `suit_spread.png`, the plates and the locks in `SceneType.fused` go by it. `MEET` and `FUSED`: the seam closes and lights up.
- Textures `entity/scultech/suit*`: `_paint`, `_trim`, `_lamp` take paint and only exist on the tech half. `_vein` always glows, `_wave0..7` is the beat running outwards from the heart, `_seam` the flash.
- `symbiote/SculkHalf`: back tendrils (`Tendrils`, kind SCULTECH) and feelers. In flight the chain is turned back out of the leaning body and lifted above the legs. It keeps less of its speed than those of the symbiotes, or it would run ahead of the flyer.
- Thrust comes only out of the right: `ScultechRenderer.flames`, and the trail in `Flock` (`rightOnly`).

## After a change of shape or paint
`check.sh`, `bash tools/scultech_art.sh`, `bash tools/flat_check.sh`, then `all.sh scultech scultechPoses scultechFlight scultechItem` and `bash tools/skin_check.sh build/photos/scultechPoses`.
Two players: `lan.sh lanScultech lanScultechGuest`. Server: `server.sh dedicatedScultech 0`. Game tests: `ScultechTests`.
