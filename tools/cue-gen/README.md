# cue-gen

Builds `src/main/resources/cues.json` from the guide text. Do not hand-edit cues.json: put corrections and
in-game-verified cues in `hand.json`. A hand cue replaces everything generated for the sentence it matches.

1. Download into a work folder (`CUEGEN_WORK`): `gameval/{NpcID,ItemID,ObjectID,ObjectID1}.java`, `Quest.java` and
   `worldmap/TeleportLocationData.java` from runelite/runelite, and mejrs/data_osrs `NPCList_OSRS.json`
   saved as `npcspawns.json`.
2. Set `QUEST_HELPER` to a clone of Zoinkwiz/quest-helper and run `python3 builddb.py`.
3. Run `Dump.java` (package `com.bruhsailor.plugin`, needs the plugin classes and gson) and save its output as
   `sentences.json`. It lists sentences with the plugin's own splitter, so checkbox numbers agree.
4. `python3 guides.py` (also needs `VarbitID.java` and `VarPlayerID.java`) writes `quest_guides.json`; copy it to
   `src/main/resources/`.
5. `python3 gen.py hand.json` writes `cues_out.json`; copy it over cues.json. `-v` prints the quest starts used.

Quest start points and dialogue options come from Quest Helper (BSD-2-Clause, Zoinkwiz and contributors).

## Prompts written by hand

`hand.json` overrides the generated cues. `prompts.py` has short helpers for writing it, and `p1_2.py` is section 1.2 as an
example. `diaries.py` writes `diaries.json`, every achievement diary task with the flag the game sets for it.
`review.py` counts, per section, the lines that lead nowhere or lump several actions together.
