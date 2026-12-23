# Steam Deck

RuneLite only loads side-loaded plugins in a development client, never when its own launcher starts it. So the Deck
runs a client built from this repo, separate from the normal RuneLite install.

In Desktop Mode, open Konsole and run:

    curl -fsSL https://raw.githubusercontent.com/jac22905/runelite-bruhsailor/feature/guidance-cues/tools/steam-deck/install.sh | bash

## With Bolt

The installer lets Bolt's sandbox see `~/.local/share/bruhsailor` and `~/.runelite`. Quit Bolt, open it again, and in its
settings set the RuneLite launch command to the path the installer printed:

    /home/deck/.local/share/bruhsailor/source/tools/steam-deck/run.sh

Bolt supplies the Jagex login, so no credentials file is needed. Clear the setting to go back to normal RuneLite, which
keeps its own separate settings inside Bolt's folder.

## Without Bolt

Use "RuneLite BRUHsailer" in the application menu, with `credentials.properties` in `~/.runelite`. That file logs in
to the account without a password: never share it.

## Notes

- Settings and guide progress are in `~/.runelite/profiles2`. Copy that folder from the PC (RuneLite closed) to move them.
- Update the plugin: run the install command again. RuneLite updates are picked up at each start.
- Logs: `~/.local/share/bruhsailor/run.log` and `~/.runelite/logs/client.log`.
- Remove: clear Bolt's launch command, delete `~/.local/share/bruhsailor`, and run
  `flatpak override --user --reset com.adamcake.Bolt` (this drops any other overrides set for Bolt too).
