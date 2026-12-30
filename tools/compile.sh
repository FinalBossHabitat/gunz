#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export PATH="$PWD/test-server/.java25/bin:$PATH"
libs=${1:-test-server/libraries}
cp=$(find "$libs" -name '*.jar' -printf '%p:')
mkdir -p build/local dist/plugins
javac -proc:none -encoding UTF-8 -cp "$cp" -d build/local src/main/java/kr/gunz/*.java
javac -proc:none -cp "build/local:$cp" -d build/test src/test/java/kr/gunz/*.java
java -cp "build/local:build/test:$cp" kr.gunz.RulesTest
java -cp "build/local:build/test:$cp" kr.gunz.CombatTest
if [ -f dist/Gunz-Resources.zip ] && [ -f dist/world/datapacks/Gunz.zip ]; then java -cp "build/local:build/test:$cp" kr.gunz.KitPackTest; fi
if [ -f dist/Gunz-Resources.zip ]; then
    args=()
    if [ -f test-server/versions/26.4.1/paper-26.4.1.jar ]; then args=(paper); fi
    java -cp "build/local:build/test:test-server/versions/26.4.1/*:$cp" kr.gunz.ScopeTest "${args[@]}"
fi
jar cf dist/plugins/Gunz.jar -C build/local . -C src/main/resources .
