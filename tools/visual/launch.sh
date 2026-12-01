#!/bin/bash
# Create: Modular Assembly - starts the dev server or client directly, so both can run at once.
# Written with the help of Claude, an AI assistant by Anthropic.
# Gradle runs one task per project at a time, so for a visual check the server and the client are started here with
# the arguments ModDevGradle prepared. Needs build/moddev/*RunVmArgs.txt and *RunProgramArgs.txt (./gradlew build
# prepareClientRun prepareServerRun) and the run classpath in run/clientcp.txt and run/servercp.txt: copy the value
# after "-cp" from the "Starting process" line of ./gradlew runClient --info (or runServer), then stop that run.
# Usage: tools/visual/launch.sh server|client [extra program arguments]
# Client under a virtual display: Xvfb :99 -screen 0 1280x720x24 &  then
#   DISPLAY=:99 tools/visual/launch.sh client --quickPlayMultiplayer localhost:25565 --width 1280 --height 720
P=$(cd "$(dirname "$0")/../.." && pwd)
SIDE=$1; shift
MODS="-Dfml.modFolders=create_modular_assembly%%$P/build/classes/java/main:create_modular_assembly%%$P/build/resources/main"
CP=$(cat "$P/run/${SIDE}cp.txt")
cd "$P/run"
exec java -Xmx3G "$MODS" @"$P/build/moddev/${SIDE}RunVmArgs.txt" -Dfile.encoding=UTF-8 -cp "$CP" \
    net.neoforged.devlaunch.Main @"$P/build/moddev/${SIDE}RunProgramArgs.txt" "$@"
