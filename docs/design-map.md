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

## Forbidden magic

**Decided:** three hearts work on what magic shouldn't touch. They are found only in dangerous places, always cost the caster something, and a game rule turns them off.

| Heart | Works on | Cost |
| --- | --- | --- |
| Marrow | Living bodies: heals, or harms if reversed | The caster's own health |
| Yore | The recent past: puts blocks back as they were | The caster's hunger, and it wears off |
| Threshold | Distance: joins two matching rings | Both rings burn away after use |

## Limits for servers

**Decided:** a cap on working spells for each player. Game rules turn off block changes and forbidden magic.
