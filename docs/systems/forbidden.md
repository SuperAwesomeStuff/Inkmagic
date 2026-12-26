# Forbidden magic

Hearts that work on what magic shouldn't touch. They're drawn and read like any [heart](spells.md), and work for anyone who can draw them. They always cost the caster something other than ink. The code is in `spell/Forbidden.java` and `echo/`.

| Heart | Works on | Cost |
| --- | --- | --- |
| Marrow | Living creatures and players, but not the undead or the caster | The caster's own health |
| Yore | Blocks that were lost | The caster's hunger, and what comes back wears off |

## Marrow

- **Heals** everything it reaches that is hurt, by up to 5 health at a power of 1. The caster loses exactly as much as the others gain, so two players can't heal each other for nothing.
- **With a Hush pointing at the heart** it wounds instead, for half the price: 5 health of theirs for 2.5 of the caster's. The price goes by what they really lose, so harm that armour stops costs nothing.
- **It never kills its caster.** It stops at 1 health, and does nothing below that. A creature that hits back still can.
- Drawings on blocks and boots move a fifth as much each time, because a drawing casts twice a second.
- Armour and absorption don't pay for it. In creative mode it's free.
- Healing works on every player. Wounding goes by the same PvP and team rules as [other harm](spells.md#who-a-spell-may-touch).
- When the caster is offline, in another world or a spectator, their drawings move no life.

## Yore

- **Brings back** the solid blocks that were lost where it reaches in the last day, whatever took them: a pickaxe, an explosion, fire or a piston. They come back as *echoes*.
- **An echo** has the shape and the looks of its block, see-through and the colour of old paper. It holds weight and can be broken at a touch. It drops nothing, can't be pushed, and doesn't count as the material it looks like.
- **Echoes wear off** after half as long as the same ink would work on a block, so between about 1 and 5 minutes. Tarry changes that. They flicker for 3 seconds first. Another casting in that time renews them, so a drawing that keeps working holds a bridge up.
- **A real block goes straight into its own echo**, so a wall can be built again along its ghost.
- Each echo costs a little hunger, about 5 for each point of food or saturation. With nothing left to go hungry with, no more come. In creative mode it's free.
- Echoes only appear in air, fire and flowing water or lava, and never inside a creature or over a [drawing](surfaces.md). They follow the rules for [changing blocks](spells.md#what-a-spell-may-change).
- Blocks that held something, such as chests, don't come back, and neither do the heads of pistons. The world remembers the latest 20,000 losses in each dimension, and forgets them when it's closed.

## Finding it

**Scorched leaves** teach one forbidden heart each. They are in 20% of the chests in ancient cities, bastion treasure rooms, end cities and woodland mansions. Ordinary loose leaves never teach one. The [copybook](copybook.md) shows a forbidden heart only once it's found, without a question mark before that.

The [game rule](server-rules.md) `inkmagic:forbidden_magic` turns all of it off. A page, charm or drawing with nothing but forbidden hearts then does nothing and loses no ink, and scorched leaves can't be read. In a mix, the other hearts still work. The player is told why, and the forbidden heart in it teaches them nothing.
