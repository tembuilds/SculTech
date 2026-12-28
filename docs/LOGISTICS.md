# Phase 6: logistics, design outline

Agreed on 2026-12-26 and built. How it works inside: notes/flow.md, nodes.md, nodescreen.md, pipes.md, ichor.md.

## What the player gets

- **Sculk node**: a small sculk growth that sits *on a face* of a chest, tank, battery or machine. The block below keeps its own space, screen, comparator and hoppers. Dye colours it.
- **Resonator** (the wrench): right-click a node to open its screen, sneak + right-click to take the node off.
- **Channels**: named and coloured, made in the screen. A channel carries exactly one kind of thing: items, fluid, energy or ichor. A node can be on many channels, and per channel it is set to *insert*, *extract* or *both*, with a priority and 9 filter slots.
- **Pipes**: item pipe, fluid pipe, and the flux conduit that already exists as the energy pipe. No screen. They connect by themselves. Clicking an end with the wrench switches it between *in*, *out* and *off*.

## 1. Data storage

| What | Where | Why |
|---|---|---|
| Nodes: position, face, colour, network, settings per channel | Attachment on the **chunk** of the host block | It loads and unloads with the block it belongs to, works on blocks of any mod, and takes no block space |
| Networks: id, owner, name, channels (id, name, colour, kind) | One `SavedData` for the server | Channels survive while no node is loaded |
| Position of every node, per network | The same `SavedData`, as an index only | The screen can list nodes that are not loaded. The chunk is always right: a wrong entry is dropped when its chunk loads |

- Nothing is ever *in* the network. A transfer takes from A and puts into B in **one transaction**: both happen or neither does. So there is nothing to lose on a crash, an unload or a broken node.
- When the host block is gone, for whatever reason, the node drops as an item once. Checked on block updates, on chunk load, and before each transfer.
- A node links to a network by its owner. Default: only the owner and their team can open or change it.

## 2. Networking

- Node looks (face, colour, active or not) go to everyone who can see the chunk, through the synced chunk attachment.
- The screen is a normal menu. The server sends the network's list once on opening, then only what changed. The client sends small requests ("channel 3: rename"), and the server checks distance, ownership and range of every value.
- Filters are ghost slots: they hold a picture of an item, never the item.

## 3. Screen

```
+--------------------------------------------------------------+
|  Channels        |  This node on "Ores"                      |
|  # Ores     item |  [ Extract ] [ Insert ] [ Both ]  [ Off ]  |
|  # Lava    fluid |  Priority  [-]  0  [+]                     |
|  # Main   energy |  Filter    [ ][ ][ ][ ][ ][ ][ ][ ][ ]     |
|  # Feed    ichor |            ( ) only these  ( ) all but     |
|  [ + new ]       |  Nodes: 6, 1 not loaded                    |
+--------------------------------------------------------------+
|  your inventory                                              |
+--------------------------------------------------------------+
```

Dark sculk with bone frames, like the cradle. A line of light runs from the chosen channel to its settings.

## 4. Performance

- Nothing walks through all nodes each tick. Each channel keeps two ready lists, sources and targets sorted by priority. They are rebuilt only when a node, a setting or a chunk changes.
- Each block's inventory is remembered with NeoForge's `BlockCapabilityCache`, so it is not looked up again every time.
- A channel works every 10 ticks (config) and moves a batch. Channels take turns, so they do not all work in the same tick. A channel where nothing moved waits longer each time, up to 40 ticks.
- A limit per tick for the whole server (config) keeps very large networks from slowing the game. What is left over continues in the next tick.
- Only loaded chunks take part. Nothing is kept loaded.

## Ichor

Ichor becomes a **real fluid**. It then flows through NeoForge's fluid interface, so nodes, fluid pipes and tanks of other mods can hold it, and the cradle gets a normal tank connection. It keeps its own channel kind, so ichor and other fluids do not mix by accident.

## Limits (all in the config)

| | Sculk network | Pipes |
|---|---|---|
| Items | 64 per 10 ticks and node | 8 per 10 ticks |
| Fluid, ichor | 4,000 mB per 10 ticks and node | 500 mB per 10 ticks |
| Energy | 20,000 FE per tick and node | 2,000 FE per tick (as today) |
| Reach | Same dimension, any distance | Along the pipe |
| Filter, priority, channels | Yes | No |

## Decided unless you say otherwise

1. Networks stay inside one dimension.
2. A node needs no energy or ichor to run.
3. Ichor becomes a real fluid, as above.
4. The existing flux conduit *is* the energy pipe and is not built a second time.
