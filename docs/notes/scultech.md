# The SculTech suit

Design: `docs/PHASE12_DESIGN.md`. Built so far: phase 3, the look. Abilities, crafting and upgrades follow. The rules of deploying are those of the SILT, see silt.md.

## Rules
- `FormType.SCULTECH`, `Host.FUSED`. Ask `FormType.implanted()`, `FormState.deployed()` and `asleep()`, not for SILT, wherever both suits are meant.
- `Implanting.settle`: a right-click in creative, out of the hand. In survival nothing gives it yet.
- `FormDamage.SCULK_HALF`: without FE half of the protection stays. `Upkeep.mend`: heals, without FE too. `FormEvents.kin`: wardens, sensors and shriekers know it even while it is inside.
- The tech half lives on FE, the sculk half on `Vitals.charge`. `Forms.ready` = has FE, `Sculk.ready` = settled, with or without. `Abilities.available|usable` and `AbilityServer.pay` ask the right one by `Sculk.side(player, id)`.
- Keys: `client/ability/TwinArms` takes both keys as long as the suit is worn (only Sneak + R, the Ore Scanner, goes past it). R = beam at once, V = tendril when let go early, blast when held, both = `Fusion`: let go before `Fusion.TAP` = Crossfire, held to `Fusion.HOLD` = Confluence. After fusion both keys have to come up.
- Boost: Sprint pressed again while it flies fast (`FlightControl.listen`), with "Sprint: Toggle" too. No launch, only twice jump.
- `Sculk`: charge, `touch` (who dies within `scultechInfestTouch` rises), `pin` (held in place), `Risen` (fights for the player, drops nothing, `EntityMixin` keeps it out of saves). Mobs without target goals, like piglins, come back as a creature of the Brood.
- Confluence roots the player with `SuitAbility.root`. `Fusion.stop` ends everything when the FE are gone.
- The nanoforge is `SuitModule.NANO_MULTITOOL|NANO_COMBAT.works`, which are built in. It is drawn by `SiltRenderer.forged`, followed by `SiltMotion`.
- Seen: `AbilityDrawing.arm|hand(player, sculk)`: metal is right, sculk is left, for left-handed players too. `AbilityPoses.otherArm` shows the second arm in first person while it does something.
- HUD: `TechPanel` with `dial_scultech`, `dial_half`, `dial_charge`; the seam in the middle is both fusion cooldowns. The third slot is fusion, the second shows the blast while V is held.
- Tests: `ScultechAbilityTests`; pictures: `scultechAbilities`, `scultechFlight`; two players: `lan.sh lanScultech lanScultechGuest`.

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
