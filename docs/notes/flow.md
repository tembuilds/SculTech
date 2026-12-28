# Flow: the transfer engine of the sculk network

| Class | Job |
|---|---|
| `Flow` | Who works when: changed networks, rebuilding, due channels, queue, budget, clearing. `Flow.report` tells what a channel did and what it cost |
| `FlowChannel` | One channel of one network in one dimension: ready lists, and the turn it is in |
| `FlowEnd` | One loaded node in these lists, with its `BlockCapabilityCache` |
| `FlowCargo` | What differs between items, fluid, ichor and energy: limits, filter, take and put |

## Rules
- **Turn**: every source, higher priority first, offers up to its limit to the targets, higher priority first. Targets of one priority get equal
  shares (never less than 1/8 of the limit, or one bucket), then those who want more get the rest. Who comes first changes, for sources and targets.
- **Limits** count per node, channel and turn, times the factor of the better upgrade of the two nodes. A node on two item channels may move 64 on each. Energy: `networkEnergy` x `networkInterval` in one go.
- **One transaction per pair**: look how much the source gives, put that into the target, take exactly what it accepted. If the source cannot give
  exactly that (a cauldron gives whole buckets) this is undone.
- **BOTH** gives only to nodes on INSERT, or on BOTH with a *higher* priority. So inside a channel things only move up and come to rest.
  Two channels can still make a circle, if a player builds one.
- **Never to itself**: same block, other half of the double chest, or the very same handler object.
- **Filters**: both ends must agree. No picture: everything passes, in both modes. A plain item picture matches every such item; a picture with
  components of its own only items that have the same in those. In fluid channels a picture means the fluid in the item; an item without fluid matches
  nothing. Ichor and energy ignore filters.
- **Waiting**: `networkInterval` ticks, after idle turns twice, four times as long, up to 40 ticks. Any change to the network wakes it, but never
  earlier than one interval after its last turn, so changing settings does not get around the limits.
- **Budget**: 1 pair = 16 units, more for each further kind of item and for huge stores; looking into a source and skipping a pair cost a little too. A pair
  with very many kinds stops after 512 units and goes on later. After 64 pairs the next channel gets its chance.
  The queue keeps its order over ticks.
- **Loaded** means: blocks tick there (simulation distance). A double chest looks at its neighbour, and only around ticking chunks all neighbours
  are loaded, so nothing ever loads a chunk. Before each transfer `FlowEnd.handler` asks `Nodes.at` and `Nodes.check`.
- **Double chests are looked up every time**, not cached: NeoForge does not tell the cache of one half when only the other half is loaded again or replaced
  without a block update. The old half would swallow items, and give those it still has a second time.
- **A block that throws**: logged once, everything undone, node left alone until the node itself is changed (or the server restarts).
- While `/tick freeze` is on nothing moves.

## Known limits
- A node on a conduit that leads back to the battery it is fed from moves energy in a circle. Nothing is lost, only its share of the limit.
- An idle channel notices new items after 40 ticks at most.
- Any change rebuilds all lists of that network, once per tick at most, and an unfinished turn starts again at its next time. From 1,000 ends (nodes x their
  channels) on, 20 to 40 ticks lie between two rebuilds. Until then a deleted channel or a changed kind works on as before; a changed node does nothing.

## Measured (`flow_200_hosts`, 100 barrels into 100 barrels, tests running beside it)
64,000 items: 1.1 ms per tick for 660 items per tick. All full and nothing to do: 0.07 ms per tick. The test logs both numbers.

Attacks: `gametest/FlowAttackTests`. 1,008 nodes on one channel: 1 ms per tick while working, about 1 ms per rebuild (32,000 ends: 37 ms).
