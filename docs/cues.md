# Guidance cues

`src/main/resources/cues.json` attaches in-game guidance to individual sentences of the guide.
A step's sentences are the checkbox bullets in the side panel. The first un-ticked sentence that
has a cue is the active one.

## Cue fields

| Field | Meaning |
| --- | --- |
| `step` | Step id, e.g. `1.1.1` |
| `match` | Case-insensitive text found in exactly one sentence of that step. Survives re-numbering. |
| `text` | Short instruction for the on-screen box (falls back to the sentence). |
| `targets` | `NPC`, `OBJECT` or `GROUND_ITEM`, each with `name` and/or `id`. `id` wins when present. |
| `items` | Inventory highlights: `id`, `name`, `qty` (default 1), `required` (default true). |
| `area` | Optional `x`, `y`, `plane`, `radius` marker: tile highlight, target arrow, world map point. |
| `dialogOptions` | Exact chat-menu option texts; the matching option's text turns blue when a "Select an Option" menu is open. |
| `conditions` | All must hold to auto-advance. Omit for manual-only. |
| `verified` | Flip to `true` once confirmed in game. |

## Condition types

- `HAS_ITEMS`: every `required` item in `items` is in the inventory in the stated quantity.
- `AT_AREA`: the player is within `area.radius` tiles of `area` on the same plane.
- `SKILL_LEVEL`: `skill` (a `net.runelite.api.Skill` name) is at least `level`.
- `QUEST_STARTED` / `QUEST_COMPLETE`: `quest` is a `net.runelite.api.Quest` name.

Sentences with no conditions never auto-advance; tick them yourself. Un-ticking a sentence that
auto-advanced stops it re-advancing until you change step.

## Finding ids and coordinates

Run the dev client in developer mode and enable RuneLite's **Developer Tools** plugin. Its overlays
and info panel show NPC ids, object ids, item ids and your world tile.

## Checks

`./gradlew test` fails if a cue's `match` hits zero or several sentences, if a target or condition
type is invalid, or if a skill or quest name does not exist.

## Arrows and path

Target arrows are drawn by the plugin itself (world, minimap, world map) in the highlight colour with a black
outline, in the same spirit as Quest Helper (BSD-2, Zoinkwiz/quest-helper). They are only drawn when the target
is on the same floor as the player; otherwise the info box shows "Go up/down a floor". The path line is drawn by
the Shortest Path plugin (we send it the same `PluginMessage` Quest Helper does), so its colours are set in
Shortest Path's own settings.

## Bank, "use X on Y", and talk-to cues

- `"bank": "WITHDRAW"` or `"DEPOSIT"` (plus `items`). While the bank is closed the nearest banker, bank booth or
  bank chest in view is highlighted and arrowed. With the bank open, WITHDRAW outlines the bank items you still
  lack (only if they are on the visible bank tab, so use the bank search or the right tab) and DEPOSIT outlines the
  inventory items to put in. Complete with `HAS_ITEMS` (withdraw) or `BANK_HAS_ITEMS` (deposit; uses the bank
  contents the client last saw, so open the bank once).
- `"use": {"item": {...}, "withItem": {...}}` or `{"item": {...}, "target": {...}}`. The items are outlined in the
  inventory and the target is highlighted. `USED_ON` completes once you click "Use" on that pair (names are the
  in-game item/target names).
- `TALKED_TO` (with `"npc": "Name"`) completes after you click Talk-to on that NPC during the step.
- `HAS_ITEMS` counts worn equipment as well as the inventory.
- Target selection picks the nearest match on your floor.

## Stages

Several cues can share one `match`, so one guide sentence becomes ordered stages (for example talk to Duke, burn
logs to 15, bank ashes). The plugin shows the first stage whose conditions are not yet met, judged from game state
every tick, and ticks the sentence when every stage is done. List them in order. A stage with no `conditions` is
manual and holds the sentence open, so put it last.
