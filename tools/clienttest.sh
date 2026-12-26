#!/usr/bin/env bash
# Run the client game tests on another machine over ssh, so no game window opens on this one.
#
#   tools/clienttest.sh                    every test
#   tools/clienttest.sh ServerPlayClientTest    only the tests you name. Each argument gets a game of its own, side by side;
#                                          join tests with commas to share one
#   BESIDE=<other mod.jar> tools/clienttest.sh ...    with another mod in the same game. A name picks its tests too
#
# Copies mod/ as it is now, uncommitted changes included, runs the client game tests there in a container with a virtual
# display, and copies screenshots and logs back to mod/build/clientgametest. Fails if any test fails.
# The tests run as fast as the machine can, not in real time: see mod/src/fasttest.
#
# Set the machine once per clone. It needs Docker and rsync, and your ssh key on it:
#   git config inkmagic.testHost <user@host>
# There is no default, and nothing on GitHub can start a run. Without a host, run ./gradlew runClientGametest in mod/.
set -euo pipefail

REPO="$(cd "$(dirname "$0")/.." && pwd)"
HOST="$(git -C "$REPO" config inkmagic.testHost || true)"
if [ -z "$HOST" ]; then
	sed -n '2,14p' "$0" | sed 's/^# \{0,1\}//' >&2
	exit 2
fi

RUN="$(date +%Y%m%d-%H%M%S)-$$"
CACHE=.cache/inkmagic-clienttest   # relative to the remote home folder

# Each line is one game and the tests it runs. One more game runs every test not named here, new ones included.
# Starting a game costs about 25 s of processor time, so another game only helps while one takes much longer than the
# rest. First try moving tests around.
GROUPS_OF_TESTS=(
	SingleplayerPlayClientTest
)

# Each game is "only:<tests>" or "except:<tests>".
if [ "$#" -gt 0 ]; then
	GAMES=("${@/#/only:}")
else
	GAMES=("${GROUPS_OF_TESTS[@]/#/only:}" "except:$(IFS=,; echo "${GROUPS_OF_TESTS[*]}")")
fi

REMOTE_SCRIPT="$(cat <<'REMOTE'
set -euo pipefail
base="$HOME/$1"
id="$2"
shift 2
out="$base/runs/$id"
mkdir -p "$out" "$base/gradle" "$base/work/mod"
find "$base/runs" -mindepth 1 -maxdepth 1 -mmin +1440 -exec rm -rf {} +
mkdir "$out/new"
tar -xf - -C "$out/new"

