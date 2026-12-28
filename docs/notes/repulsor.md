# Repulsor (arc lance)

## Range
- `ModConfig.SYNCED.repulsorRange`, default 64, 8 to 128. Read through `Abilities.lanceRange()` by the server's aim and the client's prediction.
- `Aim.line` ends at the first chunk that is not loaded (`Aim.loaded`, `getChunkNow`). On the server `level.clip` would load that chunk and wait for it. This also holds for the tendril.
- `Show.number` of a LANCE has two bits: `CHARGED` and `MET` (it ends at a block or creature). The client no longer guesses from the distance whether it was open air.
- `SIGHT` (512) is far above the largest range. Who does not track the shooter sees no beam, even if it ends right beside them.

## Look
- `client/ability/RepulsorDrawing`: only boxes, 16 pixels to a block, 32 for the flash and the charge in your own hand. Whole numbers of pixels, a new picture per tick, no fading:
  the beam gets thinner in steps and then loses pieces.
- Parts: white core, torn amber shell, bolts with right angles, for the full charge also sparks that wind round it; flash at the palm (cross, turned cross, crumbs);
  on impact a hot plate, a square ring of cubes over the surface, crumbs, embers. The ring lies on the face that was hit; on a creature it faces the shooter.
- Texture `textures/entity/ability/repulsor.png`, 4 tiles of 16x16 (white, amber, shell with holes, ember), painted by `java tools/RepulsorArt.java` (run in the project folder).
- Render type: vanilla `entityCutoutCull` at full light with all normals up. It is solid, so "Improved Transparency" does not matter to it. Culling is needed: the shell has holes,
  and seeing its inside looks like a broken crate.
- Particles are vanilla ones: electric spark, small flame, poof, block crumbs, crit on creatures. They are added with `overrideLimiter`, otherwise nothing is seen beyond 32 blocks.
- `lessFlashing`: no flicker, amber instead of white, no cross at the palm.
- `Glow` and `Strokes.quad` are only used by the symbiote abilities now.

## Learned
- NeoForge loads the chunk an entity is put into (`setPosRaw`), so a test cannot place a player in a missing one.
- `level.addParticle` drops everything farther than 32 blocks from the camera.

## Look at it
`bash photo.sh repulsor 220` (130 s): day and night, tap and full, own eyes and outside, wall, creature, less flashing.
