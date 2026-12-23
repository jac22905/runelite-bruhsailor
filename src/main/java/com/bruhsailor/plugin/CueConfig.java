package com.bruhsailor.plugin;

import java.awt.Color;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;

@ConfigGroup("bruhsailorcues")
public interface CueConfig extends Config
{
    @ConfigItem(
        keyName = "enabled",
        name = "Enable guidance cues",
        description = "Highlight targets and show arrows for the current guide sentence",
        position = 0
    )
    default boolean enabled()
    {
        return true;
    }

    @ConfigItem(
        keyName = "autoAdvance",
        name = "Auto-advance",
        description = "Tick a sentence automatically when its completion condition is met. Un-tick it in the panel to undo.",
        position = 1
    )
    default boolean autoAdvance()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showHintArrow",
        name = "Target arrow",
        description = "Show an arrow over the current target in the world and on the minimap, plus a world-map marker",
        position = 2
    )
    default boolean showHintArrow()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showWorldMapPoint",
        name = "World map marker",
        description = "Mark the current target on the world map",
        position = 3
    )
    default boolean showWorldMapPoint()
    {
        return true;
    }

    @ConfigItem(
        keyName = "showInfoBox",
        name = "On-screen step box",
        description = "Show the current instruction in an overlay box",
        position = 4
    )
    default boolean showInfoBox()
    {
        return true;
    }

    @ConfigItem(
        keyName = "highlightInventory",
        name = "Highlight items",
        description = "Outline the cue's items in your inventory, the bank and shops",
        position = 5
    )
    default boolean highlightInventory()
    {
        return true;
    }

    @ConfigItem(
        keyName = "highlightDialog",
        name = "Highlight dialogue options",
        description = "Turn the correct option blue when a dialogue choice menu is open (like Quest Helper)",
        position = 6
    )
    default boolean highlightDialog()
    {
        return true;
    }

    @ConfigItem(
        keyName = "dialogColor",
        name = "Dialogue option color",
        description = "Text color for the correct dialogue option",
        position = 9
    )
    default Color dialogColor()
    {
        return new Color(0, 0, 255);
    }

    @ConfigItem(
        keyName = "showPath",
        name = "Shortest path line",
        description = "Ask the Shortest Path plugin to draw a route to the current target (the Shortest Path plugin must be installed)",
        position = 7
    )
    default boolean showPath()
    {
        return true;
    }

    @ConfigItem(
        keyName = "completeHotkey",
        name = "Mark current part done",
        description = "Marks the instruction in the on-screen box as done and moves to the next one",
        position = 10
    )
    default Keybind completeHotkey()
    {
        return new Keybind(KeyEvent.VK_D, InputEvent.CTRL_DOWN_MASK);
    }

    @Alpha
    @ConfigItem(
        keyName = "highlightColor",
        name = "Highlight color",
        description = "Color used for NPC, object, item, tile and dialogue highlights",
        position = 8
    )
    default Color highlightColor()
    {
        return new Color(0, 255, 255, 255);
    }
}
