# Reading a drawing

How the mod turns ink into an *inkwork*. It's used by [pages](pages.md), [charms](charms.md), [drawing on blocks](surfaces.md) and the practice sheet in the [copybook](copybook.md). Words in *italics* are in the [glossary](../../GLOSSARY.md).

The code is in `mod/src/main/java/com/superawesomestuff/inkmagic/reading/`. It's plain Java that knows nothing about Minecraft, so it can be measured without starting the game.

## What it reads

- **Ring.** The biggest circle in the drawing, in any number of strokes. What is left outside it is read again, for up to four rings beside each other. A short stroke belongs to it only if both its ends touch other parts of the ring, so a mark near a gap can't close it. At least 60% of the circle has to be there. An empty ring also has to be rounder than a square, because Loam starts with one. It's closed if its widest gap is under about 7 degrees.
- **Joined rings.** A line that runs from one ring to another makes them one spell, with the hearts and marks of both and the strength of one ring with the area of both. Marks count for less if their ring is smaller than the biggest one. An empty ring joined to another adds only its area. The spell waits until all its rings are closed.
- **Nested rings.** A ring inside another, at least a quarter as wide, rounder than a square and with symbols of its own, adds them to the outer one's and waits for it to close. There can be up to four. They already work together, so a line between them is only a blot. Its marks point in or out from its own middle, and count for less the smaller it is.
- **Hearts and marks.** Strokes inside the ring are grouped into symbols. A symbol centred within 0.4 ring radii of the middle is read as a *heart*, and any other as a *mark*.
- **Direction.** Hearts are read at any rotation. A mark's direction is kept, and one that points at the heart is *reversed*.
- **Blots.** Strokes that aren't clearly one symbol: a plain line, cross or circle, or ink that is too far from every symbol, nearly as close to a second one, or too much or too little for its size. [Forbidden hearts](forbidden.md) have to be drawn more carefully than the others, so that no scribble or damaged symbol passes for one.
- **Neatness.** The average of the ring's roundness and the symbols' clarity. A *blot* counts as a symbol with no clarity.

The order and direction of strokes never matter. The symbols and their shapes are in `Symbol.java`.

## Limits

A drawing with more than 64 strokes or 6,000 dots isn't read. A full drawing takes about 30 ms and the worst one allowed under a second, so reading has to run off the server's main thread.

## How well it reads

`tools/reading/accuracy.sh` draws symbols badly with simulated wobble and prints how many are read correctly, how many become blots, how often a damaged symbol passes for another, and how often a scribble passes for a symbol. Run it after changing a symbol or a limit. It hasn't been checked against drawings made by people.
