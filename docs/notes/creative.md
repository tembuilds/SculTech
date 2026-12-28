# Creative tab and creative sources

## Tab (`registry/ModTab`, `registry/ThemedTab`, `client/creative/TabSwitch`)
- One tab, two halves. `ModTab.tech(output)` and `ModTab.sculk(output)` are the two lists: **a new item is one line in one of them, never in both**
  (the game refuses the same stack twice).
- `ThemedTab` is made with NeoForge's `withTabFactory`. It always holds everything, so the search tab (and whoever reads
  `getSearchTabDisplayItems`) finds everything. Only `getDisplayItems` leaves out the half that is not shown.
  Items that another mod adds through the event count as tech.
- Background, scroller and title colour come from getters the screen asks every frame, so the look follows at once.
- `TabSwitch` is an ordinary button added in `ScreenEvent.Init.Post`, at (137, 5) in the page, where search tabs have their box. The screen keeps
  its widgets when the tab changes, so the button answers `isVisible` itself.
- The choice lives in the tab object: until the game is closed, on this client only.
- `mixin/CreativeScreenAccess` (client only) reads the open tab and calls `showTab`. There is no event or public method for either.
- The icon is the emblem of the Prism instance (`textures/item/logo.png`, painted by `tools/Logo.java`): a guide book stack whose `item_model` is `scultech:logo`. No extra item is registered.
- The sprite of the tab itself is fixed in the vanilla screen. `Render.Background` draws ours over it while it is open. Unopened it stays grey like the others.

## Sources (package `creative`)
- One block class, one block entity type `scultech:creative_source` for both blocks.
- Energy: six `BlockCapabilityCache`s, `insert(Integer.MAX_VALUE)` each tick; the neighbour's own limit decides. Also offers
  `InfiniteEnergyHandler` to blocks that pull. The dynamo takes no energy from anyone, so it stays as it is.
- Ichor: the same with `Capabilities.Fluid.BLOCK`: six caches, each tick as much as fits into cradles (either half), tanks and pipes. Blocks that pull get
  `Ichor.endless()`, which takes nothing back. Vanilla cauldrons cannot hold ichor.
- Hardness 4, cannot be blown up, no loot table: in survival it can be cleared away but gives nothing, as spawners do.

## Art
`bash tools/creative_art.sh` paints all PNG files (`tools/CreativeArt.java`, uses the palettes of `MachinePanel` and `CradleArt`).

## Seen
`bash photo.sh creative`: both halves, button by keyboard, remembered after closing, search finds both, blocks in world and hand.
Game tests: `gametest/CreativeTests`.
