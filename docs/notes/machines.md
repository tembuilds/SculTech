# Machines: dynamo, conduit, press

## For colleagues: one look for all screens
`tools/MachinePanel.java` paints screens in dark iron and copper. Use it from your own tool file in `tools/`:

    MachinePanel p = new MachinePanel(176, 176);      // plate with copper seam
    p.workspace(7, 17, 162, 66);                      // dark field for the machine
    p.framedSlot(48, 41);  p.slot(80, 41);            // x, y of the item, as in the menu
    p.gauge(152, 23, 12, 54);  p.lamp(20, 30, true);
    p.playerSlots(8, 94);                             // inventory at y = 94, as in MachineMenu
    p.save("gui/container/my_thing");                 // 256 x 256; keep moving parts from x = 176 on

Text colours: title EBA673, plain text 9AA6AF, numbers and work FFB23E, idle 5C6671. `client/machine/MachineScreen` is the matching screen.
`tools/TankArt.java` makes both tanks from one set of boxes with the textures of cradle and gantry. The glass is cut out, the fluid behind it is drawn by `TankRenderer`, for the block and for the item.
`tools/MachineKit.java` makes block models from boxes and paints every face on one sheet (iron, steel, copper, lamps, rivets). Only the pipes use it now.
`tools/MachineModels.java` builds dynamo, press, focuser and drill. It refuses to write a model in which two faces
lie in one plane, also between the moving parts and the rest at any height of the ram.
- `housing`, `socket` and `lintel` in `MachineModels` are the full block of dynamo, press, focuser and drill (`flanks` and `back` are shared by the last three; gantry and Nanobot Fabricator keep their own shapes, as the user wished). `fills` refuses a model that does not reach all six sides or goes beyond one. Seen: `all.sh fullBlocks`.
- Gantry pad and arms: `bash tools/gantry_art.sh` (`tools/GantryArt.java`). Their shapes are the files in `tools/models`; the tool gives them the metal of `Casing`, the light of the conduits, and paints deck, ring, monitor and the moving arm. Nanobot Fabricator: `tools/silt_art.sh`. Seen: `all.sh retexture`.
- `Model.cased`: metal painted like the pipes by `tools/Casing.java` (edges, glints, rivets for every face, one sheet `machine_casing`), lamps with the running light of the conduit (`flux_conduit_wire_0` and `_2`).
`bash tools/machine_art.sh` writes all my models, blockstates, item definitions and textures. Change `tools/MachineArt.java`, not the PNG or JSON.

`bash tools/sculk_machine_art.sh` writes models, textures and screens of the Symbiote Generator and the Ichor Crystallarium (`tools/SculkMachineArt.java`, model parts from `MachineModels`). Crystals take their colour from the picture of the item, so new recipes need no art.

## How it works
- **Machine** (`MachineBlock`, `MachineBlockEntity`, `MachineMenu`): facing, lit, items, energy, comparator, drops, saving. Side rules for items in `itemsFor(side)`.
- **Dynamo**: 40 FE/t times the best cooling around it (`Cooling`, in tenths so that totals are exact). Coal = 64,000 FE without cooling.
  Fuel only burns while the energy has room, so a full dynamo wastes nothing. After it was full it waits until 40 ticks of output fit, or it would flicker.
  Heat is only shown: 100, 67, 50, 33 percent. It pushes up to 2,000 FE/t to every side. Empty buckets come out below. Comparator: energy.
- **Conduit**: stores nothing. A push goes straight through to the machines at the other end, inside the caller's transaction, so nothing can be
  lost, copied or left inside, and a rollback undoes everything. Equal shares, what one cannot take goes to the others, the first in line changes.
  2,000 FE per tick for the whole network. A block that both gives and takes (battery) is never fed by another such block: no ping-pong.
  The list of machines is found once and thrown away when a conduit or a neighbour changes. 405 conduits: 25 us for the walk, 6 us per push.
  Conduits only pass on what is pushed, unless an end is switched to "out" with the Resonator: see [pipes.md](pipes.md), also for the classes they share with the other pipes.
  At an unloaded chunk the network ends there; it never loads chunks. It joins again when the chunk comes back.
  Glow: 0 dark, 1 flow, 2 from 400 FE/t. Checked twice a second, goes out after three quiet checks.
- **Press**: recipe type `scultech:pressing` = `ingredient`, `result`, `ticks` (60), `energy_per_tick` (40). Items change on the hit, 10 ticks before the end.
  Without power it stops where it is and goes on when 10 ticks' worth is there. Insert from top and sides, take from below. Comparator: items.
- **Moving parts** are block models without a block state (`ModelEvent.RegisterStandalone`), drawn by block entity renderers. The client counts the
  press cycle itself, the server only sends start, stop and item.

## The machines of V5 phase 6
- **WorkBlockEntity** (focuser, crystallarium, drill): one job at a time, status `IDLE`, `WORKING`, `STARVED`, `FULL`. It pauses and keeps its progress. A subclass says what to work on (`job`), what a tick
  costs (`pay`) and what is used up at the end (`finished`). The client counts the progress itself between two updates.
