# Pages

Drawing a spell on paper and casting it. What the spell does is in [spells](spells.md).

## Drawing

Hold a **pen** in one hand and a **page** in the other, and use either. The left button draws, the right button rubs out whole strokes, and **Undo** takes back the last one. The screen shows how much ink is left, bottles included, and the line stops when it runs out. The drawing is saved when the screen closes, unless you die with it open and drop the page.

- **Ring left open:** the page keeps the spell. Use it without the pen to finish the ring and cast where you look. The page is used up, and its drawing lights up in the air for a moment.
- **Ring closed:** the spell goes off as soon as the page is saved.
- **Several rings:** all of them go off together, or only the closed ones when the page is saved.
- **No heart that can be read:** the page isn't used up, and the game says so.
- **No ring:** the page keeps the ink and can be drawn on again. Using it says that there's no ring.

A drawn page shows its drawing in its tooltip, and so does a [charm](charms.md).

The client only sends the lines. The server checks the pen, the page and the ink, then reads the drawing off its main thread, one at a time for each player. If more arrive meanwhile, only the latest is read next.

## Ink and tools

| Item | Made from |
| --- | --- |
| Oak gall | Drops from oak leaves, 6% of the time |
| Bottle of gall ink | 2 oak galls, an amethyst shard and a glass bottle |
| Page (2) | 2 paper |
| Pen | A feather, a stick and a copper ingot |

A full pen draws 40 page widths of line, enough for about 6 spells. It refills by itself from bottles you carry and gives back the glass.

`tools/art/textures.py` draws the textures.
