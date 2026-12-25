# Research: drawn and composed magic in games

**Status:** background, gathered December 2026. *Code* means we read the source. *Unverified* means we found no primary source.

## Minecraft mods with freehand circles

Several small mods already draw Witch Hat Atelier magic. Details not marked *code* are the authors' claims.

| Mod | What it does | Licence |
| --- | --- | --- |
| [Witch's Atelier](https://github.com/fimkov/witchsatelier) (NeoForge 1.21.1) | The most complete. Ink on any block face, paper, shoes and gear; closing the ring casts | MIT |
| [WHA-Magic](https://github.com/Maxello1/wha-magic) (Fabric 26.2, alpha) | Paper only. A ring with a gap is stored as a prepared spell | Restricted: read, don't copy |
| [Witch Atelier](https://modrinth.com/mod/witch-atelier) (NeoForge, alpha) | Exact pixel patterns on a canvas grid | CC BY-NC-SA |
| [Witch Glyphs](https://moddex.gg/mod/witch-glyphs) (NeoForge 1.21.1) | The ring snaps to a perfect circle; steadier lines are stronger | Not found |
| [Rune Wand](https://www.curseforge.com/minecraft/mc-mods/rune-wand) (Fabric) | Runes drawn in the air, named and scored live ("Lightning 93%") | All rights reserved |

Outside Minecraft, the browser [WHA Spell Simulator](https://github.com/ytnrvdf/wha-spell-simulator) and the Noita mod [Witch's Sealbook](https://github.com/Andrinha/witch-sealbook) are MIT, but some Sealbook symbol shapes are CC BY-SA ([notices](https://github.com/Andrinha/witch-sealbook/blob/main/THIRD_PARTY_NOTICES.md)).

**Teaching.** Witch's Atelier starts players on a ring with one symbol. Holding a book and a pen shows a faint copy of the page's glyph to [trace on the block](https://fimkov.github.io/witchsatelier-wiki/getting-started/).

**Known trouble.** Its [changelog](https://github.com/fimkov/witchsatelier/blob/main/CHANGELOG.md) fixes many misreadings: hurried symbols, rings drawn in pieces, crowded symbols, upside-down lookalikes. It stores a template version with each stroke, so old drawings keep their meaning when shapes change *(code)*. Player opinion is unverified: its comments wouldn't load.

## Other games and mods

| Game | Input | Praise | Complaints | Teaching |
| --- | --- | --- | --- | --- |
| [Hex Casting](https://github.com/FallingColors/HexMod) | Lines snapped to a hex grid and looked up by their turns; no fuzzy matching *(code)* | "[How clever you are](https://moddex.gg/mod/hexcasting/reviews/931)" decides your power | An addon exists to [confirm you drew the right pattern](https://modrinth.com/mod/hexcessible) | In-game book shows stroke order. Great Spells differ per world and are found on scrolls |
| [Ars Nouveau](https://ars.guide/1.21.1/docs/spell_theory/glyphs/) | A row of glyphs picked from a menu: forms, effects and augments | Unverified | Unverified | In-game book |
| [Psi](https://modrinth.com/mod/psi) | Pieces on a grid, like a program | Unverified | Unverified | Levels unlock pieces with tutorials |
| Arx Fatalis | Mouse-drawn runes, combined into spells | "[Feels like I'm actually casting spells](https://gog.com/forum/arx_fatalis/good_game)" | Fails if a side is "[too long or not straight enough](https://gog.com/forum/arx_fatalis/cannot_cast_spells/page1)"; similar runes get confused | Rune guide in the spellbook, called hard to read |
| Okami (Wii) | Brush strokes while time stops | "[Engaging battle mechanic](https://nintendoworldreport.com/review/16579/okami-wii)" and puzzle tool | "Finicky"; one bad stroke restarts a sequence; a reader says circle strokes get mixed up | Techniques learned one at a time |
| Magicka | Eight elements on eight keys, mixed freely | [Care in how elements combine](https://www.pcgamer.com/magicka-review/) | Players fall back on [one favourite combination](https://www.gamereactor.eu/magicka-review/); a big hurdle to learn | Practice; extra recipes hidden in levels |

In Arx, runes already read are kept while a failed one is redrawn, and finished spells can be stored. The fan port Arx Libertatis (GPL) made a "less strict" recogniser [the default](https://github.com/arx/ArxLibertatis/blob/master/CHANGELOG).

## The $ family of recognisers

All compare a drawing with stored examples (templates) and return the nearest. The reference code is [New BSD](https://depts.washington.edu/acelab/proj/dollar/index.html), in JavaScript and C#.

| | Strokes | Order and direction | Rotation | Accuracy with other people's templates | Cost |
| --- | --- | --- | --- | --- | --- |
| [$1](https://faculty.washington.edu/wobbrock/pubs/uist-07.01.pdf) | One | Direction matters | Ignored | 97.1% | Low |
| [$N](https://faculty.washington.edu/wobbrock/pubs/gi-10.02.pdf) | Many | Any, by storing every permutation | Ignored, or limited to ±45° | 96.4% | A 5-stroke symbol makes [3,840 permutations](https://depts.washington.edu/acelab/proj/dollar/limits/index.html) |
| [$P](https://faculty.washington.edu/wobbrock/pubs/icmi-12.pdf) | Many | Ignored | Matters | 98.0% | O(n^2.5) per template |
| [$P+](https://depts.washington.edu/acelab/proj/dollar/chi-17.pdf) | Many | Ignored | Matters | 98.3%, against 95.9% for $P in the same test | About 3× faster than $P |
| [$Q](https://faculty.washington.edu/wobbrock/pubs/mobilehci-18.pdf) | Many | Ignored | Matters | Same as $P | 46× faster than $P on average, up to 142× |

The $1, $N and $P figures come from the $P paper: $1 on single strokes, the others on multiple. The test sets were small (16 gestures for $P and $Q), so they don't predict accuracy on many similar symbols.

- **Scale:** all ignore size. $1 stretches every drawing to a square, so it can't tell a circle from an oval and handles straight lines badly. $P, $P+ and $Q keep proportions *(code)*.
- **Rotation:** $P, $P+ and $Q have no rotation step *(code)*. The mods add turned copies of each template: ±12° and ±24° in Witch's Atelier, ±15° in Sealbook.
- **Best fit for multi-stroke symbols in any order:** $P, $P+ or $Q. $N grows costly with stroke count and can confuse "=" with "z". Witch's Atelier uses $P, Sealbook $P+, and WHA-Magic $P with $P+'s angles.

### Telling similar shapes apart

- $P can't tell clockwise from anticlockwise. $P+ adds how sharply the line turns at each point, but not which way.
- Witch's Atelier compares at 48 points, then compares its best three again at 72, because small dots and spiral ends blur. It then checks structure: closed loops, dots and crossings *([code](https://github.com/fimkov/witchsatelier/blob/main/src/main/java/com/fimkov/witchsatelier/glyph/recognize/SymbolRecognizer.java))*.
- Sealbook refuses weak matches (below 0.65) that beat the runner-up by less than 0.025, and [keeps the drawing editable](https://github.com/Andrinha/witch-sealbook/blob/main/docs/architecture.md).

### Rejecting scribbles

The recognisers always return their nearest template, so rejection has to be added. A [CHI 2022 paper](https://www.eecs.ucf.edu/~jjl/pubs/Taranta2022.pdf) calls it "relatively unexplored" and picks the cut-off from generated good and bad examples.

**Our quick test:** through the reference $P code and its 16 templates, 2,000 random scribbles scored 0.52 at the median, 0.77 at the 95th percentile and 1.00 at most. The worst 5% of heavily distorted templates scored 0.73 or less, so the ranges overlap. $P+ overlapped too: scribbles reached 0.26, and the worst 5% of distorted templates scored 0.09 or less. All of it was computer-generated, not drawn by people.

The mods combine a minimum score, a gap to the second-best match, and minimum size, complexity and closed-loop checks ([WHA-Magic's rules](https://github.com/Maxello1/wha-magic/blob/main/docs/recognition-rules.md)).

## Rings: closed, round and neat

**Fitting.** The Kåsa least-squares fit is the fastest, but is [biased towards small circles](https://arxiv.org/pdf/0907.0421) when only a short arc is drawn. Pratt, Taubin and geometric fits are progressively less biased. Witch's Atelier and WHA-Magic use Kåsa.

**Closure.** Two methods:

- **Angle bins** *([Witch's Atelier](https://github.com/fimkov/witchsatelier/blob/main/src/main/java/com/fimkov/witchsatelier/glyph/recognize/RingFinder.java))*: mark which angles around the centre have ink and measure the widest gap. Closed means no loose stroke ends and a gap of at most 1.6 ink widths or 12% of the radius (about 7°), whichever is larger. Under 55% coverage isn't a ring.
- **Flood fill** *([Simulator](https://github.com/ytnrvdf/wha-spell-simulator/blob/main/src/parser/topologicalFloodFill.js))*: fill from outside; the ring is closed if the fill can't get in.

**Roundness.**

- Witch's Atelier: 1 − (RMS distance from the fitted circle ÷ radius). Ring quality runs from 0 at 0.80 to full at 0.98.
- WHA-Magic: circularity, 4π × area ÷ perimeter². A rough circle gives about 0.989 and an octagon 0.958, so it also checks that the line runs at right angles to the radius. The limits relax for overlapping ends.
- Squares: Witch's Atelier looks for four evenly spaced bulges. Its author measured up to 0.08 for hand-drawn circles and 0.2 or more for squares.

**Neatness.** Witch's Atelier averages the symbols' match scores and counts unknown marks as zero. Low neatness adds up to 50% misfire chance, and each unknown mark 10% *(code)*.

## Griefing and server load

**Protection**

- Psi spells [bypassed land claims](https://github.com/VazkiiMods/Psi/issues/528): block breaking fired the event claim mods listen for, but placing blocks, water and lightning didn't.
- Ars Nouveau [fires a break event](https://github.com/baileyholl/Ars-Nouveau/blob/main/src/main/java/com/hollingsworth/arsnouveau/api/util/BlockUtil.java) as the caster, or as a fake player, before changing a block.
- Ink isn't a block, so Witch's Atelier sends a pretend place event [before drawing or erasing](https://github.com/fimkov/witchsatelier/blob/main/src/main/java/com/fimkov/witchsatelier/util/Claims.java). Spells of offline casters change no blocks.
- Hex Casting's teleport let players [steal items](https://github.com/FallingColors/HexMod/issues/110) by making victims drop them; that is now a config option. Servers can also ban single actions, which Psi owners [asked for](https://github.com/VazkiiMods/Psi/issues/301).

**Load**

- Unbounded numbers hurt: a huge push made [one tick take seconds](https://github.com/FallingColors/HexMod/issues/387), raycasts could [load distant chunks](https://github.com/FallingColors/HexMod/issues/240), and doubling lists [ran out of memory](https://github.com/FallingColors/HexMod/issues/407). A beam that hit a modded ship [froze the game](https://github.com/fimkov/witchsatelier/issues/9).
- Hex Casting now caps actions per tick, stack size and circle length.
- Witch's Atelier limits points per stroke (4,096) and per player per second (16,384), thins a glyph to 3,000 points, and reads glyphs off the main thread. Lasting combat glyphs work for 20 seconds, then rest for 40.
- WHA-Magic's client sends only coordinates and the server compiles the spell. Its point limit was once so strict that [slow circles were cut off](https://github.com/Maxello1/wha-magic/blob/main/CHANGELOG.md).
