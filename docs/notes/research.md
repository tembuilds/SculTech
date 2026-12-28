# Research

Packages `research` (rules) and `client/research` (screen). Art and models: `bash tools/research_art.sh`; do not edit the JSON or PNG files by hand.

## How it works
- `Dish`: one puzzle and all its rules, without chance. `pulse(layout)` says when each cell is reached and by whom, `wrong(pulse)` which marks broke the law.
  The server judges with it, the screen draws with it.
- `Law`: what a pulse must do. Each strand has one (`Law.of`). Howler uses `ON_THE_BEAT`, Brood uses `BROODS`, Grappler uses `ANCHORS`.
  An anchor must be reached first from the side of its arrow. Growth from two sides on the same beat is wrong. `Dish.turned` turns the arrows too.
- `Boards`: 64 dishes for each law from `data/scultech/research/boards.txt`, laid down in one of 8 ways. Only the server reads it.
  `solution(dish)` finds the layout that solves a dish again. It never goes to the client.
- `Research`: item component of the gene vial. It holds the dish itself, not its number, so research that has begun goes on after a change of the bank.
  A dish that is no longer in the bank is replaced by a new one of the same strand (`ResearcherBlockEntity.refit`), because hints need its solution.
  `hints` are the organs the player paid for. They stay in the vial.
- `ResearcherBlockEntity`: one slot. Every move, pulse and hint is judged here. The vial in its slot carries everything, only the number of hints
  left has a data slot. A hint takes `researchHint` levels on the server, after it is known that there is a step to show.
- `ResearcherScreen`: plays a pulse by itself. The server sends the sample at once, the screen shows it after the growth is over.
- The list glides by pixels and always shows half of the next strand; the arrow goes at the first scroll. Parts are buttons (`Part`), those a strand does not use are grey. The briefing shows once per player (`Researcher.briefed`, menu button `BRIEFED`).
  Without research it shows the strands: `StrandPreview` draws any strand from its form alone, `FormStat.lines` lists what it changes.
- `Researcher.learned`: strands a player has researched, an attachment only they are told about. The strand they host counts too.
- The sample goes into the cradle, see [cradle.md](cradle.md).

## A new strand
Add it to `Strain`, give it a law in `Law.of`, its colour in `tools/ResearcherArt.java` (`items/dna_sample.json`), and texts for its law and cells in
`src/main/lang/research.json`. Tests, JEI and the creative tab follow by themselves.

## New dishes
`tools/research`: `java Measure.java 64 8` searches (about half an hour), `java Bank.java out .../boards.txt` packs. A test solves every dish in all 8 ways.
Marrow in the file is the cheapest solution plus 1 or 2. The config value `researchMarrow` comes on top.
