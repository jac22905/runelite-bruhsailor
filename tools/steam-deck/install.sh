#!/usr/bin/env bash
# Sets up RuneLite with this plugin on a Steam Deck. Everything goes in the home folder: no sudo, and
# SteamOS updates leave it alone. Safe to run again.
set -euo pipefail

REPO="https://github.com/jac22905/runelite-bruhsailor"
BRANCH="feature/guidance-cues"
DATA="$HOME/.local/share/bruhsailor"
SRC="$DATA/source"
JDK="$DATA/jdk"
JDK_URL="https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse"

BOLT="com.adamcake.Bolt"
# Kept with everything else so that Bolt's sandbox can use it too.
export GRADLE_USER_HOME="$DATA/gradle"

unset LD_PRELOAD
mkdir -p "$DATA" "$HOME/.runelite"

if [ ! -x "$JDK/bin/javac" ]; then
	echo "== Downloading Java 17 (Eclipse Temurin)"
	rm -rf "$JDK.new"
	mkdir -p "$JDK.new"
	curl -fL --retry 3 "$JDK_URL" | tar -xz -C "$JDK.new" --strip-components=1
	"$JDK.new/bin/javac" -version
	rm -rf "$JDK"
	mv "$JDK.new" "$JDK"
fi

if [ -d "$SRC/.git" ]; then
	echo "== Updating the plugin"
	git -C "$SRC" pull --ff-only
elif command -v git >/dev/null; then
	echo "== Downloading the plugin"
	rm -rf "$SRC"
	git clone --depth 1 --branch "$BRANCH" "$REPO" "$SRC"
else
	echo "== Downloading the plugin (without git)"
	rm -rf "$SRC.new"
	mkdir -p "$SRC.new"
	curl -fL --retry 3 "$REPO/archive/refs/heads/$BRANCH.tar.gz" | tar -xz -C "$SRC.new" --strip-components=1
	rm -rf "$SRC"
	mv "$SRC.new" "$SRC"
fi

echo "== Building (the first time downloads RuneLite and takes a few minutes)"
cd "$SRC"
JAVA_HOME="$JDK" ./gradlew --no-daemon --console=plain writeClientClasspath

echo
if command -v flatpak >/dev/null && flatpak info "$BOLT" >/dev/null 2>&1; then
	# Bolt runs in a sandbox that cannot see these two folders by default.
	flatpak override --user --filesystem="$DATA" --filesystem="$HOME/.runelite:create" "$BOLT"
	echo "Done. Quit Bolt completely, open it again, and in its settings set the RuneLite launch command to:"
	echo
	echo "    $SRC/tools/steam-deck/run.sh"
	echo
	echo "Then press Play as usual. Clear that setting to go back to normal RuneLite."
else
	mkdir -p "$HOME/.local/share/applications"
	cat > "$HOME/.local/share/applications/bruhsailor-runelite.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=RuneLite BRUHsailer
Comment=RuneLite with the BRUHsailer guide plugin
Exec="$SRC/tools/steam-deck/run.sh"
Icon=$SRC/icon.png
Terminal=false
Categories=Game;
DESKTOP
	chmod +x "$HOME/.local/share/applications/bruhsailor-runelite.desktop"
	echo "Done. Bolt was not found, so 'RuneLite BRUHsailer' was added to the application menu under Games."
	echo "Without Bolt, logging in needs credentials.properties in $HOME/.runelite"
fi
