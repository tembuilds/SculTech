# Cradle

Packages `cradle` (rules) and `client/cradle` (looks). Art and block models are written by `bash tools/cradle_art.sh`; do not edit the
JSON or PNG files by hand.

## How it works
- `CradleBlock`: two halves like a door. Only the lower half has a block entity. `lit` (light 7) while something lives in the glass.
- `CradleBlockEntity`: `ichor` and either a `Culture` (undecided, still growing) or a `SymbioteData` (has a strand). Never both, never lost:
  broken, it drops as an item with all its data, and the ichor turns back into experience.
- `CultureMood`: how it behaves in the glass. Moved by the client only. Curling up, refusal, growing and waking arrive as block events.
  First bond and severance are read from the scenes of nearby players whose `machine` is this cradle.
- `CradleMenu` / `CradleScreen`: the server decides, the screen shows and asks. Bond and Let go need a yes. The symbiote is taken by a click on the tank (an undrawn button over it): a finished one at once, a culture after a yes, because it uses up the sample.
- `ProbeItem`: `probe(...)` holds the whole rule and says what happened.

- The ichor is also a tank for pipes, nodes and other mods (`CradleBlockEntity.tank`, see [ichor.md](ichor.md)): all sides of both halves, ichor only, in and out.
  Experience, growth, buckets and the tank share the one number. Clicking with a bucket or a tank item moves ichor; if nothing can move, the screen opens as before.

## Numbers and choices the design left open
- It grows 5 of 3,000 units per tick (`CradleBlockEntity.GROWS`): a stage takes 7.5 s, all four 30 s. The ichor for it is the config `growthIchor`, spread evenly.
- Kills: `Cradle.killIchor`, 40 mB (`killIchor`) for each point. Points: the experience, or a quarter of the health (`killHealth`) if that is more, at most 100 (`killPoints`).
  All cradles with room within 8 blocks (`killRange`) share it (`Cradle.hungry`, `Cradle.absorb`): the fullest is served first, what does not fit goes to the others.
  A symbiote wearer who kills near such a cradle gets half, for its ichor and its reserve. Called once per death, from `FormEvents.shareExperience`.
  A creature without experience gives nothing. Only what no cradle and no wearer took goes on to catalysts and orbs.
- Poured experience stays at 20 mB per point (`MB_PER_XP`). A broken block gives back 1 point per 40 mB (`Cradle.spill`), or kills would double experience.
- A DNA sample in its slot keeps its strand awake (`awake`). Taken out, the strand sleeps again and the growth stays. `decide` uses the sample up when bonding
  or taking it works, never when a bond is refused.
- Cradles counted sounds until V3. `Culture.CODEC` still reads that tally: 64 = awake without a sample, less = nothing.
- A bonded culture starts with 1,000 mB (design). A symbiote item keeps its own ichor, so after a severance it starts with 400.
- Sneaking with the probe lifts a wild shrieker as a block. Without sneaking it only gives a hint, so nobody loses a spore by accident.
  Taking the spore makes the shrieker call out at once, with the usual consequences.
- With two strands awake (an old culture plus a sample) one must be clicked first. With one awake it is chosen already.
- The culture in the glass is `CultureBlob`, not `CultureModel`: the feelers of the latter reach half a block out, through glass and bone.

## Learned about 26.4.1
- Mouse buttons in `MouseButtonEvent` count from 1: left is 1. `event.isLeftMouse()` is safe.
- The use key repeats every 4 ticks, so pouring keeps its own clock.
- Model faces above y 16 need written-out `uv`, or the whole model fails with "Cannot compute translucency out of bounds".
- `{"sprite": ..., "force_translucent": true}` as texture makes a face blend.
- `submitCustomGeometry` draws later: pass immutable records, not the render state.
- `BlockPos.asLong()` is negative for half the world. Use `floorMod` before using it as a seed (eyes grew metres tall).
- Tooltips of inactive buttons: `isHovered` and `isMouseOver` are false for them, test the rectangle yourself.
- Glass sounds have no constant in `SoundEvents`; make the event from its id.
- `TriState` is `net.minecraft.util.TriState` now.

## Needs
- **symbiote**: make the ten-argument `CultureModel.submit(..., feelers, eyes)` public, and use it in `SymbioteWorld` with short feelers while the
  thing is in the glass: they reach through glass and bone. `SymbioteWorld` draws it in the glass during bond (0-4) and severance (47-80),
  `CradleRenderer` at all other times, so it changes shape for a moment. With `feelers` 0, `CultureModel` could replace `CultureBlob`.
- **abilities**: `scultech:show_ability` is sent to test players that cannot receive it, which fails `ability_feast` in the full test run.
- **hud**: loot table `blocks/incubation_cradle` that drops the item only for `half=lower`; tag `mineable/pickaxe`; recipes for
  `incubation_cradle` and `biopsy_probe`.

## By hand
Not tried by a person: whether 7.5 s per stage drags, and the volume of the squish when you step up to the glass.

## Spawners and the probe
- `ProbeItem.liftSpawner` writes the block entity down, removes the block, then gives `lifted_spawner` with `LiftedSpawner`. It needs a free slot, and lifting anything first asks `CommonHooks.fireBlockBreak`, so claim mods can forbid it. Switch: `probeSpawners`.
- The probe starts a game first: `cradle/Extraction` (one session per player, server only) and `client/cradle/ExtractionScreen`. The spawner goes only on a win; a miss too many, a late cut or closing the screen destroys it. A disconnect, a restart, dying or walking away ends it without loss. `busy` keeps a second player out. Tests drive it with their own clock. Values: `extractRoots` (0 = no game), `extractMisses`, `extractSpeed`, `extractLight`. What counts is the pale line in the pulse against the node, whose width is just what `Round.hits` accepts; the whole ms the client judged is what it sends. The icon is flat, 33 x 33, painted by `tools/extraction_art.sh`. Seen: `all.sh extraction`, `server.sh dedicatedSpawners 0`.
- Placed, the data is loaded after the vanilla placing is through (`LiftedSpawnerItem.place`), otherwise our component would replace those of the block entity.
- `seal`: a hash with a secret of the world (`spawner_key`). Creative clients send whole items, and vanilla lets only operators place spawners with data. Without the right seal only operators can place it.
