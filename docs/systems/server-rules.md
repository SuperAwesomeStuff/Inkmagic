# Server rules

Game rules that limit magic. Set them with `/gamerule`, or when creating a world. They are in `Rules.java`.

| Game rule | Default | What it does |
| --- | --- | --- |
| `inkmagic:spells_change_blocks` | `true` | Off, no spell places, breaks or changes a block. Creatures are still affected |
| `inkmagic:forbidden_magic` | `true` | Off, [forbidden hearts](forbidden.md) do nothing |
| `inkmagic:max_working_drawings` | `24` | How many [drawings on blocks](surfaces.md) can work at once for each player. Only loaded ones count |

When a player has too many drawings at work, the ones that started first go on. A new one stays dark and keeps its ink until there's room, and the player is told.

Spells also follow the protections that apply to their caster: see [what a spell may change](spells.md#what-a-spell-may-change) and [who it may touch](spells.md#who-a-spell-may-touch).