- **Symbiote Generator**: keeps the whole item, so a symbiote comes out as it went in. 40 FE/t, with 1 mB of ichor per tick 240, +10% for each upgrade, at most double.
  Energy only at the back (`energyAt`), ichor at all other sides. No item handler: pipes cannot take the symbiote. Full, it uses no ichor and waits until 40 ticks of output fit.
- **Laser Focuser**: `scultech:focusing` = `ingredients` (1 to 3, with `count`), `result`, `ticks`, `energy_per_tick`. Each kind of item has one slot. Holds 100,000 FE, takes 20,000 per tick.
- **Ichor Crystallarium** (ids still `ichor_geode`): slot 0 holds one gem, slot 1 the copies. The tag `scultech:crystallarium_gems` alone decides what is taken; `scultech:crystal_growing` = `result`, `ichor`, `ticks` only prices it, else `gemIchor` and `gemTicks`. The copy keeps the components of the gem.
  Without the gem it waits and keeps its progress; another kind starts from nothing. Pipes and nodes see the output only.
  Old worlds: without `gem_slot` in the data the one saved slot becomes the output, and a `chosen` crystal that was growing is finished once.
  The ichor is spread over the time and adds up to exactly the price. (`growing` was taken in JEI by the symbiotes.)
- **Core Drill**: `scultech:drilling` = `result`, `weight`. Time and energy are config. The ore is picked at the start and saved.
- **Tanks**: one block class, one block entity, `TANK_CONTENT` on the item. No screen: the amount shows when you look at it.
- Numbers after the config: `FocusingRecipe.cost()`, `CrystalRecipe.ichor()` and `ticks()`. Texts use `client/RecipesFromServer.price`, for the guide and JEI alike.
- `PressingRecipe` lost the star core. In an old press that was working on one, the dormant core loads as a finished star core in the input slot.

## Learned about this version
- `StandaloneModelKey` + `SimpleUnbakedStandaloneModel.simpleModelWrapper` + `submitBlockModel` is all a moving JSON part needs.
- Model elements may turn by any angle and have `light_emission`. Glass needs `"force_translucent": true` in the texture entry, or alpha in the picture.
- Without `uv` a face takes the part of the texture at its own position: good for tubes, no uv to write.
- `PoseStack.mulPose` no longer takes quaternions: `pose.rotateDegrees(Axis.YP, angle)`. `registerRenderer` wants the `DeferredHolder` of the type.
- Labels are dark grey by default, unreadable on dark panels: override `extractLabels`.
- Water is one fluid now (`isSourceOfType(Fluids.WATER)`). Burn times are data (`DataComponents.COOKING_FUEL`).
- `BlockEntity.onLoad` runs a little after placing or loading, so neighbours can be looked at there.
- `setChanged()` in every tick wakes comparators in every tick. `level.blockEntityChanged(pos)` only marks the chunk for saving.
- Unloading chunks: `getChunkNow` is null long before the block entities are gone. Such a chunk still takes energy and saves it.
  One forced chunk keeps two around it loaded and a wide ring beyond that in memory, machines included. The test server never has time to unload: call `getChunkSource().tick(() -> true, false)`.

## Needs
- `hud`: loot tables for the three blocks, `minecraft:mineable/pickaxe`, `c:plates/iron` for `iron_plate`, crafting recipes, creative tab.
  My blocks drop their contents themselves; the loot table only has to drop the block.

- Die Press screen: `use()` is -1 while it waits for energy (it wants ten ticks' worth first, 10,000 FE for a Star Core), so "No power" and "Output full" are no longer guessed from the amount.
- Game starts from one project wait for each other (`build/starting.lock` in `game.sh`): Gradle writes the settings of every run into the same files in `build/moddev`. `tests.sh` therefore uses one server.

## Spawner Harvester (`machine/Harvester`, `HarvesterItem`, `client/machine/HarvesterClient`)
- No block of its own: a data attachment (`ModAttachments.HARVESTER`) on the block entity of the vanilla spawner. Taken off, the spawner has exactly its old data.
- `BaseSpawnerMixin` ticks the harvester instead of the spawner, on both sides. `BlockEntityMixin` drops it when the spawner goes, for whatever reason, the probe included.
- 20 mB (`harvesterIchor`) every 100 ticks (`harvesterTicks`) in every ticking chunk, holds 4,000 (`harvesterTank`). An empty spawner gives nothing.
- Its tank only gives. It pushes into neighbours one after the other, and pipes and nodes can pull. On and off invalidate the capability and wake the neighbours; `Nodes.check` asks a spawner each time whether the node still fits.
- Clients get one byte: fill in 16 steps and whether it works. Drawn like the nodes, the middle of each side stays open. With a block or node on top the bulb is left out.
- Resonator: shows the fill; sneaking takes it off. A node right on the clicked face comes first.
- Art: `bash tools/node_art.sh`. Seen: `bash photo.sh harvesters`. Tests: `gametest/HarvesterTests`.
