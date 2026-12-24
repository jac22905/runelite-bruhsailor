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
- `OWNS_ITEMS` is `HAS_ITEMS` plus the bank as last seen, for amounts too big to carry.
- `BANK_OPENED`: a bank or deposit box was opened and closed again.
- `DIARY_TASK` (`"level": n`): n achievement diary messages appeared in the chat box. The wording is matched loosely.
- `KILLED` (`"npc"`, `"level": n`): n of that NPC died while fighting you.
- `XP_GAINED` (`"skill"`): any XP in that skill, for lamps and quest rewards.
- `LACKS_ITEMS`: none of the cue's required items are carried any more (placed or handed over). Pair it with `AT_AREA`.
- `VARP_BIT` (`"varp"`, `"bit"`): a bit of a player variable is set. Best for diary tasks; Quest Helper lists the bits.
- `SKILL_XP` (`"skill"`, `"level"`): total XP in a skill, for goals between levels.
- `VARBIT` (`"varbit"`, `"level"`): a game variable has reached a value.
- `OBJECT_PRESENT` (`"object": id`): that object is in view, e.g. a lever once pulled. List it in `targets` too.
- `MESSAGE` (`"text"`): a game message, message box or option-menu title containing the text was shown while in the area.
- `AT_AREA` and `MESSAGE` may carry their own `"area"` when it differs from the spot the cue points at (a ladder and
  the cave it leads to).
- `AT_AREA` ignores the floor when the radius is over 15 (towns).

`BANK_OPENED`, `DIARY_TASK`, `KILLED`, `XP_GAINED` and `MESSAGE` only count what happens while that sentence is the current one.
- Target selection picks the nearest match on your floor.

## Stages

Several cues can share one `match`, so one guide sentence becomes ordered stages (for example talk to Duke, burn
logs to 15, bank ashes). The plugin shows the first stage whose conditions are not yet met, judged from game state
every tick, and ticks the sentence when every stage is done. List them in order. A stage with no `conditions` is
manual and holds the sentence open, so put it last.
With Auto-advance on, a finished stage stays finished until the step changes or a sentence is unticked, so items can be
used and places left afterwards.
They are saved with the guide progress, so restarting the client keeps them.

A stage with `"onTheWay": true` only gets the player somewhere. It is skipped once a stage it leads to is done.

Hazeel Cult valves use the guide's (and Quest Helper's) numbering, not the OSRS Wiki's, which starts at another valve.

## Generated cues

All 226 steps have cues, most of them generated by `tools/cue-gen` (`"generated": true`). A sentence only ticks
itself when every part of it can be checked. Otherwise its last stage has no condition and waits for you: tick it in
the panel or press the "Tick current sentence" hotkey (Ctrl+D by default). Notes and tips get no cue. When the last
cued sentence of a step is ticked, the step is marked complete and the guide moves on (with Auto-advance on).

`TALKED_TO` now needs the NPC to have spoken to you, and holds until the conversation closes. Noted items count for
`HAS_ITEMS`. An NPC target matches by id or by name, because quest NPCs change id as quests progress.

Cue items are also outlined in an open shop until you hold the needed quantity. No extra data is needed.

## Multiquesting: live quest steps

A cue with `"guide": "QUEST_NAME"` shows Quest Helper's step for the player's *current* progress in that quest:
targets, items, dialogue and location all follow the live quest state. `quest_guides.json` holds Quest Helper's
progress tables for 213 quests, extracted by `tools/cue-gen/guides.py`. The Quest Helper plugin itself is not needed.

`{"type": "QUEST_PROGRESS", "quest": "...", "level": N}` is met when the quest's progress value reaches N, which is
how a sentence like "continue X up to the step where..." stops part-way. Without a stop point the live steps still
show, and the player presses the hotkey when they reach the point the guide describes.

The hotkey marks the current *part* of a sentence as done; the sentence ticks when no part is left.

Not carried over: puzzle solvers, and conditions based on dialogue text, chat messages or interfaces.

## Nothing is skipped silently

`"notes"` in cues.json lists the lines known to be tips. Any other unticked line without a cue is shown as plain text
and waits for the hotkey, so a step is only finished once every instruction in it has been ticked.
