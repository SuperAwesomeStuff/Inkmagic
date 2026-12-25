---
name: prism
description: Put the current build of the mod into a Prism Launcher instance on this PC, with a ready-made creative world, so the user can try a change in the real game. Use when the user wants to test, see or walk around something themselves, or after building something they'll want to look at.
---

# Try it in Prism

`tools/prism.py` builds the mod as it is now, uncommitted changes included, and puts it in an instance called **Inkmagic Dev**. The first run makes the instance. Later runs reuse it.

1. **Pick the world.**
   - A structure: `python -I tools/prism.py --structure minecraft:village_plains --seed 34` makes a world that starts beside the nearest one, facing it. Any structure ID works, vanilla's too. The whole structure is generated before the world is saved, so all of it comes from this build.
   - Anything else: `--world` makes a plain creative world.
   - Only the mod changed and they have a world already: no options. New structures and other world generation only show up in chunks nobody has visited, so those need a new world.
2. **Run it.** With a world it takes under a minute. It opens no game window. Done when it prints the world's name.
3. **Say what to do:** open "Inkmagic Dev", the world's name, what to look for, and useful commands. Cheats are on, the time is stuck at noon, and `/effect give @s night_vision infinite` helps underground.

Add `--launch` only when the user asks you to start the game: it takes over their screen.

If it says the game is still running, ask the user to close it. Never delete a world, even one this made: the user may have built in it.
