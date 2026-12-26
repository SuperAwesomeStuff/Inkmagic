# Server rules

Game rules that limit magic. Set them with `/gamerule`, or when creating a world. They are in `Rules.java`.

| Game rule | Default | What it does |
| --- | --- | --- |
| `inkmagic:spells_change_blocks` | `true` | Off, no spell places, breaks or changes a block. Creatures are still affected |
| `inkmagic:forbidden_magic` | `true` | Off, [forbidden hearts](forbidden.md) do nothing |
| `inkmagic:max_working_drawings` | `24` | How many [drawings on blocks](surfaces.md) can work at once for each player. Only the ones close enough to a player to run count |

When a player has too many drawings at work, the ones that started first go on. The others stay dark, keep their ink and take over in the order they were closed. The player is told.

Spells also follow the protections that apply to their caster: see [what a spell may change](spells.md#what-a-spell-may-change) and [who it may touch](spells.md#who-a-spell-may-touch).
