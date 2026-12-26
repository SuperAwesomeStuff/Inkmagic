# Charms

A *charm* is an item with a drawn page fixed to it. The page keeps its ring open, and the item closes it for a moment each time it does its job. What the spell does is in [spells](spells.md), and how to draw a page is in [pages](pages.md). Words in *italics* are in the [glossary](../../GLOSSARY.md).

Craft the item, a drawn page and a piece of string together. A new page replaces the old one and its wear.

| Item | Casts when | Where the spell goes |
| --- | --- | --- |
| Boots | You jump in mid-air, and again and again while you hold the button | Up from your feet. The top of the page points ahead |
| Pickaxe, axe, shovel, hoe | You break a block with it | Where the block was, the way you look |
| Sword, axe, spear, mace, trident | You hit a creature with it, killing blows included | At the creature, the way you look |
| Shield | It stops a blow | Out from the shield, the way you look |

The tags `inkmagic:charm/jump`, `charm/break`, `charm/hit` and `charm/block` list the items, so a data pack or another mod can add its own.

- **Several rings:** all of them go off together, open or not.
- **Your own spell** passes you by, unless it has a Bloom or a Loft. On boots it always moves you.
- **To see it work:** the drawing lights up where its spell comes out, under the boots for a jump.
- **Pause:** an item does this at most every 5 ticks. A tool from another mod that breaks many blocks at once casts once, at the block you mined.
- **Harm adds to the blow.** The pause after a hit doesn't protect the creature from the spell of that same hit.
- **When:** spells go off at the end of the tick, after the blow or the mining is over.
- **Only the item's own work counts.** Blocks and creatures that the spell itself breaks or hits don't set it off again.

## Wear

Each use costs as much ink as 5 seconds of the same drawing [on a block](surfaces.md), so a Tarry makes a charm last longer. The tooltip shows how much ink is left. When it runs out, the plain item stays. In creative mode it doesn't wear.

A drawing with no ring or no readable heart does nothing and costs nothing, and the game says so.
