# Pipes: item pipe, fluid pipe, flux conduit

## For the player
- Pipes join by themselves: to pipes of the same kind and to every block with the matching inventory, tank or battery.
- **The first item or fluid pipe put onto a block takes out of it. Every other block the line touches gets filled.** Chest - pipe - chest needs no wrench if one starts at the full chest.
- Resonator on an end: in -> out -> off -> in. On the joint between two pipes: joined <-> separated. The action bar says what it does now.
- Looks: *in* = flat plate, *out* = plate with a dark pump and a lit band, *off* = cap with a red cross.
- All three have the same riveted casing, 8 pixels thick like outline and hitbox. Item pipe: brass with iron flanges. Fluid pipe: copper with teal flanges.
  Flux conduit: dark iron with copper flanges and lamps in place of the sculk windows: dark, amber (a trickle) or bright (plenty).
- 8 items or 500 mB per 10 ticks and pulling end, 2,000 FE per tick and line (`pipeItems`, `pipeFluid`, `pipeEnergy`). Equal shares for all targets.

## How it works (package `machine`)
- `BasePipeBlock`, `PipeBlockEntity`, `PipeLine` are shared by all three. `ConduitNetwork` adds the glow and the limit per line, `ResourceLine` items and fluids.
- The six flags in the block state are the truth about connections. What an end does is in the block entity (`ends`, two bits per side, 0 = in): as block states it
  would be 8,192 of them. Conduits of older worlds have no `ends`, so all their ends are "in", which is what they always did.
- "In" means: the line may put things into the block, and whatever the block pushes by itself goes on. "Out" means: the line also takes, and never puts anything in.
- Nothing is stored. A pull looks how much there is (rolled back), hands it to the targets, takes out exactly what they took, and commits. If the numbers differ, nothing happens.
- What is pushed in from outside goes straight on in the same transaction or is refused, at the same speed as a pull. Nothing can be taken out of a pipe.
- No ping-pong: only "in" ends are targets, never the block it came from, never the other half of the same double chest or cradle, never the same storage at another place. Two hoppers that push into one line do not
  feed each other in circles (`gives` / `takes`, as with batteries). `busy` stops loops through pipes of other mods.
- Fluid: a line carries one fluid; another one may follow after 40 quiet ticks. Cauldrons only know whole buckets: if 500 mB do not move, the end tries 1,000 and rests twice as long.
- Work: only pipes with an "out" end are looked at (`PipeLine.PULLING`, cleaned on unload). Idle ends wait 10, 20, 40 ticks; conduits 1, 2, 4 .. 40.
- Ends are drawn by the custom block state part `scultech:pipe_ends` (`client/logistics/PipeClient`) from the block entity's model data.
- `bash tools/pipe_art.sh` writes textures, models and block states of all three (`tools/PipeArt.java` has the colours, `tools/CasedPipe.java` the casing: a 32x32 sheet from character maps).
  Only the animated light of the conduit (`flux_conduit_wire_0` to `_2`) comes from `tools/machine_art.sh`.
- `bash photo.sh pipeLook`: every shape of the casing and the three states of the light.

## Known limits
- A crafter throws on the ground what a pipe does not take at once: of 16 glass panes 8 go into an item pipe.
- If both ends of a line are "out", nothing moves. The look shows it; no message.
- A pipe never loads a chunk. The line ends there and looks once a second whether the chunk is back: it may return without `onLoad`.
- Things only go into and out of chunks whose blocks tick, as with nodes: a double chest would load the chunk of its other half.