docker build -q -t inkmagic-clienttest - >/dev/null <<'DOCKERFILE'
FROM eclipse-temurin:25-jdk
RUN apt-get update && apt-get install -y --no-install-recommends \
	xvfb xauth libgl1 libglx-mesa0 libgl1-mesa-dri libegl1 \
	libxcursor1 libxi6 libxrandr2 libxss1 libxfixes3 libxkbcommon0 \
	&& rm -rf /var/lib/apt/lists/*
DOCKERFILE

# One run at a time: runs share the work folder and the Gradle home, and Gradle's locks don't work between containers.
# The lock is SuperAwesomeCraft's: its client tests use the same machine and the same cores, and both at once could run it
# out of memory. The machine also hosts game servers.
mkdir -p "$HOME/.cache/sac-clienttest"
exec 9>"$HOME/.cache/sac-clienttest/lock"
flock -n 9 || { echo "Waiting for another client test run to finish..."; flock 9; }
# With the lock held, any container still running was left behind by a run that lost its connection.
docker ps -aq --filter name=^inkmagic-clienttest- | xargs -r docker rm -f >/dev/null

# The work folder keeps the compiled classes, so Gradle only builds what changed.
rsync -a --checksum --delete --exclude /build --exclude /.gradle "$out/new/mod/" "$base/work/mod/"
rm -rf "$out/new" "$base/work/mod/build/clientgametest"

# Builds once, then starts the games, side by side in one container. They share cores 2-7, which leaves
# two for the game servers.
# The game asks for an sRGB window, which Xvfb doesn't offer; SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER=skip drops the request.
code=0
docker run --rm -i --init --name "inkmagic-clienttest-$id" \
	--user "$(id -u):$(id -g)" --cap-drop ALL --security-opt no-new-privileges \
	--cpuset-cpus 2-7 --cpu-shares 256 --memory 14g \
	-e HOME=/tmp -e GRADLE_USER_HOME=/gradle -e ALSOFT_DRIVERS=null -e DISPLAY=:99 \
	-e SDL_OPENGL_FORCE_SRGB_FRAMEBUFFER=skip \
	-v "$base/gradle:/gradle" -v "$base/work/mod:/mod" -w /mod \
	inkmagic-clienttest timeout -k 10 15m bash -s "$@" <<'CONTAINER' || code=$?
set -euo pipefail
sh ./gradlew --no-daemon -q --console=plain writeClientGametestCommand </dev/null >/tmp/build.log 2>&1 || { cat /tmp/build.log; echo "The build FAILED."; exit 1; }
echo "Built in ${SECONDS}s."
Xvfb "$DISPLAY" -screen 0 1920x1080x24 -nolisten tcp >/dev/null 2>&1 &

# Compiling less and a simple garbage collector save about 15% of the processor time in games this short.
java_options=(-XX:TieredStopAtLevel=1 -XX:+UseParallelGC -Xms2g -Xmx2g -Xmn1400m -XX:-CreateCoredumpOnCrash)

# run_game <name> only|except <tests>. If a game gets stuck, SIGQUIT makes Java log where, and then it's killed.
run_game() {
	local dir="build/clientgametest/$1" start=$SECONDS code=0
	mkdir -p "$dir"
	if [ -d /mod/beside ]; then cp -r /mod/beside "$dir/mods"; fi
	echo "eula=true" > "$dir/eula.txt"
	# Its own temporary folder: games unpack native libraries there, and Java crashes on one that's still being written.
	mkdir "/tmp/$1"
	(cd "$dir" && exec timeout -s QUIT -k 10 8m java "${java_options[@]}" "-Djava.io.tmpdir=/tmp/$1" "-Dinkmagic.fasttest.$2=$3" @/mod/build/clientgametest.args) >"$dir/output.log" 2>&1 </dev/null || code=$?
	if [ "$code" -eq 0 ]; then
		echo "$1 passed in $((SECONDS - start))s: $2 $3"
		return
	fi
	echo "$1 FAILED (exit $code) in $((SECONDS - start))s: $2 $3. From logs/$1/output.log:"
	{ grep -A 12 "Client gametests failed\|exception thrown!\|^\"\(Test\|Render\|Server\) thread\"" "$dir/output.log" || tail -n 30 "$dir/output.log"; } | cut -c1-300 | head -n 40 | sed 's/^/    /' || true
	# A failed test never crashes Java itself, but bad memory in the test machine can.
	if compgen -G "$dir/hs_err_pid*.log" >/dev/null; then
		echo "Java itself crashed in $1 (logs/$1/hs_err_pid*.log). This may be the test machine's hardware:" \
			"run it again, and only look for a bug in the mod if it crashes in the same place."
	fi
	return "$code"
}

games=()
number=0
for tests in "$@"; do
	number=$((number + 1))
	run_game "game$number" "${tests%%:*}" "${tests#*:}" &
	games+=($!)
done
code=0
for game in "${games[@]}"; do wait "$game" || code=1; done
# Not the game's own code: a crashed game's is 255, which ssh uses for a lost connection.
exit "$code"
CONTAINER

mkdir -p "$out/screenshots" "$out/logs"
for dir in "$base"/work/mod/build/clientgametest/*/; do
	[ -d "$dir" ] || continue   # the build failed
	name="$(basename "$dir")"
	mkdir -p "$out/logs/$name"
	cp -p "$dir"screenshots/* "$out/screenshots/" 2>/dev/null || true
	cp -pr "$dir"output.log "$dir"crash-reports "$dir"hs_err_pid*.log "$out/logs/$name/" 2>/dev/null || true
done
[ "$code" -ne 0 ] || touch "$out/passed"
exit "$code"
REMOTE
)"

OUT="$REPO/mod/build/clientgametest"
rm -rf "$OUT/screenshots" "$OUT/logs" "$OUT/passed"
mkdir -p "$OUT"

# Travels with mod/, like everything else that isn't ignored.
if [ -n "${BESIDE:-}" ]; then
	trap 'rm -rf "$REPO/mod/beside"' EXIT
	mkdir -p "$REPO/mod/beside"
	cp "$BESIDE" "$REPO/mod/beside/"
	if [ -z "$(git -C "$REPO" ls-files --others --exclude-standard mod/beside)" ]; then
		echo "Git ignores $BESIDE, so it wouldn't be sent." >&2
		exit 1
	fi
fi

echo "Running the client game tests on the test host (run $RUN)"
code=0
(
	cd "$REPO"
	git ls-files -z --cached --others --exclude-standard mod \
		| while IFS= read -r -d '' file; do [ ! -f "$file" ] || printf '%s\0' "$file"; done \
		| tar --null -T - -cf -
	rm -rf mod/beside   # Sent. A commit or another run mustn't pick it up.
) | ssh -o BatchMode=yes "$HOST" "bash -c $(printf '%q' "$REMOTE_SCRIPT") clienttest $CACHE $RUN ${GAMES[*]}" || code=$?
if [ "$code" -eq 255 ]; then echo "Couldn't reach the test host, or lost the connection." >&2; exit 255; fi

ssh -n -o BatchMode=yes "$HOST" "tar -cf - -C ~/$CACHE/runs/$RUN ." | tar -xf - -C "$OUT" || echo "No results to copy back." >&2
ssh -n -o BatchMode=yes "$HOST" "rm -rf ~/$CACHE/runs/$RUN"

# An ssh that gets killed can exit with 0, so only the test host's own word counts.
if [ "$code" -eq 0 ] && [ ! -f "$OUT/passed" ]; then code=1; fi
if [ "$code" -eq 0 ]; then echo "Client game tests passed."; else echo "Client game tests FAILED (exit $code)." >&2; fi
echo "Screenshots and logs: mod/build/clientgametest"
exit "$code"
