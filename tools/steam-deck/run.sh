#!/usr/bin/env bash
# Starts RuneLite with the plugin, either from Bolt (as its RuneLite launch command, which supplies the
# Jagex login) or on its own. Refreshes the build first so the client matches the latest RuneLite
# release; if that fails (say, no network) it starts the last build that worked.
set -uo pipefail

SRC="$(cd "$(dirname "$(readlink -f "$0")")/../.." && pwd)" || exit 1
DATA="$(dirname "$SRC")"
# Bolt points HOME at its own folder, so work out the real one from where this is installed.
export HOME="${DATA%/.local/share/bruhsailor}"
export JAVA_HOME="$DATA/jdk"
export GRADLE_USER_HOME="$DATA/gradle"
# Steam's overlay library only produces errors in Java.
unset LD_PRELOAD
# Without this, Java windows can come up blank or not resize on the Deck. A value set elsewhere wins.
export _JAVA_AWT_WM_NONREPARENTING="${_JAVA_AWT_WM_NONREPARENTING-1}"

cd "$SRC" || exit 1
exec > "$DATA/run.log" 2>&1

if [ -n "${JX_SESSION_ID:-}" ]; then
	echo "Jagex login: from the launcher"
elif [ -f "$HOME/.runelite/credentials.properties" ]; then
	chmod 600 "$HOME/.runelite/credentials.properties"
	echo "Jagex login: from credentials.properties"
else
	echo "Jagex login: none given. Start this from Bolt."
fi

CP_FILE="build/client.classpath"
./gradlew --no-daemon --console=plain writeClientClasspath || echo "Could not refresh the build; starting the last one."
if [ ! -s "$CP_FILE" ]; then
	echo "There is no build to start. Run tools/steam-deck/install.sh in Desktop Mode."
	exit 1
fi
# -Xss2m is what RuneLite's own launcher uses. The -da turns off one GPU plugin self-check that is known to
# stop the client in play. If Java itself crashes, its report goes next to run.log.
exec "$JAVA_HOME/bin/java" -ea -da:net.runelite.client.plugins.gpu.FacePrioritySorter -Xss2m \
	"-XX:ErrorFile=$DATA/java_crash_%p.log" "-Duser.home=$HOME" -cp "$(cat "$CP_FILE")" \
	com.bruhsailor.plugin.BruhsailorPluginTest --developer-mode
