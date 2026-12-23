package com.bruhsailor.plugin;

import com.google.gson.Gson;
import com.google.inject.Provides;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ProfileChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.input.KeyManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.HotkeyListener;
import net.runelite.client.util.ImageUtil;

import javax.inject.Inject;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;

@Slf4j
@PluginDescriptor(
    name = "BRUHsailer Guide",
    description = "BRUHsailer ironman guide in a side panel",
    tags = {"ironman", "guide", "bruhsailer"}
)
public class BruhsailorPlugin extends Plugin
{
    @Inject private ClientToolbar clientToolbar;
    @Inject private ConfigManager configManager;
    @Inject private EventBus eventBus;
    @Inject private Gson gson;
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private ItemManager itemManager;
    @Inject private OverlayManager overlayManager;
    @Inject private WorldMapPointManager worldMapPointManager;
    @Inject private CueConfig cueConfig;
    @Inject private KeyManager keyManager;

    private HotkeyListener completeHotkey;
    private NavigationButton navButton;
    private BruhsailorPanel panel;
    private CueService cueService;
    private GuideStateService state;
    private CueOverlay cueOverlay;
    private CueInventoryOverlay cueInventoryOverlay;
    private CueBoxOverlay cueBoxOverlay;
    private CueArrowOverlay cueArrowOverlay;
    private CueMinimapOverlay cueMinimapOverlay;

    @Provides
    CueConfig provideCueConfig(ConfigManager configManager)
    {
        return configManager.getConfig(CueConfig.class);
    }

    @Override
    protected void startUp() throws Exception
    {
        GuideRepository repo;
        try
        {
            repo = GuideRepository.loadBundled(gson);
        }
        catch (RuntimeException e)
        {
            log.error("Failed to load BRUHsailer guide data", e);
            installErrorPanel("Failed to load BRUHsailer guide data");
            return;
        }

        StepMappings mappings;
        try
        {
            mappings = StepMappings.loadBundled(gson);
        }
        catch (RuntimeException e)
        {
            log.error("Failed to load step_mappings.json; chips disabled", e);
            mappings = StepMappings.empty();
        }
        QuestRegistry questRegistry = QuestRegistry.create(gson);

        state = new GuideStateService(repo, configManager, eventBus);
        panel = new BruhsailorPanel(repo, state, eventBus, mappings, questRegistry);

        BufferedImage icon = loadIcon();
        navButton = NavigationButton.builder()
            .tooltip("BRUHsailer Guide")
            .priority(7)
            .icon(icon)
            .panel(panel)
            .build();

        clientToolbar.addNavigation(navButton);

        CueRepository cueRepo;
        try
        {
            cueRepo = CueRepository.loadBundled(gson);
        }
        catch (RuntimeException e)
        {
            log.error("Failed to load cues.json; guidance cues disabled", e);
            cueRepo = CueRepository.empty();
        }
        QuestGuides guides;
        try
        {
            guides = QuestGuides.loadBundled(gson);
        }
        catch (RuntimeException e)
        {
            log.error("Failed to load quest_guides.json; quest steps will not be shown", e);
            guides = QuestGuides.empty();
        }
        cueService = new CueService(client, clientThread, itemManager, worldMapPointManager,
            repo, state, cueRepo, guides, cueConfig, eventBus);
        cueOverlay = new CueOverlay(this, client, cueService, cueConfig);
        cueInventoryOverlay = new CueInventoryOverlay(cueService, cueConfig);
        cueBoxOverlay = new CueBoxOverlay(this, cueService, cueConfig);
        overlayManager.add(cueOverlay);
        overlayManager.add(cueInventoryOverlay);
        cueArrowOverlay = new CueArrowOverlay(this, client, cueService, cueConfig);
        cueMinimapOverlay = new CueMinimapOverlay(this, client, cueService, cueConfig);
        overlayManager.add(cueBoxOverlay);
        overlayManager.add(cueArrowOverlay);
        overlayManager.add(cueMinimapOverlay);
        cueService.start();

        CueService service = cueService;
        completeHotkey = new HotkeyListener(() -> cueConfig.completeHotkey())
        {
            @Override
            public void hotkeyPressed()
            {
                service.completeCurrent();
            }
        };
        keyManager.registerKeyListener(completeHotkey);
    }

    @Override
    protected void shutDown()
    {
        if (completeHotkey != null)
        {
            keyManager.unregisterKeyListener(completeHotkey);
            completeHotkey = null;
        }
        if (cueService != null)
        {
            cueService.stop();
            cueService = null;
        }
        if (cueOverlay != null)
        {
            overlayManager.remove(cueOverlay);
            overlayManager.remove(cueInventoryOverlay);
            overlayManager.remove(cueBoxOverlay);
            overlayManager.remove(cueArrowOverlay);
            overlayManager.remove(cueMinimapOverlay);
            cueArrowOverlay = null;
            cueMinimapOverlay = null;
            cueOverlay = null;
            cueInventoryOverlay = null;
            cueBoxOverlay = null;
        }
        if (navButton != null)
        {
            clientToolbar.removeNavigation(navButton);
            navButton = null;
        }
        if (panel != null)
        {
            panel.unregister();
            panel = null;
        }
        state = null;
    }

    /** Progress lives in the RuneLite profile; without this the old profile's would be written over the new one's. */
    @Subscribe
    public void onProfileChanged(ProfileChanged e)
    {
        SwingUtilities.invokeLater(() ->
        {
            if (state == null || cueService == null) return;
            cueService.forgetProgress();
            state.reload();
        });
    }

    private BufferedImage loadIcon()
    {
        try
        {
            return ImageUtil.loadImageResource(getClass(), "/icon.png");
        }
        catch (Exception e)
        {
            log.warn("BRUHsailer icon missing; using blank placeholder", e);
            return new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        }
    }

    private void installErrorPanel(String message)
    {
        net.runelite.client.ui.PluginPanel error = new net.runelite.client.ui.PluginPanel(false) {};
        JLabel label = new JLabel(message, SwingConstants.CENTER);
        error.add(label);
        BufferedImage icon = loadIcon();
        navButton = NavigationButton.builder()
            .tooltip("BRUHsailer Guide (error)")
            .priority(7)
            .icon(icon)
            .panel(error)
            .build();
        clientToolbar.addNavigation(navButton);
    }
}
