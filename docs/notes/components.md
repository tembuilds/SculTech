# Components

Items without behaviour, `machine/Components.java`. Everything else is data in `data/scultech/recipe`.

## Order in which things can be made
1. By hand: copper coil (copper, iron) -> thermal dynamo, flux conduit, die press.
2. Press: iron -> iron plate. By hand: servo (coil, plate), layered plate (iron plate, brick, copper), logic board (coil, plate, quartz, gold nuggets, redstone).
3. Press: layered plate -> composite plate (100 ticks, 60 FE/t).
4. By hand: gantry pad (servos, logic board, composite), gantry arm (servos, plates, composite), flux core (coils, composite, glowstone, redstone block).
5. RIVET core (`rivet_suit`): flux core, logic board, composite, gold, diamond.

The living half needs no press and no power: sculk (Silk Touch) -> sculk fibre in a furnace or smoker -> resonant membrane (fibre, amethyst, slime)
-> biopsy probe and incubation cradle (the latter also takes copper coils).

One full suit with gantry and cradle: 16 coils, 10 composite plates, 2 logic boards, 1 flux core, 2 membranes. The gantry itself still takes iron plates, servos and a pane.

## The Starling's half
Needs everything above, plus nether star, netherite scrap, echo shards, breeze and blaze rods.
1. By hand: layered cindersteel (composite plate, scrap, blaze powder) -> press, 200 ticks at 200 FE/t -> cindersteel plate. Homing chip needs no plate.
2. By hand: thruster, cutter emitter, laser focuser (all cindersteel). In the focuser: 4 cindersteel plates, 4 flux cores, nether star, 1,500 ticks at 2,000 FE/t -> star core.
   The dormant star core is gone (V7): `scultech:dormant_star_core` is an alias of the star core, so old ones load as that.
3. Starling Core (`starling_suit`): star core, cutter emitter, logic boards, gold.

`data_starling_chain` counts the materials and the 4,806,400 FE of the design, and welds all eight sections. It ticks the pad by itself, so it is over in one tick.

## Rules
- Dynamo, conduit and press must never need anything pressed. `components_recipe_graph` (`gametest/ComponentTests`) checks that, that nothing is needed for
  itself, and that every item of ours can be made. New item without a recipe: name it in `NOT_CRAFTED` there, or start its id with `creative_`.
- `data_survival_chain` counts the exact materials. Change it together with a recipe.
- `composite_plate` is in `c:plates/composite` and `c:plates`, not in `c:plates/iron`: the gantry would weld it as an iron plate. The same goes for `cindersteel_plate` and `c:plates/cindersteel`.

## Icons
- `bash tools/component_art.sh` paints them and writes their models. Starling parts: `CINDER` metal, `EMBER` veins, violet (`uvwxy`) where something is alive. `tools/ComponentArt.java` also has the shared palette and `slab(...)`, which draws every
  flat plate from the same angle. Plate and servo: `MachineArt`. Probe, spore, symbiote: `CradleArt`. RIVET core and suit: `ArtMaker`.
- Five tones per material: outline, right edge, left edge, face, shine. The outline is the darkest tone of the material, not black. Light from the top left.
- Unfinished suits show the missing sections as a copper outline.
- `bash photo.sh components` shows all icons in the inventory between vanilla ones and presses a composite plate.
