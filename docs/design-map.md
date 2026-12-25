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

- An *inkwork* is a *ring*, a *heart* in its middle and *marks* around the heart. Closing the ring casts it. Anything else is only ink.
- Strokes can be drawn in any order and direction. The server reads them; the client only sends points.
- The heart is read at any rotation, because a drawing on the floor has no top. A mark is read relative to the heart, so it can point out, in or sideways.
- A mark pointing in is *reversed* and does the opposite.
- A shape that isn't clearly one symbol is a *blot*. Blots make a spell less steady but never stop it.
- Every drawing stores the version of the symbol set it was read with, so changing a symbol later doesn't change old drawings.

| What you draw | What it changes |
| --- | --- |
| Ring size | Strength, with less gain the bigger it gets |
| Heart size in the ring | Strength, by up to a quarter either way |
| Roundness of the ring and clarity of the symbols | *Neatness*: how long the spell lasts and how steady it is |
| Number and length of a mark | How much of that mark's meaning the spell has |
| Marks heavier on one side | The spell leans that way |

## Symbols

**Decided:**

| Heart | Substance |
| --- | --- |
| Ember | Fire and heat |
| Tide | Water |
| Loam | Earth and stone |
| Gale | Moving air |
| Glow | Light |
| Rime | Ice and cold |
| Verdure | Plants |
| Volt | Lightning |

| Mark | Meaning | Reversed |
| --- | --- | --- |
| Lance | A narrow beam out of the ring | Draws in along the beam |
| Bloom | Spreads in every direction | A hollow shell around the ring |
| Knot | Pulls together and hardens | Pushes apart and breaks |
| Vane | Turns the spell the way it points | Turns it back |
| Loft | Lifts what it touches | Presses it down |
| Tarry | Lasts longer, more gently | Over at once, and stronger |
| Hush | Softens: no harm, no damage to blocks | Sharpens |
| Lattice | Lays the substance down as a solid shape | Takes such a shape apart |

Two or more hearts in one ring mix. What a mix does follows from its substances, such as ember and tide making steam.

## Casting

**Decided:**

- **On a page.** Leave a gap to keep the spell ready. Using the page in the world finishes the ring and casts it where you look. The page is used up.
- **On blocks.** The spell comes out of the surface and keeps working until its ink wears out. Rubbing out any part of the ring stops it, and drawing the part back starts it again.
- **An empty ring** pops: a harmless push that wipes the ink.
- **Joined rings.** A line between two rings makes them work as one spell with both strengths. A ring inside another waits for the outer one, and the marks between them act on it.
- **Redstone.** An open ring counts as closed while the block under its gap is powered.

## Ink and tools

**Decided:**

- Ink is made from oak galls, which drop from oak leaves, with amethyst and water. Real ink was made from galls, and amethyst already hums with something in vanilla.
- **Pen** for pages and blocks, **chalk** for blocks only (cheap, rough, rubs off when walked on), **scribing iron** for lines that rain can't wash away.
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
