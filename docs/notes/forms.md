# Forms: the rules

## How it works
- `Forms` is the only class that changes what is worn or hosted. Public: `toggle`, `bond`, `sever`, `interrupt`, `spend`, `feed`, `heat`, `lock`, `ready`, `award`,
  and for commands and tests `wear`, `host`, `rehearse`.
- State lives in the three attachments. `Wardrobe.suit` is the suit item while it is worn, its energy is in `Vitals`. `bare()` is the single way out of a form:
  it first forgets, then hands over the item, so nothing is doubled.
- **The pack.** Taken off away from a pad, the suit stays in `Wardrobe.suit` and `FormState.stowed` is set; its energy is then in the item. It never becomes an
  inventory item on the way, so nothing can be lost or doubled. `unstow` is the single way out. The key: empty pad = hang up, sneaking = as an item, else unfold.
  `FormState.paint` is a copy of the suit's colour for the clients.
- `Forms.tick` runs in `PlayerTickEvent.Post`: scene (anchor, machine, moments such as the slap at 24, end), then `Upkeep` (drain, hunger, fire, heat, healing, vigor),
  then `FormAttributes`, which works out all modifiers anew and only writes what differs. Login, respawn and dimension changes therefore need no code for attributes.
- `FormStat` is the table of everything a form does to the body; its numbers are the defaults of the config (`rivet`, `reaver`, `stalker`, `howler`, `brood`, `grappler`), and tooltips and the guide
  (`{stats_rivet}`) read the same values. Boosts need energy, or 10% ichor; drawbacks and protection stay. The extra jump is given in blocks and turned into speed.
- `Body` keeps what is only needed between two ticks. `passed(scene, tick)` is true once per moment, also at double speed, never backwards or frozen.
- `ArmourSwap` moves normal armour. The lock is a mixin on `LivingEntity.canUseSlot` (both sides) plus a sweep in `PlayerTickEvent.Pre`.
- `FormDamage`: weaknesses before armour, reduction and energy after it. `FormEvents`: lifecycle, experience, no attacks during scenes.
- `client/form/SceneHold`: pulls the player onto the anchor, freezes the keys, turns the body. The head stays free by 50 degrees either way so you can look down at your
  boots; from frame 94 of dressing the view turns to the front for the helmet.

## Decided where the design is silent
- Death with `keepInventory`: a finished suit stays on, like armour. A symbiote is always hidden afterwards, with exactly 400 mB.
- The first bond belongs to the player from tick 0, not 10, so a logout in between loses nothing. Armour that does not fit is dropped at the feet without asking (you are at the cradle).
- `ready()` is false for a suit at 0 FE and for a symbiote below 10%. Healing also stops when it would go below 10%, so it never starves itself.
- A starving symbiote with an owner at 4 health or less does not come out ("too weak").
- Opening the vents does not cool faster: 100 heat is 70 after the 60 ticks. Creative makes no heat.
- Energy per point of damage counts what the hit would have done before armour, and only for damage the suit works against.
- Bites, the bond and the slap use the `starve` damage type: exact, never reduced, no knockback, and they never kill.
- If the symbiote takes only a part of a kill, the rest is dropped as orbs (if a player did it) and catalysts get nothing.
- Drains are taken every 10 ticks at once (50 FE, 1 mB): every change of `Vitals` is a packet.
- Severance needs the symbiote to be inside. It hands over 400 mB.
- `/scultech timeline` uses the pad under you or a cradle within 4 blocks. A suit seen in it is a prop and vanishes with the scene, a symbiote stays. A real suit you wear stays real.

- The damage table test holds every row it covers to 0.05 of the design, except netherite + Protection IV + elytra at 40 damage: the design says 18.7, vanilla gives 18.647.
  Nothing of ours is in that row, so the test expects 18.65 and the design should say 18.6.

## Commands
`/scultech form none|rivet|reaver|stalker|howler|brood|grappler`, `/scultech host empty|reaver|stalker|howler|brood|grappler [ff8800]`, `/scultech timeline <scene> <tick>|play|stop` ("play" goes on from the frozen tick).
Both paths at once are refused here too. Other players: `execute as`.

## Learned about this version
- `Commands.argument` only takes the wrappers in `net.minecraft.commands.arguments` (`IntegerArgument`). Brigadier's own `IntegerArgumentType` compiles, then stops the server at startup.
- `tickCount` is counted by the level, not by `doTick()`. In tests that call `doTick()` many times per tick, and during `/tick freeze`, use a counter of your own.
- `ServerPlayer.die` sends `ENTITY_DIE` before `LivingDeathEvent`; for mobs it is the other way round, so mob experience can be taken before catalysts hear of it.
- Two hits within 10 ticks: the second one does nothing unless it is stronger. Set `damageCooldownTime = 0` first.
- Respawning a mock player: `connection.handleClientCommand(PERFORM_RESPAWN)`. Calling `PlayerList.respawn` yourself leaves the connection with the dead player, who is then invulnerable.
- `placeItemBackInInventory` fills the hotbar first, so taken off armour pops up in the hand. `ArmourSwap.give` starts with the backpack.
- `BlockEntityTypes.DECORATED_POT` makes a good stand-in for a machine in tests: no ticker, and any subclass of `BlockEntity` may use it.
- The player's food heals during long tests: set the food level to 10.

## Tests
Their names start with `form_`, those of the pack with `form_pack_`. `Stage.pass(n)` plays n ticks at once by moving the start of the scene into the past. `form_every_beat_*` stops all scenes at every
tick in five ways (interrupted, moved away, machine gone, V again, logout) and counts suits, symbiotes and armour before and after.
Pictures and checks with a real client: `bash photo.sh forms` (rules, all scenes by command, portal, death) and `bash photo.sh formsReal` (both paths at the real machines).

## Needs
- gantry: implement `SuitDock.takeArmour(like)` (default: nothing), so armour kept in the pad goes back on when undressing there. Without it the player takes it out by hand.
- hud: `Forms.award(player, NAME)` grants the advancements `scultech:riveted` (dressed at a pad), `scultech:second_skin` (first bond finished) and
  `scultech:it_will_not_share` (either refusal) if files with these ids exist. One `minecraft:impossible` criterion each is enough.
- symbiote: the loud heartbeat below 10% ichor is not made here. `FormState.vigor` is 1 then, and 0 when empty.
