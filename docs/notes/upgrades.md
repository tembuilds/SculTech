# Upgrades: modules, the symbiotes' tree, nodes

All numbers are in the config (`ModConfig.Synced`, sections *Modules* and *Symbiote Upgrades*, `nodeTier1..3`).

## Modules of the RIVET suit
`form/SuitModule` (what there is), `gantry/ModuleItem`, slots in `gantry/GantryMenu` and `client/gantry/GantryScreen`.
- Three slots, no module twice. Changing them gives the old module back. They live in the suit's data, so they go wherever the suit goes.
- Fewer Reserve Cells never leave more energy in the suit than fits.

### Phase 8: the modules of both suits
Design and numbers: `docs/PHASE8_DESIGN.md`. New constants of `SuitModule` go to the end (sent by number, saved by name). `fits` says which suit, `suits` writes the tooltip line, `works` = in, powered, not busy.
- `ability/Mining`: the laser of the Quarry Lens and the Gyro Frame. The laser asks vanilla how fast the pickaxe is, with `lasing` set so that air and water do not count. Its cracks have a negative number, because the wearer would not be told about their own.
- `ability/Shrike`: whom the fins strike. The strike is instant on the server, `client/render/starling/Shrikes` only draws the flight. In first person nothing is drawn within 1.8 blocks of the eyes. The fin is no `Piece`: neither the arms nor the pad know it, so a docked suit shows none.
- `ability/Magnet`, `ability/Deflector` with `mixin/EntityMixin`. The deflector is asked on both sides; a client only guesses, the server knows price and pause.
- Reflex Beacon: `Calling.reflex`, `Body.callAuto`, `FormState.guarded`. Only the suit knows whether it has one, so the home is loaded and asked. Armour comes off one tick after the hit, never in the middle of it.
- Overdrive: always ask `Flight.speed(player, mode)` and `cost(player, mode)`.
- Long Arm: `FormAttributes.update`.

### V6: modules of the SILT
Design and numbers: `docs/PHASE10_DESIGN.md` section 4.
- `ability/NanoCombat`: blade (its damage is in `FormAttributes`) and shield (`FormState.shield`, synced to all; the client asks with `Wish.SHIELD`). Config keys are still called `nanoforge*`.
- `ability/Multitool`: `of(player, state)` picks the tool. The game is asked with a real netherite tool that nobody holds: speed, harvest, drops (rolled again in `BlockDropsEvent`, because loot looks at the empty hand) and sneak + use. Shears by the tags `scultech:multitool_shears` and `multitool_shears_sneaking`. A `Map<Player, ..>` needs one map for each side: in singleplayer both halves of a player are equal.
- Up to Update 7 both were one module, `nanoforge`. `SuitModule.INSTALLED` reads the old name as both. What does not fit any more (Cooling Vents, an eighth module) lands in `SuitData.returns` and is given back by `Implanting.giveBack`: from the player, an item in the inventory, or the table when it is opened. The old item turns into both in the inventory (`gantry/OldNanoforge`).
- `form/Adaptive`: kind and steps, forgotten after the config time. `form/Reconstruction`: death event, after totems, before Second Heart's kind of rescue. `Nanobots.absorb` keeps back what it needs.
- `ability/Swarm`: `Motion.bites`, one for each target. The damage type has its own tags, so it neither pushes nor swallows the wearer's next blow.
- Looks: `render/silt/SiltTools` (blade, five tools and shield, grain by grain), `Raids` (grains on enemies), `SiltPulse` (the ring of light at the table and after Reconstruction). `SiltMotion.forge` works out which tool other players see from the swing and what is looked at; nothing is sent.
- HUD: the squares of Adaptive Plating and Reconstruction stand left of the keys (`Slots.passive`).
- Seen: `all.sh siltModules siltTools fabricator fabricatorPaint`, `lan.sh lanModules lanModulesGuest`, `lan.sh lanDust lanDustGuest`, `server.sh dedicatedSilt 0`. Tests: `gametest/SiltModuleTests`.

