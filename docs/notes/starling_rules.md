# Starling: the rules on the server

Design: docs/PHASE7_DESIGN.md. Code: `form/Calling`, `form/Flight`, `form/Home`, `form/SuitData` (kind, owner), `gantry/SuitSection`, `ability/Cutter`.
Tests: `StarlingTests` (pad, call, death, saving), `StarlingFlightTests` (flight, energy, laser), `FormTests` (every scene at every tick).

## How it works
- **One item, one place.** Pad slot, wardrobe of the player, or an item. It changes place within one tick; what flies is only drawn. `stowed` + kind STARLING = "with you", unseen.
- **Link** (`ModAttachments.HOME`: dimension, pad, suit id) = who may call the suit, and where it waits. Only made on purpose: `Calling.link` from the pad's screen (docked) or `client/hud/LinkScreen` (worn, carried; `LinkPayload`). `unlink` works anywhere; a pad clears the owner of its suit as soon as the unlinked owner is online (`dropLink`). Homes saved before links existed count as links. Synced to its own player, kept on death.
- **Guest** (`ModAttachments.GUEST`): the way back for a suit put on without a link. It cannot be called, only sent back. `SuitDock.comeHome` keeps the id of a suit that flies home, `dock` is by hand and renews it.
- The pad decides about a link: kind, id and owner must match, else home is forgotten and "no longer on its pad" is said.
- **Call**: only in the dimension of its pad (`Calling.reaches`, also for the Reflex Beacon); taken off elsewhere it still flies home. `Forms.toggle` -> `Calling.call` -> ticket (3x3 chunks, 200 ticks) -> `Calling.tick` asks `getChunkNow` in every tick of the player, at most 100 ticks -> all conditions again -> armour off, slot empty, wardrobe, vitals, form -> player saved.
- **Leaving**: ticket at the start of the scene, and at every turn (G again), because turning often can take longer than a ticket lasts. Home loaded and free at the end: docked. Else it stays with the player.
- **Put on from the gantry**: `STARLING_DRESS`, clamped, 112 ticks, nothing but the void and commands can hurt (`SceneType.safe`). Pushed away, pad or arm gone, logout, death: back onto its hooks, or with the player if there is no room. The call from afar stays `STARLING_CALL`.
- **Handing it out as an item** (sneak + G, `/scultech form none`, hardcore death) forgets the home. Otherwise a copy left on the pad by a crash could be called later.
- **A pending call ends** with anything that goes through `Forms.interrupt`: logout, dimension, respawn, death, commands.
- **Flight**: `CREATIVE_FLIGHT` modifier while `Flight.allowed`. `FormState.flight` is what everybody sees. Billed every 10 ticks: the dearer of what the client says and the speed the server sees.
- **SINK** lasts until ground, water, a ladder, a vehicle, or until flying is allowed again; then it goes over into flying by itself.

## Decided where the design is silent
- A call that is turned around costs its 25,000 FE all the same.
- `keepInventory` and dead while it was coming: the suit is with you afterwards, not worn. An unfinished scene never counts as worn.
- A crash copy on the pad is removed when that pad ticks, is asked, or shall take the suit back, while the owner has the real one on or with them. At login the home is loaded once to look for one (`Calling.resume`). Not if the owner handed the real one out as an item before: then the copy stays there, but cannot be called.
- The player is saved in `Forms.fly`, for every way off a pad: the chunk can be on disk ten seconds later, the player only at the next autosave.
- **Clones from creative** have the id of the first one. A suit without an owner gets a new id when it is hung up by hand (`SuitData.renewed`), else it would be thrown away as a crash copy.
- Sending it home waits up to `PATIENCE` ticks for the chunks, at the last frame of the scene.
- SINK is not saved. `Flight.resume` sets it again for a suit without power in the air. A ladder or vine does not end it, only ground, water, lava or a mount.
- The pad dresses a Starling also while it still charges it, a Rivet only when it is full, as before.
- The owner is wiped from a loose item in the first tick in an inventory (`SuitItem.inventoryTick`), not at the click.

## Learned
- **The server moves players too.** `ServerPlayer.doTick` lets them fall, sets `onGround` when that hits something, and only afterwards `ServerGamePacketListenerImpl.tickPlayer` puts them back. In `PlayerTickEvent.Post` position and `onGround` are therefore not what the client said: up to 4 blocks above the ground a sinking player "landed", and secret hovering looked like falling. `Flight.observe` notes both in `PlayerTickEvent.Pre`, and ground only counts where there is a collision below (`Flight.stands`).
- `abilities.flying` is saved, the attribute modifier is not, and `doTick` clears `flying` without permission before our tick. So `Flight.resume` gives the permission at login.
- `causeFallDamage` returns at once for everybody who `mayFly()`. To test our own rule, flight has to be switched off.
- Tests: `StarlingTests.tick` does what the connection does (tick, then back to where the client is). A mock player who is never put on the ground counts as flying in secret after 80 ticks.
- Tests: chunks take real time, test ticks are much shorter than 50 ms. Wait for a condition, not for a number of ticks (`thenWaitUntil`).
- Tests: `setChunkForced(false)` also takes the chunk from a neighbouring test that runs in it, which then never ends. Use chunks far to the east (`RepulsorTests.EAST`, `StarlingTests.remote`).
- `repulsor_range` failed now and then because it gave its chunks 20 of those short ticks. It waits for them now, and stands far from the others.
- `tests.sh` runs everything in one server. It used to start three Gradle runs that wrote the same `build/moddev/gameTestServerRunVmArgs.txt`, so one share could be run twice and another not at all.
