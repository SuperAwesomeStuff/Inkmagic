# Inkmagic

A magic mod for Minecraft Java Edition, inspired by the manga and anime Witch Hat Atelier.

**Status:** designed, and being built. You can draw spells on pages and on blocks, and fix pages to boots, tools, weapons and shields. A copybook teaches the symbols. Forbidden magic is hidden in the world for those who look.

## Documentation

- [Vision](docs/vision.md): the goal, the players and the design rules.
- [Systems](docs/systems/README.md): every system that's built.
- [Design map](docs/design-map.md): what isn't built yet, decided or not.
- [Dropped designs](docs/dropped.md): what we rejected and why.
- [Research](docs/research/): how other games, mods and stories do things.
- [Glossary](GLOSSARY.md): words with a specific meaning here.
- [Credits](CREDITS.md): the work this builds on.

## Building

The mod lives in [`mod/`](mod/). It targets Minecraft 26.4.1 with Fabric and needs JDK 25 installed (Gradle finds it automatically).

```sh
cd mod
./gradlew build         # mod jar in mod/build/libs/
./gradlew runGametest   # automated in-game tests, headless
./gradlew runClientGametest  # client tests: opens the game and drives it
./gradlew runClient     # play it in a dev client
./gradlew runServer     # dev server in mod/run/
./gradlew modpack       # mod/build/modpack/Inkmagic-<version>.mrpack
```

`tools/reading/accuracy.sh` measures how well badly drawn symbols are read, without starting the game.

### Client tests on another machine

`tools/clienttest.sh` runs the client tests on another machine over ssh, so no game window opens on yours. It includes uncommitted changes and copies the screenshots and logs back to `mod/build/clientgametest/`. The machine needs Docker, rsync, at least 8 cores, 16 GB of memory and your ssh key. It waits if SuperAwesomeCraft's client tests are running on the same machine.

```sh
git config inkmagic.testHost <user@host>   # once per clone; stays on your machine
tools/clienttest.sh                         # every test
tools/clienttest.sh ServerPlayClientTest    # only the tests you name
BESIDE=<other mod.jar> tools/clienttest.sh SingleplayerPlayClientTest,ServerPlayClientTest    # with another mod in the same game
```

The client tests run as fast as the machine allows instead of in real time, and the game window stays blank. The code for that is in `mod/src/fasttest/`, which only `runClientGametest` loads.

## Installing the modpack (Prism Launcher)

1. Get the `.mrpack` file.
2. In Prism, click **Add Instance**, choose **Import**, and pick the file.
3. Launch the new instance. Prism downloads Minecraft, Fabric and Fabric API itself.

For a new version, import the new file as a fresh instance and copy any worlds or settings across.

## Trying a change in the real game

`tools/prism.py` puts the mod as it is now, uncommitted changes included, into a Prism instance called **Inkmagic Dev**. It can also make a creative world for it. Needs Python and Prism Launcher.

```sh
python -I tools/prism.py                       # update the mod in the instance
python -I tools/prism.py --world               # and add a new creative world
python -I tools/prism.py --structure minecraft:village_plains --seed 34   # a world that starts beside one
```

Add `--launch` to start the game too. Set `INKMAGIC_PRISM_DATA` or `INKMAGIC_PRISM` if Prism's data folder or program is somewhere unusual.

## Dev server

`tools/devserver.sh` manages the dev server on ServerPC over ssh. It runs in a `screen` session named `inkmagic` on port 25569.

```sh
tools/devserver.sh setup      # once: installs Fabric in ~/Servers/Inkmagic-dev
tools/devserver.sh deploy     # build, upload the mod, restart
tools/devserver.sh status     # also: start, stop, restart, console, log
```

Override the defaults with `INKMAGIC_SERVER_HOST`, `INKMAGIC_SERVER_DIR`, `INKMAGIC_SERVER_PORT` and `INKMAGIC_SERVER_MEMORY`.
