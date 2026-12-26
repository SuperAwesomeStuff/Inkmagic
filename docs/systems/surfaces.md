# Drawing on blocks

A spell drawn on a wall, floor or ceiling works where it is, for as long as its ring is closed and its ink lasts. What the spell does is in [spells](spells.md). Words in *italics* are in the [glossary](../../GLOSSARY.md).

The code is in `mod/src/main/java/com/superawesomestuff/inkmagic/surface/`, and `BlockPen` and `InkworkRenderer` on the client.

## The pen on blocks

Hold the pen in the main hand, with no page in the other. The use button draws where you look and the attack button rubs out, so a held pen never breaks blocks. A block that opens or switches when used does that first. Sneak to draw on it. Two blocks of line cost as much ink as one page width.

Ink needs a whole side of a block with nothing solid against it. The line is sent in pieces while you draw, twice a second, so you can walk along it. A piece that crosses a hole, water or a block you may not change isn't drawn, and the game says so. Rubbing out and waxing also ask the event that claim mods listen for.

## Working

- Closing the ring sets the spell off. It acts twice a second, out of the surface, and its lines glow in the colour of the *heart*.
- Rubbing out part of the ring stops it, and drawing the part back starts it again.
- A closed ring can stay dark when its scribe already has [as many drawings at work](server-rules.md) as the world allows.
- **Redstone:** an open ring counts as closed while the block under the middle of its widest gap is powered.
- The ink lasts for 1 to 10 minutes of work, longer for a neater drawing. Tarry changes that. Every time it acts costs the same, so switching it on and off saves nothing. It fades as it wears, and waiting doesn't wear it. A [Threshold](forbidden.md#threshold) only waits, so it never wears. New ink makes up only for its own share, so mending a gap doesn't renew the drawing.
- **An empty ring** pops as soon as it's closed and takes the ink inside it along. Draw the ring last. A square or another rough shape doesn't count as an empty ring. If there is ink in the middle that can't be read as a heart, the ring does nothing and the game says so, so you can rub it out and try again.
- Whoever drew the last line is the caster, with their protections and PvP rules. While they are offline or in another dimension, the spell only moves and lights things: it changes no blocks and does no harm. It then moves other players only if PvP is on.
- A lattice or ice leaves the space right in front of its drawing free, and a spell doesn't dig up the wall it's on.
- Unlike a page in the hand, a spell on a block can hit its own caster.

## One drawing or two

Lines within 0.75 blocks of the box around a drawing belong to it. A line that comes near two drawings joins them into one, and so does a ring that grows around another drawing. Each ring in a drawing is a spell of its own, up to four, unless they're [joined or nested](reading.md#what-it-reads). A spell of joined rings comes out of the biggest one. A drawing holds as many lines as a [page](reading.md#limits) and reaches 7 blocks from where it was started. There can be 24 on one surface within 8 blocks.

## What takes ink away

Every second a drawing loses the ink on blocks that are gone or covered, and the ink under water. Rain washes it off bit by bit. Using a **honeycomb** on a drawing protects all of it from water, and lines added later too, unless they join it to one that isn't waxed.

## How it's kept

One entity holds all the ink of a drawing, saved with its symbol-set version. It reads the drawing off the server's main thread, at most two drawings at a time, in the order they changed. The server handles up to 3,000 dots a second from each player. Players near it are sent the lines when they come close and when the ink changes.
