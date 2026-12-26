# Forbidden magic

Hearts that work on what magic shouldn't touch. They're drawn and read like any [heart](spells.md), and work for anyone who can draw them. They always cost the caster something other than ink. The code is in `spell/Forbidden.java`.

| Heart | Works on | Cost |
| --- | --- | --- |
| Marrow | Living creatures and players, but not the undead or the caster | The caster's own health |

## Marrow

- **Heals** everything it reaches that is hurt, by up to 5 health at a power of 1. The caster loses exactly as much as the others gain, so two players can't heal each other for nothing.
- **With a Hush pointing at the heart** it wounds instead, for half the price: 5 health of theirs for 2.5 of the caster's.
- **It never kills its caster.** It stops at 1 health, and does nothing below that.
- Drawings on blocks and boots move a fifth as much each time, because a drawing casts twice a second.
- Armour and absorption don't pay for it. In creative mode it's free.
- Healing works on every player. Wounding goes by the same PvP and team rules as [other harm](spells.md#who-a-spell-may-touch).
- When the caster is offline or in another world, their drawings move no life.

## Finding it

**Scorched leaves** teach one forbidden heart each. They are in 20% of the chests in ancient cities, bastion treasure rooms, end cities and woodland mansions. Ordinary loose leaves never teach one. The [copybook](copybook.md) shows a forbidden heart only once it's found, without a question mark before that.

The [game rule](server-rules.md) `inkmagic:forbidden_magic` turns all of it off. The other hearts and marks in the spell still work, and the caster is told why nothing else happened.
