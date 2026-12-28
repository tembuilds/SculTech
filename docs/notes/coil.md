# Sculk Coil

`logistics/SculkCoil` (registration), `SculkCoilBlock`, `SculkCoilBlockEntity` (`Energy`). Art and models: `bash tools/coil_art.sh`.

- **It is on a channel by itself.** The block entity saves owner and channel, and `joined` is a `Node` on INSERT that is in no chunk: `Flow.COILS` holds the loaded coils, `Flow.rebuild` adds them,
  `FlowEnd.handler` accepts them. It is not in the index, so the node screen does not count it. A deleted channel or one that carries something else counts as disconnected.
  Real nodes on the coil still work.
- **Screen**: `SculkCoilMenu` (rules, payloads), `client/logistics/SculkCoilScreen`, opened by `NodeMenus.open`. Lists the energy channels of all networks the player may use (`Networks.usable`).
  A coil on a channel can only be opened by those who may use that channel.
- **Flicker**: `CoilArt` runs `CradleArt.noFlicker` over its boxes. The veins lie 0.25 pixels above the plate, as redstone does; 0.02 was too close.
- **It stores nothing.** The transfer engine asks the block's energy handler as for any battery; `FlowCargo.ENERGY` calls `Energy.fromNetwork` instead of `insert`. There the offer
  goes to the players at once, inside the same transaction, and the source loses exactly what they took. The public `insert` always answers 0, so cables cannot feed it.
- **Order**: worn or folded suit (`Forms.room`, `Forms.charge`), suits in the inventory, then every item with `Capabilities.Energy.ITEM`.
- **Shares**: equal rounds; who is full drops out and the rest goes to the others.
- **Rate**: `coilRate` FE per tick for the whole coil, saved up between two turns of the network (at least 10 ticks). Range `coilRange`, from the middle of the block to the middle of the player.
- **States** (block state, so everyone sees them): the engine offers something at least every 40 ticks while there is energy, also when nothing was taken last time. No offer for longer,
  or it is on no energy channel, by itself or through a node: DISCONNECTED. Delivered a moment ago: ACTIVE. Else IDLE.
- Two coils near one player both charge them.
- Game tests set the range to 4 blocks (`Tests.costs`), or the coils of one test would charge the players of the next.

Seen: `bash photo.sh coil`. Game tests: `coil_*`.

## Upgrades
- One slot for either upgrade. `reach()`: NEAR, DIMENSION, EVERYWHERE; the Dimensional Upgrade needs no Infinite Range Upgrade beside it.
- `SculkCoilBlockEntity.upgrades` still has two places: place 0 is the slot, place 1 holds the spare of a coil from before V5, which had two slots. `giveSpare` puts it into the bag of whoever opens the coil; breaking the coil drops it.
- The range is asked again at every transfer.
- `CoilChunks`: a connected coil with a range upgrade holds a NeoForge ticket for its chunk (config `coilLoadsChunk`). The eight chunks around it tick blocks as well, so nodes there work. After a restart the ticket is let go if the coil is gone.
- Tests that reach every player use `tests.alone`.
