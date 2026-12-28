# Ichor as a fluid

`logistics/Ichor` (registration, tag, `resource()`, `endless()`), `logistics/IchorFluid` (behaviour), `client/logistics/IchorClient` (textures, fog).
Art: `bash tools/ichor_art.sh`. Tests: `gametest/IchorTests`. Pictures: `bash photo.sh ichor`.

## How it works
- This game version has no `FluidType` and no separate flowing fluid: `scultech:ichor` is one fluid, its properties are in `Fluid.Properties`.
- Creeps (20 ticks per step, 3 blocks far), light 9, two sources never make a third. Nothing washes it away, water from above included.
- Wading is slower than in water, no swimming pose. It does not hurt or drown, breaks a fall and puts out fire.
- Tags: fluid `scultech:ichor`; item `c:buckets/ichor` (in `c:buckets`); block `replaceable` and `washed_away_by_fluids`, as water and lava.
  Not in `c:experience`: other mods would then turn it into experience and back.
- The bucket works in dispensers through vanilla's `FILLED_BUCKET` behaviour.

## The tank of the cradle
- `CradleBlockEntity.Tank` is a `SnapshotJournal` over the `ichor` field. Saving, comparator and sync happen in `onRootCommit` only.
- The glass has no block entity, so `CradleBlock` and `CradleBlockEntity` tell the capability caches when either half comes or goes.
- The tank of a removed cradle moves nothing: what somebody put in there would be lost.
- Growth takes what it needs per tick; a pipe that drains the basin starves the culture, which then waits.

## Who holds ichor
- Cradle, symbiote generator, ichor crystallarium: 8,000 mB each. Ichor tank: 16,000 (`ichorTank`). Only cradles catch kills.
- `machine/FluidStore` is the tank of the new blocks. The rule "ichor only" or "anything but ichor" is in its `isValid`, so it holds for buckets, pipes, nodes and other mods.
  Nothing can be taken out of the generator and the crystallarium, only out of the tanks.
- A broken generator, crystallarium or harvester turns its ichor into experience (`Cradle.spill`), a tank keeps it in the item.

## For the guide
- Ichor bucket: **no recipe**. Use an empty bucket on a cradle with at least 1,000 mB. Use the full one on a cradle to pour it in, or anywhere to empty it.
- With less than a bucket in the basin, or no room for one, the click opens the cradle's screen instead.
- `guide_complete` wants a page that names `ichor_bucket`; the lead adds it.
