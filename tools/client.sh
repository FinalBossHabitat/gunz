#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export PATH="$PWD/test-server/.java25/bin:$PATH"
mc=${1:-"$HOME/.minecraft"}
cp="$mc/versions/26.4.1/26.4.1.jar:$(find "$mc/libraries" -name '*.jar' -printf '%p:')"
mkdir -p build/client build/client-check dist
javac -proc:none -cp "$cp" -d build/client src/main/java/kr/gunz/Handling.java client/src/kr/gunz/client/*.java
echo "Premain-Class: kr.gunz.client.GunzClient" > build/client.mf
jar cfm dist/Gunz-FPS.jar build/client.mf -C build/client .
javac -proc:none -cp "dist/Gunz-FPS.jar:$cp" -d build/client-check client/Check.java
java -Xverify:all -javaagent:dist/Gunz-FPS.jar -cp "dist/Gunz-FPS.jar:build/client-check:$cp" kr.gunz.client.Check
