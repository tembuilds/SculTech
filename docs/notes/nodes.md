# Sculk nodes in the world

`logistics/NodeThings` (items, clicks, falling off), `mixin/LevelChunkMixin`, `client/logistics/NodeClient` (looks). Data and permission: `Nodes`, `Networks`.

## Clicks
- Node item and Resonator answer in `onItemUseFirst`, dye in `UseItemOnBlockEvent` (ITEM_BEFORE_BLOCK). Both run before the block's own use, so a chest stays shut
  without sneaking, and after `RightClickBlock`, so a click that another mod cancelled never gets here. Vanilla checks reach and spawn protection before that.
- The client answers CONSUME without guessing; the server decides and swings the arm. No capability is asked on the client.
- The node item takes every click on a block, also where it does not fit (message). The Resonator passes the click on when there is no node it could mean.
- Adventure mode: NeoForge skips `onItemUseFirst`, so nodes cannot be placed, opened or taken off there.

## Falling off
- `LevelChunkMixin` sees every change from one block to another and queues the position if a node sits there. `ServerTickEvent.Post` calls `Nodes.check`.
- A block that turned into another one with a connection on that face keeps the node, also a chest replaced by a barrel.
- The hosts of a chunk that loads go through the same queue; they wait up to 200 ticks until the chunk can be read.
- One item only: whoever gets a node back from `Nodes.remove` owns the item. Nobody else may drop one.
- The block of a mod that is gone is loaded as air: the node falls off and gives its item.
- With the game rule `block_drops` off, a node that falls off gives nothing. The Resonator always gives it back, except in creative.

## Looks
- The looks of a chunk always travel together, so they are sent once at the end of the tick, however many nodes changed (`Nodes.sendLooks`).
- Once per tick the client collects the nodes within 64 blocks from the attachments of at most 81 chunks. Each frame only culls and draws that list. Beyond 24 blocks without the small boxes.
- Where a node sits and how much flat surface is around it: `logistics/NodeSurface`, from the shape of the block, asked every tick, so it follows blocks that change. Roots are cut off at the edge, on something thin the node is smaller.
- Art: `bash tools/node_art.sh`.

## Seen
`bash photo.sh nodes`, game tests `gametest/NodeTests` (`nodes_*`).

## What players see of a network: `logistics/NodeSigns`, `client/logistics/ResonatorView`
- **Resonator view**: the server sends channels, names and nodes only to a player who holds a resonator, and only of networks they may use (every 10 ticks, if something is new). A channel is shown if one of its nodes is within 64 blocks. The client joins its nodes with as little line as possible (a spanning tree). Several channels on one pair lie side by side.
- **Waves**: `FlowChannel` calls `NodeSigns.moved` after a transfer. One node sends one every 40 ticks at most, a player gets 2 per tick at most, within 48 blocks. Client setting `nodeWaves`; the particle setting counts too.
