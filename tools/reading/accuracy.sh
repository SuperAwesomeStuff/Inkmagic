#!/usr/bin/env bash
# Measure how well the mod reads badly drawn symbols. The reader is plain Java, so this needs no game. Takes under a minute.
# "accuracy.sh drawings" measures only whole drawings.
set -euo pipefail
cd "$(dirname "$0")/../.."
out=mod/build/reading
mkdir -p "$out"
javac --release 25 -d "$out" mod/src/main/java/com/superawesomestuff/inkmagic/reading/*.java tools/reading/Accuracy.java
java -cp "$out" Accuracy "$@"
