# Spells

What a drawn spell does. How ink becomes a ring, a heart and marks is in [reading a drawing](reading.md), and how to cast one is in [pages](pages.md). Words in *italics* are in the [glossary](../../GLOSSARY.md).

The code is in `mod/src/main/java/com/superawesomestuff/inkmagic/spell/`. `Spell` is worked out from the drawing alone, so the same drawing is always the same spell.

## Hearts

A *heart* sets what the magic does to whatever it reaches. Two or more hearts in one ring each do their part, harm included.

| Heart | Creatures | Blocks |
| --- | --- | --- |
| Ember | Burns, thaws | Lights fires, melts ice and snow, dries mud and sponges, bakes clay and packed mud |
| Tide | Puts out, pushes | Puts out fire, wets farmland, hardens lava, softens packed mud, makes or drains water with a Lattice |
| Loam | Hurts, slows | Breaks blocks with a reversed Knot |
| Gale | Pushes hard, stops a fall from hurting | Blows out fire |
| Glow | Outlines | Leaves light with a Lattice |
| Rime | Freezes, puts out | Freezes water, puts out fire |
| Verdure | Nothing | Grows plants |
| Volt | Hurts most | Melts sand into glass |

Other hearts exist, and are [forbidden](forbidden.md).

## Marks

They shape every heart but a [Threshold](forbidden.md#threshold), which reads them as an address.

| Mark | Effect | *Reversed* |
| --- | --- | --- |
| Lance | A beam, up to 32 blocks | The beam pulls |
| Bloom | A wider reach that pushes outwards | Only the shell of that reach |
| Knot | A smaller reach that pulls together | A bigger reach that pushes apart |
| Vane | Aims the spell the way it points | The same, since it already points |
| Loft | Lifts | Presses down |
| Tarry | Twice as long, 15% weaker | Half as long, stronger |
| Hush | No harm, slowing, fire or breaking, and half the push | Up to a quarter more harm for each |
| Lattice | Fills the reach with a solid: packed mud, packed ice, moss or light | Breaks that solid |

A lattice of Tide alone, or with hearts that have no solid, fills holes with water. The walls and floor have to be whole blocks, with nothing else in the hole, and all of it has to be within the spell's reach. Where the water would run out there is none, and none where it evaporates or would cover a drawing. Reversed, it drains water.

A lattice is built by the first heart in the table above that has a solid. The other hearts in the spell then work on it as they would on a block in the world: ember bakes packed mud into terracotta, and tide softens it into mud.

Several of the same mark add up, to at most six.

## Strength, steadiness and lean

- **Power** grows with the square root of the ring's radius, so each step up in size gains less. The heart's size changes it by up to a quarter. It's capped at 6, and a ring that fills a page has about 1.
- **Steadiness** comes from *neatness*, less a tenth for each *blot*. An unsteady spell veers off by up to about 35 degrees.
- **Lean.** Marks heavier on one side turn the spell that way.
- **An empty ring** pops: a harmless push.

## Pushes

Pushes add up, to at most 3 blocks a tick, unless something was already faster. A push up first stops a fall. Only a player's own game knows their speed, so the server sends it the push to add. A push up also restarts the server's count of how long a player has been flying, or it would kick them.

## What a spell may change

Every block change goes through `BlockChanges`. It needs a caster, and refuses blocks that the caster couldn't change by hand, unbreakable blocks and blocks with contents. It asks through the event that claim mods listen for before a block breaks. It doesn't report blocks as broken afterwards, because other mods would answer with what the player's tool does. One casting looks at up to 4,000 blocks and tries to change up to 48, nearest first. Water fills from the bottom up instead, closed spaces under a hole included.

## Who a spell may touch

Spells skip players that the caster couldn't hit by hand, because of the PvP setting or teams. They also skip armour stands and anything that hangs on a block, such as item frames and paintings. Harm counts as the caster's.
