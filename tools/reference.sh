#!/usr/bin/env bash
# Isolated, disposable reference server. No mounts of the development or original world.
set -euo pipefail
cd "$(dirname "$0")/.."
src=../Asset/TDM/TDM-master
runtime=${GUNZ_REFERENCE_JAVA:-"$PWD/test-server/.java25"}
test -x "$runtime/bin/java"
grep -q '^eula=true' "$src/eula.txt"
ref=$(mktemp -d /tmp/gunz-reference.XXXXXXXX)
printf 'Reference folder %s\n' "$ref"
mkdir -p "$ref"/{playzone,plugins/{bStats,WeaponMechanics,TreasureChest}}
cp -r "$src"/{paper-1.20.2-297.jar,eula.txt,versions,cache,libraries} "$ref/"
cp -r "$src"/playzone/{region,level.dat,datapacks,data,poi,entities} "$ref/playzone/"
cp "$src"/plugins/{MechanicsCore-3.1.2,worldedit-bukkit-7.2.17,ProtocolLib,TreasureChest-8.5,WeaponMechanics-3.1.3,WeaponMechanicsCosmetics-3.0.4}.jar "$ref/plugins/"
cp -r "$src"/plugins/WeaponMechanics/{config.yml,weapons,projectiles,ammos,repair_kits} "$ref/plugins/WeaponMechanics/"
# Disable only the network update check in the temporary copy.
sed -i '/^Update_Checker:/{n;s/Enable: true/Enable: false/;}' "$ref/plugins/WeaponMechanics/config.yml"
cp -r "$src"/plugins/TreasureChest/{config.yml,groups,treasure} "$ref/plugins/TreasureChest/"
printf 'enabled: false\n' > "$ref/plugins/bStats/config.yml"
grep -E '^(gamemode|level-name|difficulty|pvp|enable-command-block|allow-flight|spawn-protection|force-gamemode|hardcore)=' "$src/server.properties" > "$ref/server.properties"
cat >> "$ref/server.properties" <<'PROPS'
server-ip=127.0.0.1
server-port=25682
online-mode=false
enable-rcon=false
enable-query=false
view-distance=4
simulation-distance=4
PROPS
exec bwrap --unshare-all --die-with-parent --new-session --clearenv --setenv HOME /tmp --setenv LANG C.UTF-8 \
    --ro-bind /usr /usr --symlink usr/bin /bin --symlink usr/lib /lib --symlink usr/lib /lib64 \
    --ro-bind /etc/hosts /etc/hosts --ro-bind /etc/fonts /etc/fonts --ro-bind "$runtime" /jdk \
    --dev /dev --proc /proc --tmpfs /tmp --bind "$ref" /reference --chdir /reference \
    /jdk/bin/java --add-opens=java.base/java.lang=ALL-UNNAMED -Xms512M -Xmx2G -jar paper-1.20.2-297.jar nogui