## Ability cards
Six modules of `Kind.ABILITY`, two for each tech suit, one at a time (`SuitModule.besides`). Used with sneak + move, wish `CARD`.
- `ability/SuitAbility`: all of the server, state in `Motion`. `client/ability/Drive` moves the player, the server allows it with `AbilityServer.carry`.
- Bulwark roots with transient attribute modifiers, so a crash leaves nothing behind.
- Stasis Pulse cancels the tick of projectiles on both sides (`SuitAbility.hang`, `AbilityEffects`).
- `ability/DustForm`: 10 s, the cooldown starts at its end. `FormState.dust` is synced and saved; dust without a running time (crash, death) is ended in the first tick (`recover`). `PlayerMixin` sets `noPhysics`, `FlightControl.drift` flies, `DustView` turns `smartCull` off inside blocks. `end` looks for room within 16 blocks, else the last free place.
- `ability/Mirror`: not saved, draws enemies every 10 ticks. `client/render/silt/DustCloud`: the cloud, and hides the player.
- Without a card `Slots.LOCKED` shows the lock.
- Seen: `all.sh abilityCards abilityCardsSilt`, `lan.sh lanCards lanCardsGuest`. Tests: `gametest/AbilityCardTests`.

## The tree
`form/Upgrade` is the whole tree: tier, what it needs, strain, text. `form/Growth` is what one symbiote knows: learned, reserve, which of the last two is in use.
- Growth is part of the `Genome`, so it goes along with bonding, letting go, a new colour, death and relog without code of its own.
  With `loseSymbioteOnDeath` it is lost together with the symbiote.
- Old genomes have no growth and start with an empty one. Unknown upgrades are dropped when loading, the rest stays.
- **Only the server decides**: the screen sends `GrowPayload(upgrade)`, `Forms.grow` checks strain, order, price, spectator. Creative pays nothing but keeps the order.
- **Reserve**: `Forms.nourish`. Kills while the symbiote is worn (20 mB per experience point, the player keeps the experience; near a cradle with room half of what the kill gives, see [cradle.md](cradle.md)) and *Feed* in the cradle.
- The SculTech suit learns with the same tree, see scultech.md.
- Always ask `Upgrade.X.in(player)`: false as well while the symbiote is not worn or the other last upgrade is in use.
- Numbers that depend on an upgrade are functions in `Abilities` (`lashRange(player)`, `tendrilRange(player)`...). Client and server ask the same ones.
- The Grappler's branch is asked in `ability/Tentacles` and `ability/FarHands`.
- Sneak + strike: the client asks for `SPECIAL` only if Shade is ready or Devour has prey. Otherwise it is the ordinary strike.
- Shade: mobs lose their target and `LivingChangeTargetEvent` keeps them from finding it again. The invisibility is taken back at the first hit, unless a potion lasts longer.
- Screen: `client/hud/UpgradeScreen`, key K or the cradle's *Upgrades*. Choose first, then *Learn*, so that no click spends ichor by accident.

## Nodes
`Node.tier` (0 to 3), items `NodeThings.UPGRADES`, `NodeMenu.install`.
- The faster of two linked nodes sets the speed (`FlowChannel.nextTarget`), for every kind. Before update 3 the slower one did, and an upgrade in one node did nothing.
- The place in the screen is a button like the filters, not a slot. `UPGRADE` changes it with the cursor, `UPGRADE_OF` takes it from a slot (shift and click). Always one item in, the old one out.
- `NodeThings.itemsOf(node)` is what drops, node and upgrade. Clients in the world do not know the tier, only the open screen does.

## Art
`bash tools/upgrade_art.sh` (modules, node upgrades, symbols of the tree), `bash tools/cradle_art.sh` (background of the tree, buttons).

## Seen
`bash photo.sh modules`, `bash photo.sh starlingModules`, `bash photo.sh upgrades`, `bash photo.sh nodeScreen`. Game tests: `ModuleTests`, `UpgradeTests`, `NodeMenuTests` (`node_upgrade_*`), `flow_upgraded_nodes`.
