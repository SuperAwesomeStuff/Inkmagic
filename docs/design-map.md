# Design map

Everything we haven't built yet. Built systems are in [systems/](systems/README.md), the rules are in the [vision](vision.md), and rejected designs are in [dropped.md](dropped.md).

- **Decided:** agreed, waiting to be built.
- **Leaning:** the current direction, open to pushback.
- **Idea:** not a commitment. New ideas start here. Only the user promotes one. Don't build on an Idea.
- **On hold:** waiting for a playtest to show it's needed.
- **Open:** a question nobody has answered.

The user handed design decisions for the first complete version to the agent building it, so the entries below are Decided. Words in *italics* are in the [glossary](../GLOSSARY.md).

## Reading a drawing

**Decided:**

How a drawing is read is [built](systems/reading.md).

- Every drawing stores the version of the symbol set it was read with, so changing a symbol later doesn't change old drawings. The version is stored, but nothing uses it yet.

## Symbols

The eight hearts and eight marks are [built](systems/spells.md).

**Decided:** a mix of hearts also does what its substances do to each other, such as ember and tide making steam. Now each heart only does its own part.

## Casting

**Decided:**

- **On blocks.** The spell comes out of the surface and keeps working until its ink wears out. Rubbing out any part of the ring stops it, and drawing the part back starts it again.
- **Joined rings.** A line between two rings makes them work as one spell with both strengths. A ring inside another waits for the outer one, and the marks between them act on it.
- **Redstone.** An open ring counts as closed while the block under its gap is powered.

## Ink and tools

**Decided:**

- The [pen](systems/pages.md) also draws on blocks. **Chalk** is for blocks only (cheap, rough, rubs off when walked on), and the **scribing iron** is for lines that rain can't wash away.
- Rain and flowing water wash ink off blocks. Honeycomb protects it.

## Charms

**Decided:** a page fixed to an item makes a *charm*. Its spell runs when the item does its usual job: boots when you jump in mid-air, a tool when it breaks a block, a shield when it blocks. The ink on a charm wears out and can be redrawn.

## Learning

**Decided:**

- The *copybook* explains each symbol you've found and shows a faint one to trace. It fills in when you find a loose leaf, or when you draw a symbol by yourself.
- Practice sheets never cast. They score the ring and each symbol and say what to improve.
- Five trials, as advancements, each set a goal and leave the method open. They reward copybook leaves and tools, never strength.

## Forbidden magic

**Decided:** three hearts work on what magic shouldn't touch. They are found only in dangerous places, always cost the caster something, and a game rule turns them off.

| Heart | Works on | Cost |
| --- | --- | --- |
| Marrow | Living bodies: heals, or harms if reversed | The caster's own health |
| Yore | The recent past: puts blocks back as they were | The caster's hunger, and it wears off |
| Threshold | Distance: joins two matching rings | Both rings burn away after use |

## Limits for servers

**Decided:** caps on points per drawing, drawings per area, range, blocks changed per tick and working spells per player. Every block change checks spawn protection and fires the event that claim mods listen for. Game rules turn off block changes and forbidden magic.
