## Issues

Issues and specs are GitHub Issues; use the `gh` CLI. Triage labels: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`.

## Docs

Each fact has one home. Link to it instead of repeating it.

| Read | For |
| --- | --- |
| `docs/vision.md` | The goal, the players and the rules every design keeps |
| `docs/systems/README.md` | What's built, one page per system |
| `docs/design-map.md` | What isn't built: Decided, Leaning, Idea, On hold, Open |
| `docs/dropped.md` | What we rejected and why |
| `docs/research/` | How Witch Hat Atelier, other games, mods and vanilla do things. Facts, not our design |
| `GLOSSARY.md` | Words with a specific meaning here |

Before working on a system, read its page or design map section, and check `docs/dropped.md` before proposing something. If your work contradicts a decision, point it out instead of quietly overriding it. Use the glossary's terms, and say so if one you need is missing.

When a design changes:

- **Something is built:** describe it in its page under `docs/systems/` and delete it from the design map.
- **Something is dropped:** delete it everywhere and add a line to `docs/dropped.md` saying why.
- **Something is new:** it goes in the design map as an **Idea**. Only the user promotes an Idea, so don't treat one as a decision or build on it.
- **Pages describe the present.** No version history, no "changed in 0.x", no lists of what got built when. Git has that.
- Run `python -I tools/docs/check_links.py`. It checks links between docs and the doc paths in code comments.

## Build and test

The mod is in `mod/`. `cd mod && ./gradlew runGametest` runs the automated in-game tests; `README.md` lists the other commands. A new test class has to be listed in `mod/src/main/resources/fabric.mod.json`, or it never runs.

The client game tests (`runClientGametest`) open a real game window that takes over the screen. If `git config inkmagic.testHost` prints a host, run them with `tools/clienttest.sh` instead, which runs them on that machine and copies the screenshots back; start it in the background. Nothing compares the screenshots, so a test for something we draw has to look for its colours with `Pixels`. If it prints nothing, ask before running them locally. Never add a self-hosted GitHub runner: the repo is public, and pull requests could run code on it.

## Skills

- `design-lens`: game design work (see Design principles below).
- `full-send`: takes a change to `master` unattended: PR, reviewer agent, merge. Only when the user says "full send".
- `release`: publishes a GitHub release. Only the user can start it, with `/release`.
- `prism`: puts the current build and a test world into a Prism Launcher instance on this PC, for the user to try.
- `pstack:*`: engineering workflows from the pstack plugin, turned on for this repo in `.claude/settings.json`. If they are listed, use them for code. Changes to game design or to design docs alone go through `design-lens`, not `pstack:poteto-mode`. pstack skills may start the subagents they call for; in T3 Code, start them with `run_in_background: false`, several in one message to run them in parallel.

That file also hides user-level skills that don't belong here. Leave them off.

## Research

When the user mentions a mod, game, plugin or design concept you don't know the specifics of, spawn a research subagent instead of guessing. The same goes for how magic works in Witch Hat Atelier. It should check primary sources (the manga or anime itself, mod pages, source code, official wikis), write its findings to `docs/research/<topic>.md`, and cite URLs. Mark anything it couldn't verify. Keep a note under about 1,400 words, and leave our own design out of it. Read the existing notes before starting design work on a related topic.

## Credits

`CREDITS.md` lists every project whose code, data or ideas the mod uses. When a design borrows an idea from a mod, game or story, or code adapts one, add it in the same change. The first time code or data is adapted from another project, also start `mod/src/main/resources/credits.txt`, which ships in the jar and lists those projects with their licences.

## Design principles

When designing or critiquing a mechanic, spell or system, fixing a design problem, or reading playtest results, run it through the lenses in the `design-lens` skill (`.claude/skills/design-lens/SKILL.md`). The principles behind them are in `docs/research/game-design-101.md`.
