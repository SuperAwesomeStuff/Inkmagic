#!/usr/bin/env bash
# Measure how well the mod reads badly drawn symbols. The reader is plain Java, so this needs no game. Takes under a minute.
# "accuracy.sh drawings" measures only whole drawings.
set -euo pipefail
cd "$(dirname "$0")/../.."
out=mod/build/reading
# The mod needs JDK 25, which may not be the one on the PATH.
for jdk in "${JAVA_HOME:-}" /c/Program\ Files/*/jdk-25* /usr/lib/jvm/*25*; do
	if [ -x "$jdk/bin/javac" ] && "$jdk/bin/javac" -version 2>&1 | grep -q " 25"; then
		PATH="$jdk/bin:$PATH"
		break
	fi
done
mkdir -p "$out"
javac --release 25 -d "$out" mod/src/main/java/com/superawesomestuff/inkmagic/reading/*.java tools/reading/Accuracy.java
java -cp "$out" Accuracy "$@"
