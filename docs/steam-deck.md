# Steam Deck

RuneLite only loads side-loaded plugins in a development client, never when its launcher starts it. So the Deck runs
its own client built from this repo, next to any normal RuneLite install.

In Desktop Mode, open Konsole and run:

    curl -fsSL https://raw.githubusercontent.com/jac22905/runelite-bruhsailor/feature/guidance-cues/tools/steam-deck/install.sh | bash

Then, with RuneLite closed on both machines, copy `credentials.properties` and the `profiles2` folder from the PC's
`.runelite` folder to `~/.runelite` on the Deck. `profiles2` holds settings, the plugin list and guide progress.
`credentials.properties` logs in to the account without a password: never share it, and delete any copy left on a USB stick.

Start "RuneLite BRUHsailer" from the application menu. To use it in Gaming Mode, right-click it there and choose
"Add to Steam".

- Update the plugin: run the install command again.
- RuneLite updates are picked up at each start.
- Logs: `~/.local/share/bruhsailor/run.log` and `~/.runelite/logs/client.log`.
- Remove: delete `~/.local/share/bruhsailor` and `~/.local/share/applications/bruhsailor-runelite.desktop`.
