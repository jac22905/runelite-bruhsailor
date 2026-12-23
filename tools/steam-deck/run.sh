#!/usr/bin/env bash
# Starts RuneLite with the plugin. Refreshes the build first so the client matches the latest RuneLite
# release; if that fails (say, no network) it starts the last build that worked.
set -uo pipefail

DATA="$HOME/.local/share/bruhsailor"
export JAVA_HOME="$DATA/jdk"
# Steam's overlay library only produces errors in Java.
unset LD_PRELOAD
# Without this, Java windows can come up blank under Gaming Mode's window manager.
export _JAVA_AWT_WM_NONREPARENTING=1

cd "$(dirname "$(readlink -f "$0")")/../.." || exit 1
mkdir -p "$DATA"
exec > "$DATA/run.log" 2>&1

[ -f "$HOME/.runelite/credentials.properties" ] && chmod 600 "$HOME/.runelite/credentials.properties"

CP_FILE="build/client.classpath"
./gradlew --no-daemon --console=plain writeClientClasspath || echo "Could not refresh the build; starting the last one."
if [ ! -s "$CP_FILE" ]; then
	echo "There is no build to start. Run tools/steam-deck/install.sh in Desktop Mode."
	exit 1
fi
exec "$JAVA_HOME/bin/java" -ea -cp "$(cat "$CP_FILE")" com.bruhsailor.plugin.BruhsailorPluginTest --developer-mode
