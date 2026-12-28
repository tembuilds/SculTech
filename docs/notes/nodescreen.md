# Screen of the sculk node

Server: `logistics/NodeMenus` (menu type, payloads, `open`), `logistics/NodeMenu` (all rules). Client: `client/logistics/NodeScreen`, `NodeScreenClient`.
Art: `bash tools/node_screen_art.sh` (uses the palette and noise of `CradleArt`). Do not edit the PNG files by hand.

## How it works
- The place for the upgrade is a button too, but it does take the item. See `upgrades.md`.
- The menu has only the 36 slots of the player. Filter places are buttons of the screen, not slots, so no container click can reach them. `quickMoveStack` moves nothing.
- The client sends `Ask(container, what, channel, value, name)`. For a filter it only names the place: the server looks at its own cursor or slot and makes the picture.
- `NodeMenu.ask` checks on every request: this menu is open, at most 20 per tick, alive, no spectator, `stillValid`, channel, range of the value. Priority is sent as a step, so quick clicks add up.
- `stillValid`: same dimension, in reach, node still there and of the same owner, `Networks.mayUse`, host still there or replaced by something the node fits on.
- `changes()` runs once per tick and open screen, compares with what was sent last and sends the difference. So it does not matter who changed something or how.
  Nodes are counted every 10 ticks, and at once when this node changed.
- The first `Update` follows directly after the open packet. `made` tells only the player who made a channel which one it is, the screen then goes on to its name.
- The client changes nothing by itself. It shows what the server said, one round trip later.
- `NodeMenu.filters` and `refuses` are asked by both sides: the server to refuse, the screen to say why.

## Decided where the outline was silent
- New channel: first what it carries, then its name. The server picks a colour that is not used yet.
- The left window turns into the choice of kind, colour or name. Esc or Back leaves it. Kinds are not cycled with one button, passing "energy" on the way would connect things.
- Delete: a second click within 3 seconds. Loaded nodes forget the channel at once, others the next time one of their links is changed.
- "Whitelist" whose last picture belongs to a mod that is gone switches itself off when it is loaded. Otherwise it would let everything through.
- A picture keeps the components of its item (name, enchantments). More than 1,024 bytes are refused (full shulker boxes, books): it is saved with the chunk and sent to everybody who looks.
- A picture without a fluid that was made while the channel carried items stays when the kind changes. What it means then is up to `Flow`.
- Full colour mark in the list: this node takes part. Only an outline: it does not.

## Learned about 26.4.1
- `AbstractContainerScreen.slotClicked` gets a `SlotWidget`. Clicks on widgets never reach the slots.
- `ObjectSelectionList` clears its selection when the keyboard leaves it, `setSelected(null)` is ignored here for that reason.
- `KeyEvent`: enter and escape are read from the scancode, tab and arrows from the key code.
- `DyeColor` has no colour value any more.

## Photos
`bash photo.sh nodeScreen`: empty, new, name, every kind, refused item, carrying, long names, scrolled, keyboard, node not loaded, 427x240, 480x270, 640x360. Opens with `NodeMenus.open`, nodes are put with `Nodes.put`.
`bash photo.sh clientAttack`: the whole way by real clicks and keys, with JEI, other players interfering, all sizes, 1,664 nodes in view (times in `build/photo.log`, "ATTACK").
`bash photo.sh pipeAttack`: ends of pipes after their chunk was away and their neighbour changed, and the guide's pages about logistics at three sizes.

## Connect
A node is on a channel when its `Link` has a mode other than OFF, and only `What.CONNECT` gets it there. `MODE` is refused while it is not connected. Before that the mode keys only choose what Connect will ask for (`NodeScreen.wanted`); filter and priority can be prepared.
