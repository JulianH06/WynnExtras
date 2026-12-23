package julianh06.wynnextras.features.guildmap;

import julianh06.wynnextras.features.guildmap.widget.CalculatorPopup;
import julianh06.wynnextras.features.guildmap.widget.ColourGuidePanel;
import julianh06.wynnextras.features.guildmap.widget.HqStorageBox;
import julianh06.wynnextras.features.guildmap.widget.PreviewPanel;
import julianh06.wynnextras.features.guildmap.widget.StashPanel;
import julianh06.wynnextras.features.guildmap.data.EconomyPreview;
import julianh06.wynnextras.features.guildmap.widget.IndexDialog;
import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildWarTimers;
import julianh06.wynnextras.features.guildmap.data.TerritoryAdvancements;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Bounds;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.TerritoryStore;
import julianh06.wynnextras.features.guildmap.map.MapScene;
import julianh06.wynnextras.utils.containernav.ContainerNavigationRuntime;
import julianh06.wynnextras.features.guildmap.map.MapTiles;
import julianh06.wynnextras.features.guildmap.map.MapTooltip;
import julianh06.wynnextras.features.guildmap.map.TerritoryThroughput;
import julianh06.wynnextras.features.guildmap.widget.GuildMapIcons;
import julianh06.wynnextras.features.guildmap.widget.IconSwitch;
import julianh06.wynnextras.features.guildmap.widget.MapTooltipBox;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.features.guildmap.widget.ChoiceMenu;
import julianh06.wynnextras.features.guildmap.widget.QuickPopup;
import julianh06.wynnextras.features.guildmap.widget.StallDialog;
import julianh06.wynnextras.features.guildmap.widget.LoadoutPanel;
import julianh06.wynnextras.features.guildmap.widget.SelectionBar;
import julianh06.wynnextras.features.guildmap.widget.TerritoryUsagePopup;
import julianh06.wynnextras.features.guildmap.widget.UsagePanel;
import julianh06.wynnextras.features.guildmap.widget.LayoutBox;
import julianh06.wynnextras.features.guildmap.widget.MapView;
import julianh06.wynnextras.features.guildmap.widget.Motion;
import julianh06.wynnextras.features.guildmap.widget.TextLabel;
import julianh06.wynnextras.features.guildmap.widget.WynnPackIcons;
import julianh06.wynnextras.utils.UI.WEScreen;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.wynncraft.state.TerritoryState;
import net.minecraft.client.MinecraftClient;
import julianh06.wynnextras.utils.MinecraftUtils;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.Objects;

/**
 * Port of SlateEco's MapController and map document
 */
public class GuildMapScreen extends WEScreen {
    private static final double DEFAULT_ZOOM = 0.3;
    private static final float FADE_SECONDS = 0.2f;
    private static final int RAIL_HEIGHT = 36;
    private static final int RAIL_MARGIN = 6;
    private static final int RAIL_SLOT = RAIL_HEIGHT + RAIL_MARGIN * 2;
    private static final int TIMER_WIDTH = 66, TIMER_HEIGHT = 20;

    // The view and markers survive close/open so the map reopens where it was left
    private static double viewX = Double.NaN, viewZ, viewZoom = DEFAULT_ZOOM;
    private static final List<MapScene.Marker> MARKERS = new ArrayList<>();
    private static int usageX = 40, usageY = 60, usageWidth = -1, usageHeight = -1;
    // The territory popup keeps its place across resizes; -1 until first placed beside a territory
    private static int quickX = -1, quickY = -1;
    // The territory usage popup, placed beside the territory popup the first time it shows
    private static int territoryUsageX = -1, territoryUsageY = -1;
    private static boolean territoryUsageDismissed;
    private static boolean usageShown;
    private static final long USAGE_MENU_GRACE_NANOS = 250_000_000L;

    private final MapView map = new MapView();
    private final MapScene.Highlight highlight = new MapScene.Highlight();
    private LayoutBox rail;
    private LayoutBox tickBox;
    private TextLabel tickLabel;
    private String tickText = "";
    private ThemedButton filterButton;
    private UsagePanel usagePanel;
    private ChoiceMenu usageMenu;
    private record RailEntry(String id, String label, ItemStack icon, ThemedButton button, Runnable action) {}
    private final List<RailEntry> railEntries = new ArrayList<>();
    private ThemedButton moreButton;
    private ChoiceMenu moreMenu;
    private long moreMenuHoverAt;
    private QuickPopup quickPopup;
    private StallDialog stallDialog;
    private IndexDialog indexDialog;
    private CalculatorPopup calculator;
    private static boolean calculatorShown;
    private static int calculatorX = 60, calculatorY = 40;
    private PreviewPanel previewPanel;
    private static boolean previewShown;
    private static int previewX = 80, previewY = 50;
    private HqStorageBox hqStorage;
    private StashPanel stashPanel;
    private ColourGuidePanel guidePanel;
    private ThemedButton guideButton;
    private static boolean guideShown;
    private static int guideX = 120, guideY = 60;
    private static boolean stashShown;
    private static int stashX = 100, stashY = 60;
    private ThemedButton previewButton, usageButton, calculatorButton;
    // Whether the preview was on last frame, to tidy up when it is turned off
    private boolean previewWasActive;
    private String previewMap = "";
    private long previewKeySeen = Long.MIN_VALUE;
    private ThemedButton stashButton;
    private boolean claimViews;
    private int builtRoutes = -1;
    private LoadoutPanel loadoutPanel;
    private ThemedButton loadoutsButton;
    private QuickPopup loadoutPopup;
    private static int loadoutPopupX = -1, loadoutPopupY = -1;
    private SelectionBar selectionBar;
    private static boolean loadoutsShown;
    private static int loadoutsX = -1, loadoutsY = -1;
    private static TerritorySession.Loadout picking;
    private static final Set<String> picked = new LinkedHashSet<>();
    private boolean playerClosing;
    private TerritoryUsagePopup territoryUsage;
    private int lastMouseX, lastMouseY;
    private long usageMenuHoverAt;
    private int builtGuild = -1;
    private IconSwitch labelSwitch, modeSwitch;

    private boolean closing, viewPlaced;
    private long phaseSince = System.nanoTime();
    private long lastFrame;
    private List<TerritoryView> views = List.of();
    private int builtStore = -1, builtTiles = -1, builtLabels;
    private int builtSettings;
    private double builtZoom = DEFAULT_ZOOM;
    private long lastBuild, lastTimerBuild, lastRefresh, lastScan;
    private int timerChatVersion = -1;
    private String cooldownSig = "";
    private boolean timersDrawn, flipLabels;

    private String hoverName;
    private List<MapTooltip.Line> tipLines = List.of();
    private String tipName = "";
    private float tipAlpha;
    private long lastTipRefresh;

    public GuildMapScreen() {
        super(Text.of("Guild Map"));
    }

    private static GuildMapConfig cfg() {
        return WynnExtrasConfig.INSTANCE.guildMap;
    }

    private static boolean animated() {
        return !Motion.reduced();
    }

    /** Whether the whole map fades in and out as it opens and closes */
    private static boolean fadesOpen() {
        return animated() && cfg().openAnimation;
    }

    @Override
    protected boolean shouldRenderBlur() {
        return false;
    }

    @Override
    protected boolean shouldRenderBackground() {
        return false;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // Lifecycle

    @Override
    protected void init() {
        super.init();
        computeScaleAndOffsets();
        rootWidgets.clear();
        focusedWidget = null;

        pickInitialView();
        map.zoomRange(0.03, 6).animate(animated()).instantLayers("tiles", "hover", "markers")
                .onRightClick((id, wx, wz, sx, sy) -> onMapRightClick(wx, wz))
                .onDoubleClick(id -> openQuickPopup())
                .onSelect(this::onMapSelect);
        map.setBounds(0, 0, screenWidth, screenHeight);

        if (!viewPlaced) {
            map.setView(viewX, viewZ, viewZoom);
            viewPlaced = true;
        }

        addRoot(map);
        // Just above the map, so panels and the rail still take their own clicks first
        addRoot(new AreaSelect());

        buildRail();
        buildTickTimer();
        buildUsagePanel();
        buildUsageMenu();
        buildMoreMenu();
        buildQuickPopup();

        GuildProfile.onMapOpened(client);
        TerritoryState.initialize();
        TerritoryState.refresh(10_000);
        MapTiles.INSTANCE.begin();
        MapTiles.INSTANCE.want(MapTiles.Style.of(cfg().style));
        views = resolveVisible();
        rebuild();
    }

    private Widget pressedRoot;

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        pressedRoot = null;
        boolean taken = super.mouseClicked(click, doubleClick);

        if (taken) {
            pressedRoot = focusedWidget;
        }

        return taken;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (pressedRoot == null) {
            return super.mouseDragged(click, dx, dy);
        }

        pressedRoot.mouseDragged(click.x() / matrixScale, click.y() / matrixScale, click.button(), dx / matrixScale,
                dy / matrixScale);

        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (pressedRoot == null) {
            return super.mouseReleased(click);
        }

        julianh06.wynnextras.utils.UI.Widget root = pressedRoot;
        pressedRoot = null;
        root.mouseReleased(click.x() / matrixScale, click.y() / matrixScale, click.button());

        return true;
    }

    private void addRoot(julianh06.wynnextras.utils.UI.Widget w) {
        w.setUiScaleFactor(1.0);
        addRootWidget(w);
    }

    private void pickInitialView() {
        if (!Double.isNaN(viewX)) {
            return;
        }

        viewX = 0;
        viewZ = -2300;
        viewZoom = DEFAULT_ZOOM;
        var player = MinecraftClient.getInstance().player;

        if (player == null) {
            return;
        }

        double x = player.getX(), z = player.getZ();

        if (x > -2600 && x < 2200 && z > -6200 && z < 2400) {
            viewX = x;
            viewZ = z;
            viewZoom = 0.6;
        }
    }

    private void rememberView() {
        if (map.zoom() <= 0) {
            return;
        }

        viewX = map.centerX();
        viewZ = map.centerZ();
        viewZoom = map.zoom();
    }

    public boolean playerClosing() {
        return playerClosing;
    }

    /** Fades out, then closes (at once without animations) */
    private void requestClose() {
        playerClosing = true;

        if (closing) {
            return;
        }

        rememberView();

        if (!fadesOpen()) {
            super.close();

            return;
        }

        closing = true;
        phaseSince = System.nanoTime();
    }

    @Override
    public void close() {
        requestClose();
    }

    @Override
    public void removed() {
        rememberView();
        GuildProfile.onMapClosed();
        ContainerNavigationRuntime.swallowLate(0);
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = WynnExtrasConfig.INSTANCE.guildMapKey;

        if (stashPanel != null && stashPanel.typing()) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                stashPanel.stopTyping();

                return true;
            }

            return super.keyPressed(input);
        }

        boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;

        if (ctrl && EconomyPreview.active() && (loadoutPopup == null || !loadoutPopup.typing())) {
            if (input.key() == GLFW.GLFW_KEY_Z && shift || input.key() == GLFW.GLFW_KEY_Y) {
                EconomyPreview.redo();

                return true;
            }

            if (input.key() == GLFW.GLFW_KEY_Z) {
                EconomyPreview.undo();

                return true;
            }
        }

        if (loadoutPopup != null && loadoutPopup.typing()) {
            if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
                loadoutPopup.stopTyping();

                return true;
            }

            return super.keyPressed(input);
        }

        if (input.key() == GLFW.GLFW_KEY_ESCAPE || key != GLFW.GLFW_KEY_UNKNOWN && input.key() == key) {
            if (input.key() == key) {
                GuildMap.suppressUntilReleased();
            }

            requestClose();

            return true;
        }

        return super.keyPressed(input);
    }

    // Rail

    private void buildRail() {
        int labelIndex = 1;

        if (cfg().labelTags) {
            labelIndex = 0;
        }

        labelSwitch = new IconSwitch(List.of(
                new IconSwitch.Item(GuildMapIcons.guildTags(), "Show guild tags"),
                new IconSwitch.Item(GuildMapIcons.territoryNames(), "Show territory names")),
                labelIndex, index -> {
                    cfg().labelTags = index == 0;
                    settingsChanged();
                });
        modeSwitch = new IconSwitch(List.of(
                new IconSwitch.Item(GuildMapIcons.byGuild(), "Colour by guild"),
                new IconSwitch.Item(GuildMapIcons.byResource(), "Colour by resource produced"),
                new IconSwitch.Item(GuildMapIcons.byThroughput(), "Colour by throughput: resources crossing each territory. Red denotes guild's own share while green denotes foreign share"),
                new IconSwitch.Item(GuildMapIcons.byDefence(), "Colour by defence level"),
                new IconSwitch.Item(GuildMapIcons.byProduction(), "Colour by production upgrades"),
                new IconSwitch.Item(GuildMapIcons.byTreasury(), "Colour by treasury, with its bonus"),
                new IconSwitch.Item(GuildMapIcons.byUsage(), "Colour by upkeep of a resource"),
                new IconSwitch.Item(GuildMapIcons.byImportance(), "Colour by importance")),
                MapScene.colorModeIndex(), index -> {
                    cfg().colorMode = MapScene.COLOR_MODES[index];
                    settingsChanged();
                });
        modeSwitch.onCellClick(index -> {
            if (index == usageIndex()) {
                openUsageMenu();
            }
        });

        rail = LayoutBox.row().gap(8).margin(2, 6).align(LayoutBox.Align.CENTER)
                .panel(UiTheme.withAlpha(UiTheme.PANEL, 0x8C), UiTheme.withAlpha(UiTheme.BORDER, 0xB0));
        rail.add(labelSwitch).add(modeSwitch).space(0, 1);
        railEntries.clear();
        Runnable toggleFilter = () -> {
            cfg().onlyMyGuild = !cfg().onlyMyGuild;
            settingsChanged();
        };
        filterButton = railButton(GuildMapIcons.filter(), "Show all territories or only my guild's", true, toggleFilter);
        filterButton.setSelectedBorderHighlight().setSelected(cfg().onlyMyGuild);
        addRailEntry("filter", "Only my guild", GuildMapIcons.filter(), filterButton, toggleFilter);
        loadoutsButton = railButton(GuildMapIcons.loadouts(), "Territory loadouts", true, this::toggleLoadouts);
        loadoutsButton.setSelectedBorderHighlight();
        addRailEntry("loadouts", "Loadouts", GuildMapIcons.loadouts(), loadoutsButton, this::toggleLoadouts);
        usageButton = railButton(GuildMapIcons.usage(), "Usage and production", true, this::toggleUsage);
        addRailEntry("usage", "Usage and production", GuildMapIcons.usage(), usageButton.setSelectedBorderHighlight(),
                this::toggleUsage);
        calculatorButton = railButton(GuildMapIcons.calculator(), "Calculator", true, this::toggleCalculator);
        addRailEntry("calculator", "Calculator", GuildMapIcons.calculator(), calculatorButton.setSelectedBorderHighlight(),
                this::toggleCalculator);
        previewButton = railButton(GuildMapIcons.preview(), "Economy preview", true,
                this::togglePreview);
        addRailEntry("preview", "Economy preview", GuildMapIcons.preview(), previewButton.setSelectedBorderHighlight(),
                this::togglePreview);
        stashButton = railButton(GuildMapIcons.stash(), "Stash: saved previews to load, edit or delete", true, this::toggleStash);
        addRailEntry("stash", "Stash", GuildMapIcons.stash(), stashButton.setSelectedBorderHighlight(), this::toggleStash);
        Runnable reload = () -> GuildProfile.reload(MinecraftClient.getInstance());
        addRailEntry("reload", "Reload guild data", GuildMapIcons.reload(), reloadButton(reload), reload);
        addRailEntry("server", "Drop to /gu manage", GuildMapIcons.serverMenu(), railButton(GuildMapIcons.serverMenu(),
                "Drop to /gu manage", true, this::dropToServerMenu), this::dropToServerMenu);
        guideButton = railButton(GuildMapIcons.info(), "Colour guide: what each colour means", true, this::toggleGuide);
        addRailEntry("guide", "Colour guide", GuildMapIcons.info(), guideButton.setSelectedBorderHighlight(), this::toggleGuide);
        moreButton = new ThemedButton(0, 0, 30, 26, Text.literal("..."), this::openMoreMenu);
        moreButton.setHoverText(Text.literal("More"));
        moreButton.setVisible(false);
        rail.add(moreButton);
        addRoot(rail);
        layoutRail();
    }

    private void addRailEntry(String id, String label, ItemStack icon, ThemedButton button, Runnable action) {
        railEntries.add(new RailEntry(id, label, icon, button, action));
        rail.add(button);
    }

    private void fitRail() {
        for (RailEntry e : railEntries) {
            e.button().setVisible(true);
        }

        moreButton.setVisible(false);

        if (rail.preferredMain() > rail.getWidth()) {
            moreButton.setVisible(true);

            for (int i = railEntries.size() - 1; i >= 0 && rail.preferredMain() > rail.getWidth(); i--) {
                railEntries.get(i).button().setVisible(false);
            }
        }

        List<ChoiceMenu.Choice> hidden = new ArrayList<>();

        for (RailEntry e : railEntries) {
            if (!e.button().isVisible()) {
                hidden.add(new ChoiceMenu.Choice(e.id(), e.icon(), e.label()));
            }
        }

        if (moreMenu != null) {
            moreMenu.setChoices(hidden);

            if (hidden.isEmpty()) {
                moreMenu.close();
            }
        }
    }

    private void buildMoreMenu() {
        moreMenu = new ChoiceMenu(List.of(), this::pickMore);
        moreMenu.active(id -> {
            for (RailEntry e : railEntries) {
                if (e.id().equals(id)) {
                    return e.button().isSelected();
                }
            }

            return false;
        });
        addRoot(moreMenu);
        fitRail();
    }

    private void pickMore(String id) {
        for (RailEntry e : railEntries) {
            if (e.id().equals(id)) {
                e.action().run();

                return;
            }
        }
    }

    private void openMoreMenu() {
        int left = moreButton.getX() + moreButton.getWidth() - moreMenu.getWidth();
        left = Math.clamp(left, 4, Math.max(4, screenWidth - moreMenu.getWidth() - 4));
        boolean upwards = cfg().railAtBottom;
        int anchor = moreButton.getY() + moreButton.getHeight() + 1;

        if (upwards) {
            anchor = moreButton.getY() - 1;
        }

        moreMenu.open(left, anchor, upwards, null);
        moreMenuHoverAt = System.nanoTime();
    }

    private void updateMoreMenu(int mouseX, int mouseY) {
        if (moreMenu == null || moreButton == null) {
            return;
        }

        long now = System.nanoTime();
        boolean overButton = moreButton.isVisible() && moreButton.isHovered();

        if (overButton && !moreMenu.isOpen()) {
            openMoreMenu();
        }

        if (!moreMenu.isOpen()) {
            return;
        }

        int top = Math.min(moreMenu.getY(), moreButton.getY());
        int bottom = Math.max(moreMenu.getY() + moreMenu.getHeight(), moreButton.getY() + moreButton.getHeight());
        int left = Math.min(moreMenu.getX(), moreButton.getX());
        int right = Math.max(moreMenu.getX() + moreMenu.getWidth(), moreButton.getX() + moreButton.getWidth());
        boolean inside = overButton || mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;

        if (inside) {
            moreMenuHoverAt = now;
        } else if (now - moreMenuHoverAt > USAGE_MENU_GRACE_NANOS) {
            moreMenu.close();
        }
    }

    private void dropToServerMenu() {
        playerClosing = true;
        MinecraftClient client = MinecraftClient.getInstance();
        rememberView();
        // No closing animation, the server menu takes over right away
        client.setScreen(null);
        GuildProfile.dropToServerMenu(client);
    }

    private ThemedButton reloadButton(Runnable reload) {
        ThemedButton button = railButton(GuildMapIcons.reload(), "Reload guild data: closes open menus and reads /gu manage again",
                true, reload);

        if (WynnPackIcons.available(WynnPackIcons.REFRESH)) {
            button.setItemIcon(null);
            button.setIcon(WynnPackIcons.REFRESH, 0, 0, 16, 16);
        }

        return button;
    }

    private static ThemedButton railButton(ItemStack icon, String tooltip, boolean enabled, Runnable action) {
        Runnable onPress = action;

        if (onPress == null) {
            onPress = () -> { ; };
        }

        ThemedButton button = new ThemedButton(0, 0, 30, 26, Text.empty(), onPress);
        ItemStack shown = icon;

        // Disabled buttons show a barrier in place of their icon
        if (!enabled) {
            shown = new ItemStack(Items.BARRIER);
        }

        button.setItemIcon(shown).setHoverText(Text.literal(tooltip));
        button.setEnabled(enabled);

        return button;
    }

    private void buildUsageMenu() {
        List<ChoiceMenu.Choice> choices = List.of(
                new ChoiceMenu.Choice("EMERALDS", new ItemStack(Items.EMERALD), "Emerald"),
                new ChoiceMenu.Choice("ORE", new ItemStack(Items.IRON_INGOT), "Ore"),
                new ChoiceMenu.Choice("WOOD", new ItemStack(Items.OAK_LOG), "Wood"),
                new ChoiceMenu.Choice("FISH", new ItemStack(Items.COD), "Fish"),
                new ChoiceMenu.Choice("CROPS", new ItemStack(Items.WHEAT), "Crop"));
        usageMenu = new ChoiceMenu(choices, this::showUsage);
        addRoot(usageMenu);
    }

    private static int usageIndex() {
        return Arrays.asList(MapScene.COLOR_MODES).indexOf("Usage");
    }

    /** Unfolds the resource list from the Usage entry, away from the screen edge the rail sits on */
    private void openUsageMenu() {
        int cellLeft = modeSwitch.cellX(usageIndex());
        int left = cellLeft + (modeSwitch.cellWidth() - usageMenu.getWidth()) / 2;
        left = Math.clamp(left, 4, Math.max(4, screenWidth - usageMenu.getWidth() - 4));
        boolean upwards = cfg().railAtBottom;
        int anchor = modeSwitch.getY() + modeSwitch.getHeight() + 1;

        if (upwards) {
            anchor = modeSwitch.getY() - 1;
        }

        usageMenu.open(left, anchor, upwards, MapScene.usageResource());
        usageMenuHoverAt = System.nanoTime();
    }

    /** Hovering the Usage entry unfolds the list; it folds back shortly after the mouse leaves both */
    private void updateUsageMenu(int mouseX, int mouseY) {
        if (usageMenu == null || modeSwitch == null) {
            return;
        }

        long now = System.nanoTime();
        boolean overEntry = modeSwitch.hoveredIndex() == usageIndex();

        if (overEntry && !usageMenu.isOpen()) {
            openUsageMenu();
        }

        if (!usageMenu.isOpen()) {
            return;
        }

        // The menu, the entry and the gap between them all count as inside
        int top = Math.min(usageMenu.getY(), modeSwitch.getY());
        int bottom = Math.max(usageMenu.getY() + usageMenu.getHeight(), modeSwitch.getY() + modeSwitch.getHeight());
        boolean inside = overEntry || mouseX >= usageMenu.getX() && mouseX < usageMenu.getX() + usageMenu.getWidth()
                && mouseY >= top && mouseY < bottom;

        if (inside) {
            usageMenuHoverAt = now;
        } else if (now - usageMenuHoverAt > USAGE_MENU_GRACE_NANOS) {
            usageMenu.close();
        }
    }

    /** Switches the map to the Usage view of one resource */
    private void showUsage(String type) {
        MapScene.usageResource(type);
        cfg().colorMode = "Usage";
        modeSwitch.select(MapScene.colorModeIndex(), false);
        settingsChanged();
    }

    private void buildUsagePanel() {
        usagePanel = new UsagePanel(usageX, usageY, GuildMapScreen::cfg);

        if (usageWidth > 0) {
            usagePanel.setSize(usageWidth, usageHeight);
        }

        usagePanel.onClose(() -> usageShown = false);
        usagePanel.onPick(this::showUsage);
        usagePanel.setVisible(usageShown);
        addRoot(usagePanel);
        usagePanel.clampTo(screenWidth, screenHeight);
    }

    private void toggleCalculator() {
        calculatorShown = !calculatorShown;
        calculator.setVisible(calculatorShown);
        calculator.clampTo(screenWidth, screenHeight);
    }

    /** The rail button starts the preview with its panel, and a second click ends both */
    private void togglePreview() {
        previewShown = !previewShown;
        EconomyPreview.active(previewShown);

        if (!previewShown) {
            previewPanel.stopEditingClaim();
        }

        previewPanel.setVisible(previewShown);
        previewPanel.update();
        previewPanel.clampTo(screenWidth, screenHeight);
    }

    private void toggleGuide() {
        guideShown = !guideShown;
        guidePanel.setVisible(guideShown);
        guidePanel.clampTo(screenWidth, screenHeight);
    }

    private void toggleStash() {
        stashShown = !stashShown;
        stashPanel.setVisible(stashShown);
        stashPanel.update();
        stashPanel.clampTo(screenWidth, screenHeight);
    }

    private void toggleUsage() {
        usageShown = !usageShown;
        usagePanel.setVisible(usageShown);
        usagePanel.clampTo(screenWidth, screenHeight);
    }

    private void buildQuickPopup() {
        quickPopup = new QuickPopup(Math.max(0, quickX), Math.max(0, quickY));
        quickPopup.routeActions(this::ownsByName, this::openTerritory).resourceColors(usagePanel::colorOf)
                .usageToggle(() -> usageShown || !territoryUsageDismissed, this::toggleTerritoryUsage);
        quickPopup.onClose(() -> {
            TerritorySession.close();
            territoryUsageDismissed = false;
        });
        quickPopup.setVisible(TerritorySession.territory() != null);
        addRoot(quickPopup);
        territoryUsage = new TerritoryUsagePopup(Math.max(0, territoryUsageX), Math.max(0, territoryUsageY),
                i -> usagePanel.colorOf(GuildUsage.RESOURCES.get(i)));
        territoryUsage.onClose(() -> territoryUsageDismissed = true);
        territoryUsage.setVisible(false);
        addRoot(territoryUsage);
        loadoutPanel = new LoadoutPanel(Math.max(0, loadoutsX), Math.max(0, loadoutsY)).onPick(this::startPicking)
                .onEdit(this::editLoadout);
        loadoutPanel.onClose(() -> {
            loadoutsShown = false;
            stopPicking();
        });
        loadoutPanel.setVisible(loadoutsShown);
        addRoot(loadoutPanel);
        loadoutPopup = new QuickPopup(Math.max(0, loadoutPopupX), Math.max(0, loadoutPopupY), true);
        loadoutPopup.onClose(TerritorySession::closeLoadout);
        loadoutPopup.setVisible(TerritorySession.loadoutName() != null);
        addRoot(loadoutPopup);
        selectionBar = new SelectionBar(this::pickingName, picked::size, this::applyPicked, this::clearPicked, this::stopPicking);
        addRoot(selectionBar);
        calculator = new CalculatorPopup(Math.max(0, calculatorX), Math.max(0, calculatorY));
        calculator.onClose(() -> calculatorShown = false);
        calculator.setVisible(calculatorShown);
        addRoot(calculator);
        previewPanel = new PreviewPanel(Math.max(0, previewX), Math.max(0, previewY),
                i -> usagePanel.colorOf(GuildUsage.RESOURCES.get(i)));
        previewPanel.onClose(() -> {
            previewShown = false;
            EconomyPreview.active(false);
            previewPanel.stopEditingClaim();
        });
        previewPanel.setVisible(previewShown);
        addRoot(previewPanel);
        stashPanel = new StashPanel(Math.max(0, stashX), Math.max(0, stashY));
        stashPanel.onClose(() -> stashShown = false);
        stashPanel.setVisible(stashShown);
        addRoot(stashPanel);
        guidePanel = new ColourGuidePanel(Math.max(0, guideX), Math.max(0, guideY));
        guidePanel.onClose(() -> guideShown = false);
        guidePanel.setVisible(guideShown);
        addRoot(guidePanel);
        layoutRail();
        hqStorage = new HqStorageBox(i -> usagePanel.colorOf(GuildUsage.RESOURCES.get(i)));
        addRoot(hqStorage);
        indexDialog = new IndexDialog();
        addRoot(indexDialog);
        stallDialog = new StallDialog();
        addRoot(stallDialog);
        RouteIndex.askAgain();
    }

    private boolean ownsByName(String name) {
        for (TerritoryView t : views) {
            if (t.name().equals(name)) {
                return GuildProfile.isKnown() && GuildProfile.owns(t);
            }
        }

        return false;
    }

    /** Switches the open popup to another own territory, from its route list */
    private void openTerritory(String name) {
        TerritorySession.open(name);
        quickPopup.update();
    }

    /** Lights the open territory and, while its route list is hovered, the route to the headquarters */
    private void updateRouteHighlight() {
        String opened = TerritorySession.territory();
        List<String> route = null;

        if (quickPopup != null && opened != null && cfg().alwaysShowRoute) {
            route = quickPopup.shownRoute();
        } else if (quickPopup != null && opened != null) {
            route = quickPopup.hoveredRoute();
        }

        if (Objects.equals(opened, highlight.opened) && Objects.equals(route, highlight.route)) {
            return;
        }

        highlight.opened = opened;
        highlight.route = route;
        rebuild();
    }

    // Loadouts

    private void toggleLoadouts() {
        loadoutsShown = !loadoutsShown;

        if (loadoutsShown) {
            if (loadoutsX < 0) {
                loadoutPanel.setBounds(48, 60, loadoutPanel.getWidth(), loadoutPanel.getHeight());
            }

            TerritorySession.readLoadouts();
        } else {
            stopPicking();
        }

        loadoutPanel.setVisible(loadoutsShown);
    }

    private void editLoadout(TerritorySession.Loadout loadout) {
        if (!loadoutPopup.isVisible() && loadoutPopupX < 0) {
            loadoutPopup.setBounds(loadoutPanel.getX() + loadoutPanel.getWidth() + 4, loadoutPanel.getY(),
                    loadoutPopup.getWidth(), loadoutPopup.getHeight());
        }

        TerritorySession.openLoadout(loadout.name());
        loadoutPopup.update();
        loadoutPopup.setVisible(true);
    }

    private void startPicking(TerritorySession.Loadout loadout) {
        if (picking == null || !picking.name().equals(loadout.name())) {
            picked.clear();
        }

        picking = loadout;
    }

    private String pickingName() {
        if (picking == null) {
            return "";
        }

        return picking.name();
    }

    private void applyPicked() {
        if (picking == null || picked.isEmpty()) {
            return;
        }

        TerritorySession.applyLoadout(picking.name(), new ArrayList<>(picked));
        stopPicking();
    }

    private void clearPicked() {
        picked.clear();
    }

    private void stopPicking() {
        picking = null;
        picked.clear();
    }

    private void onMapSelect(String id) {
        if (previewPanel != null && previewPanel.editingClaim() && id != null) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            EconomyPreview.toggleClaim(id);

            return;
        }

        if (picking == null || id == null || !ownsByName(id)) {
            return;
        }

        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());

        if (!picked.remove(id)) {
            picked.add(id);
        }
    }

    private void updateLoadouts() {
        // The rank can arrive after the map opened, so the button follows it every frame
        boolean allowed = GuildProfile.canManageTerritories();

        if (allowed != loadoutsButton.isEnabled()) {
            if (allowed) {
                loadoutsButton.setItemIcon(GuildMapIcons.loadouts()).setHoverText(Text.literal("Territory loadouts"));
            } else {
                loadoutsButton.setItemIcon(new ItemStack(Items.BARRIER))
                        .setHoverText(Text.literal("Territory loadouts need the Strategist rank"));
            }

            loadoutsButton.setEnabled(allowed);
        }

        if (!allowed && loadoutsShown) {
            toggleLoadouts();
        }

        if (!allowed && loadoutPopup.isVisible()) {
            loadoutPopup.setVisible(false);
            TerritorySession.closeLoadout();
        }

        loadoutPanel.setVisible(loadoutsShown);
        loadoutPanel.picked(pickingName());

        if (loadoutsShown) {
            loadoutPanel.update();
            loadoutPanel.bounds(screenWidth, screenHeight);
            loadoutPanel.clampTo(screenWidth, screenHeight);
            loadoutsX = loadoutPanel.getX();
            loadoutsY = loadoutPanel.getY();
        }

        loadoutPopup.update();

        if (loadoutPopup.isVisible()) {
            loadoutPopup.bounds(screenWidth, screenHeight);
            loadoutPopup.clampTo(screenWidth, screenHeight);
            loadoutPopupX = loadoutPopup.getX();
            loadoutPopupY = loadoutPopup.getY();
        }

        selectionBar.setVisible(picking != null);
        int inset = 0;

        if (cfg().railAtBottom) {
            inset = RAIL_SLOT;
        }

        selectionBar.update(screenWidth, screenHeight, inset);

        if (highlight.picking != (picking != null)) {
            views = resolveVisible();
            highlight.selected = Set.copyOf(picked);
            highlight.picking = picking != null;
            rebuild();
        } else if (picked.size() != highlight.selected.size() || !highlight.selected.containsAll(picked)) {
            // A pick only changes the selection and the picking fill
            highlight.selected = Set.copyOf(picked);
            MapScene.rebuildSelection(map, views, highlight);
        }
    }

    /** Double click on an own territory opens its popup beside it, or switches the open popup to it */
    private void openQuickPopup() {
        if (picking != null) {
            return;
        }

        TerritoryView t = territoryAt(map.toWorldX(lastMouseX), map.toWorldZ(lastMouseY));

        // A preview can also edit territories it added to the claim, which have no menu in game
        boolean previewOnly = t != null && EconomyPreview.active() && EconomyPreview.added().contains(t.name());

        if (t == null || !previewOnly && (!GuildProfile.isKnown() || !GuildProfile.owns(t))) {
            return;
        }

        if (!quickPopup.isVisible()) {
            int x = Math.round(map.toScreenX(t.area().centerX())) + 24;
            int y = Math.round(map.toScreenY(t.area().centerZ())) - 40;
            quickPopup.setBounds(x, y, quickPopup.getWidth(), quickPopup.getHeight());
        }

        if (previewOnly) {
            TerritorySession.openPreview(t.name());
        } else {
            TerritorySession.open(t.name());
        }

        quickPopup.update();
        quickPopup.setVisible(true);
        quickPopup.clampTo(screenWidth, screenHeight);
    }

    /** The territory popup's usage button: hides or brings back the territory usage, or the main popup when it is open */
    private void toggleTerritoryUsage() {
        if (usageShown) {
            territoryUsageDismissed = true;
            usagePanel.close();

            return;
        }

        territoryUsageDismissed = !territoryUsageDismissed;
    }

    /** With the main usage popup closed, the open territory's usage gets a small popup of its own */
    private void updateTerritoryUsage() {
        boolean want = quickPopup.isVisible() && !usageShown && !territoryUsageDismissed;

        if (want && !territoryUsage.isVisible() && territoryUsageX < 0) {
            territoryUsage.setBounds(quickPopup.getX() + quickPopup.getWidth() + 4, quickPopup.getY(),
                    territoryUsage.getWidth(), territoryUsage.getHeight());
        }

        territoryUsage.setVisible(want);

        if (!want) {
            return;
        }

        territoryUsage.update();
        territoryUsage.bounds(screenWidth, screenHeight);
        territoryUsage.clampTo(screenWidth, screenHeight);
        territoryUsageX = territoryUsage.getX();
        territoryUsageY = territoryUsage.getY();
    }

    private boolean overUsage(double mx, double my) {
        if (loadoutPanel != null && loadoutPanel.isVisible() && loadoutPanel.contains((int) mx, (int) my)) {
            return true;
        }

        if (calculator != null && calculator.isVisible() && calculator.contains((int) mx, (int) my)) {
            return true;
        }

        if (previewPanel != null && previewPanel.isVisible() && previewPanel.contains((int) mx, (int) my)) {
            return true;
        }

        if (guidePanel != null && guidePanel.isVisible() && guidePanel.contains((int) mx, (int) my)) {
            return true;
        }

        if (stashPanel != null && stashPanel.isVisible() && stashPanel.contains((int) mx, (int) my)) {
            return true;
        }


        if (loadoutPopup != null && loadoutPopup.isVisible() && loadoutPopup.contains((int) mx, (int) my)) {
            return true;
        }

        if (selectionBar != null && selectionBar.isVisible() && selectionBar.contains((int) mx, (int) my)) {
            return true;
        }

        if (territoryUsage != null && territoryUsage.isVisible() && territoryUsage.contains((int) mx, (int) my)) {
            return true;
        }

        if (quickPopup != null && quickPopup.isVisible() && quickPopup.contains((int) mx, (int) my)) {
            return true;
        }

        if (indexDialog != null && indexDialog.isVisible() && indexDialog.contains((int) mx, (int) my)) {
            return true;
        }

        if (stallDialog != null && stallDialog.isVisible() && stallDialog.contains((int) mx, (int) my)) {
            return true;
        }

        if (usageMenu != null && usageMenu.isVisible() && usageMenu.contains((int) mx, (int) my)) {
            return true;
        }

        if (moreMenu != null && moreMenu.isVisible() && moreMenu.contains((int) mx, (int) my)) {
            return true;
        }

        return usagePanel != null && usagePanel.isVisible() && usagePanel.contains((int) mx, (int) my);
    }

    private void buildTickTimer() {
        tickBox = LayoutBox.row().margin(3, 8).align(LayoutBox.Align.CENTER)
                .panel(UiTheme.withAlpha(UiTheme.PANEL, 0x8C), UiTheme.withAlpha(UiTheme.BORDER, 0xB0));
        tickLabel = new TextLabel("Tick --").tooltip(List.of(Text.literal("Seconds until the next resource tick")));
        tickBox.add(tickLabel,
                TIMER_WIDTH - 16, 1);
        addRoot(tickBox);
        layoutRail();
    }

    private void layoutRail() {
        boolean bottom = cfg().railAtBottom;

        if (rail != null) {
            int top = RAIL_MARGIN;

            if (bottom) {
                top = screenHeight - RAIL_SLOT + RAIL_MARGIN;
            }

            rail.setBounds(RAIL_MARGIN, top, screenWidth - RAIL_MARGIN * 2, RAIL_HEIGHT);

            if (moreButton != null) {
                fitRail();
            }

            rail.layout();
        }

        if (tickBox != null) {
            int top = screenHeight - TIMER_HEIGHT - 10;

            if (bottom) {
                top -= RAIL_SLOT;
            }

            tickBox.setBounds(screenWidth - TIMER_WIDTH - 10, top, TIMER_WIDTH, TIMER_HEIGHT);
            tickBox.layout();
        }
    }

    private boolean overRail(double my) {
        if (cfg().railAtBottom) {
            return my >= screenHeight - RAIL_SLOT;
        }

        return my <= RAIL_SLOT;
    }

    // Per-frame work

    private float opacity() {
        if (!fadesOpen()) {
            if (closing) {
                return 0;
            }

            return 1;
        }

        float t = Math.clamp((System.nanoTime() - phaseSince) / 1e9f / FADE_SECONDS, 0f, 1f);
        float eased = 1 - (1 - t) * (1 - t);

        if (closing) {
            return 1 - eased;
        }

        return eased;
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float opacity = opacity();

        if (closing && opacity <= 0) {
            super.close();

            return;
        }

        if (cfg().dimBackground) {
            int alpha = Math.round(255 * cfg().dimAmount * opacity);
            ctx.fill(0, 0, width, height, alpha << 24);
        }
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float delta) {
        MinecraftClient client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = 0;

        if (lastFrame != 0) {
            dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        }

        lastFrame = now;

        if (map.getWidth() != screenWidth || map.getHeight() != screenHeight) {
            map.setBounds(0, 0, screenWidth, screenHeight);
            layoutRail();
        }

        float opacity = opacity();
        map.opacity(opacity).animate(animated());

        if (now - lastRefresh > 1_000_000_000L) {
            lastRefresh = now;
            TerritoryState.refresh(10_000);
        }

        if (now - lastScan > 2_000_000_000L && client.world != null) {
            lastScan = now;
            TerritoryAdvancements.scanIntoStore(client);
        }

        MapTiles.INSTANCE.register(client, 2);
        updateLabelFlip(client);
        updatePlayerPointer(client);
        updateHover(mouseX, mouseY, dt);
        refreshTimers();
        refreshScene();
        updateTickTimer();

        updateUsageMenu(mouseX, mouseY);
        updateMoreMenu(mouseX, mouseY);
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        if (quickPopup != null) {
            quickPopup.update();
            quickPopup.bounds(screenWidth, screenHeight);
            quickPopup.clampTo(screenWidth, screenHeight);
            quickX = quickPopup.getX();
            quickY = quickPopup.getY();
            stallDialog.update(screenWidth, screenHeight);

            if (calculator.isVisible()) {
                calculator.bounds(screenWidth, screenHeight);
                calculator.clampTo(screenWidth, screenHeight);
                calculatorX = calculator.getX();
                calculatorY = calculator.getY();
            }

            updatePreview();
            indexDialog.update(screenWidth, screenHeight, stallDialog.isVisible());
            updateTerritoryUsage();
            updateRouteHighlight();
            updateLoadouts();
        }

        if (usagePanel != null) {
            // The window can shrink under it, so it is pulled back inside every frame
            usagePanel.bounds(screenWidth, screenHeight);
            usagePanel.clampTo(screenWidth, screenHeight);
            usagePanel.update();
            usageX = usagePanel.getX();
            usageY = usagePanel.getY();
            usageWidth = usagePanel.getWidth();
            usageHeight = usagePanel.getHeight();
        }
    }

    private void updatePreview() {
        if (previewPanel.isVisible()) {
            previewPanel.update();
            previewPanel.bounds(screenWidth, screenHeight);
            previewPanel.clampTo(screenWidth, screenHeight);
            previewX = previewPanel.getX();
            previewY = previewPanel.getY();
        }

        if (stashPanel.isVisible()) {
            stashPanel.update();
            stashPanel.bounds(screenWidth, screenHeight);
            stashPanel.clampTo(screenWidth, screenHeight);
            stashX = stashPanel.getX();
            stashY = stashPanel.getY();
        }

        boolean previewActive = EconomyPreview.active();
        previewButton.setSelected(previewShown || previewActive);
        stashButton.setSelected(stashShown);

        if (guidePanel.isVisible()) {
            guidePanel.clampTo(screenWidth, screenHeight);
            guideX = guidePanel.getX();
            guideY = guidePanel.getY();
        }

        guideButton.setSelected(guideShown);
        loadoutsButton.setSelected(loadoutsShown && loadoutsButton.isEnabled());
        usageButton.setSelected(usageShown);
        calculatorButton.setSelected(calculatorShown);

        if (previewWasActive && !previewActive) {
            String open = TerritorySession.territory();

            if (open != null && !EconomyPreview.owned(open) && quickPopup.isVisible()) {
                quickPopup.close();
            }

            views = resolveVisible();
            rebuild();
        }

        previewWasActive = previewActive;
        int top = RAIL_SLOT + 4;

        if (cfg().railAtBottom) {
            top = 8;
        }

        hqStorage.update(8, top, cfg().showHqStorage);
        boolean wantAll = previewPanel.editingClaim();

        if (wantAll != claimViews) {
            claimViews = wantAll;
            views = resolveVisible();
            rebuild();
        }

        long previewKey = ((long) EconomyPreview.version() * 31 + GuildProfile.version()) * 2 + (previewActive ? 1 : 0);

        if (previewKey == previewKeySeen) {
            return;
        }

        previewKeySeen = previewKey;
        Set<String> added = Set.of();
        Set<String> removed = Set.of();

        if (EconomyPreview.active()) {
            added = Set.copyOf(EconomyPreview.added());
            removed = Set.copyOf(EconomyPreview.removed());
        }

        String signature = EconomyPreview.mapSignature();

        if (!added.equals(highlight.claimAdded) || !removed.equals(highlight.claimRemoved) || !signature.equals(previewMap)) {
            highlight.claimAdded = added;
            highlight.claimRemoved = removed;
            previewMap = signature;
            views = resolveVisible();
            rebuild();
        }
    }

    private void updateTickTimer() {
        double remaining = GuildProfile.resourceTickRemaining();
        String text = "Tick --";

        if (remaining >= 0) {
            text = "Tick " + (int) Math.ceil(remaining) + "s";
        }

        if (!text.equals(tickText)) {
            tickText = text;
            tickLabel.text(text);
        }
    }

    @Override
    protected void drawForeground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ui.updateContext(ctx, 1.0, 0, 0);

        try {
            MapTooltip.render(ctx, ui, tipName, tipLines, screenWidth, tipAlpha * opacity());
            // Rail buttons are ThemedButtons, which keep their text tooltip in their own slot
            MapTooltipBox tooltip = MapTooltipBox.take();
            List<Text> buttonTooltip = ThemedButton.takePendingTooltip();

            if (buttonTooltip == null && usagePanel != null) {
                buttonTooltip = usagePanel.hoveredTooltip();
            }

            if (buttonTooltip == null && territoryUsage != null) {
                buttonTooltip = territoryUsage.hoveredTooltip();
            }

            if (buttonTooltip == null && loadoutPanel != null) {
                buttonTooltip = loadoutPanel.hoveredTooltip();
            }

            if (buttonTooltip == null && calculator != null) {
                buttonTooltip = calculator.hoveredTooltip();
            }

            if (buttonTooltip == null && previewPanel != null) {
                buttonTooltip = previewPanel.hoveredTooltip();
            }

            if (buttonTooltip == null && stashPanel != null) {
                buttonTooltip = stashPanel.hoveredTooltip();
            }

            if (tooltip == null && buttonTooltip != null) {
                tooltip = MapTooltipBox.of(buttonTooltip);
            }

            if (tooltip == null) {
                tooltip = throughputShares(mouseX, mouseY);
            }

            if (tooltip != null) {
                tooltip.render(ctx, ui, mouseX, mouseY, screenWidth, screenHeight);
            }
        } finally {
            ui.updateContext(ctx, scaleFactor, xStart, yStart);
        }
    }

    /** In Throughput mode, whose resources cross the hovered territory, beside the pointer */
    private MapTooltipBox throughputShares(int mouseX, int mouseY) {
        String hovered = map.hoveredId();

        if (!"Throughput".equals(cfg().colorMode) || hovered == null || overRail(mouseY) || overUsage(mouseX, mouseY)) {
            return null;
        }

        List<TerritoryThroughput.Share> shares = TerritoryThroughput.shares(hovered);

        if (shares.isEmpty()) {
            return null;
        }

        List<Text> lines = new ArrayList<>();
        double other = 0;

        for (int i = 0; i < shares.size(); i++) {
            TerritoryThroughput.Share s = shares.get(i);

            // The three biggest guilds in full, the rest together
            if (i >= SHARE_GUILDS) {
                other += s.fraction();

                continue;
            }

            if (!lines.isEmpty()) {
                lines.add(Text.literal(" "));
            }

            lines.add(Text.literal(s.guild() + " [" + s.tag() + "]").withColor(s.color()));

            for (String[] r : SHARE_RESOURCES) {
                long flow = s.resources().getOrDefault(r[0], 0L);

                if (flow <= 0) {
                    continue;
                }

                lines.add(Text.literal(" • ").withColor(0xAAAAAA)
                        .append(Text.literal(r[2] + " " + r[1] + " ").withColor(Integer.parseInt(r[3], 16)))
                        .append(Text.literal(TerritoryThroughput.rate(flow) + " ").withColor(0xFFFFFF))
                        .append(Text.literal("(" + percent((double) flow / Math.max(1, s.total())) + ")").withColor(0xAAAAAA)));
            }
        }

        if (other > 0) {
            lines.add(Text.literal(" "));
            lines.add(Text.literal("Other ").withColor(0xAAAAAA).append(Text.literal(percent(other)).withColor(0xFFFFFF)));
        }

        return MapTooltipBox.of(lines);
    }

    private static final int SHARE_GUILDS = 3;
    // Type, name, symbol, colour
    private static final String[][] SHARE_RESOURCES = {
            {"EMERALDS", "Emeralds", "²", "55FF55"},
            {"ORE", "Ore", "Ⓑ", "FFFFFF"},
            {"WOOD", "Wood", "Ⓒ", "FFAA00"},
            {"FISH", "Fish", "Ⓚ", "55FFFF"},
            {"CROPS", "Crops", "Ⓙ", "FFFF55"},
    };

    private static String percent(double fraction) {
        if (fraction > 0 && fraction < 0.005) {
            return "<1%";
        }

        return Math.round(fraction * 100) + "%";
    }

    private void settingsChanged() {
        WynnExtrasConfig.save();
        builtSettings++;

        if (filterButton != null) {
            filterButton.setSelected(cfg().onlyMyGuild);
        }

    }

    /** Holding Ctrl flips between territory names and guild tags until released */
    private void updateLabelFlip(MinecraftClient client) {
        long handle = client.getWindow().getHandle();
        boolean down = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;

        if (down == flipLabels) {
            return;
        }

        flipLabels = down;
        rebuild();
    }

    private void updatePlayerPointer(MinecraftClient client) {
        var player = client.player;

        if (player != null && cfg().showPlayer) {
            map.pointer(player.getX(), player.getZ(), player.getYaw(), true);
        } else {
            map.pointer(0, 0, 0, false);
        }
    }

    /** Refreshes only the timer layers once a second, or when a chat message changes a timer */
    private void refreshTimers() {
        if (!cfg().showTimers || views.isEmpty()) {
            return;
        }

        long now = System.nanoTime();
        int chat = GuildWarTimers.version();

        if (now - lastTimerBuild < 1_000_000_000L && chat == timerChatVersion) {
            return;
        }

        lastTimerBuild = now;
        timerChatVersion = chat;
        String signature = MapScene.cooldownSignature(views);
        boolean active = !signature.isEmpty() || !GuildWarTimers.activeAttacks(Instant.now()).isEmpty();
        boolean outlinesChanged = !signature.equals(cooldownSig);

        if (!active && !timersDrawn && !outlinesChanged) {
            return;
        }

        MapScene.buildDynamic(map, views, Math.max(map.zoom(), 0.001), MapScene.tagMode(flipLabels), outlinesChanged);
        cooldownSig = signature;
        timersDrawn = active;
    }

    private int lastSettings = -1;

    private void refreshScene() {
        boolean storeChanged = TerritoryStore.INSTANCE.version() != builtStore || MapTiles.INSTANCE.version() != builtTiles
                || GuildProfile.version() != builtGuild
                || ("Throughput".equals(cfg().colorMode) || "Importance".equals(cfg().colorMode)) && RouteIndex.revision() != builtRoutes;
        boolean settingsChanged = builtSettings != lastSettings;
        long now = System.nanoTime();

        if (!storeChanged && !settingsChanged) {
            refreshLabelsForZoom(now);

            return;
        }

        if (settingsChanged) {
            int labelIndex = 1;

            if (cfg().labelTags) {
                labelIndex = 0;
            }

            MapTiles.INSTANCE.want(MapTiles.Style.of(cfg().style));
            labelSwitch.select(labelIndex, false);
            modeSwitch.select(MapScene.colorModeIndex(), false);
            layoutRail();
        }

        if (!settingsChanged && now - lastBuild < 250_000_000L) {
            return;
        }

        views = resolveVisible();
        rebuild();
    }

    private void refreshLabelsForZoom(long now) {
        double zoom = map.zoom();

        if (zoom <= 0 || Math.abs(zoom - builtZoom) / builtZoom < 0.02 || now - lastBuild < 200_000_000L) {
            return;
        }

        // Timers are placed by zoom too, and there are few of them
        if (timersDrawn) {
            MapScene.rebuildTimers(map, views, zoom);
        }

        boolean tagMode = MapScene.tagMode(flipLabels);
        int signature = MapScene.labelSignature(views, zoom, tagMode);

        if (signature == builtLabels) {
            return;
        }

        MapScene.rebuildLabels(map, views, zoom, tagMode);
        builtLabels = signature;
        builtZoom = zoom;
        lastBuild = System.nanoTime();
    }

    private void rebuild() {
        double zoom = Math.max(map.zoom(), 0.001);
        boolean tagMode = MapScene.tagMode(flipLabels);
        MapScene.build(map, MapTiles.INSTANCE.tiles(MapTiles.Style.of(cfg().style)), views, zoom, tagMode, MARKERS, highlight);
        builtStore = TerritoryStore.INSTANCE.version();
        builtGuild = GuildProfile.version();
        builtRoutes = RouteIndex.revision();
        builtTiles = MapTiles.INSTANCE.version();
        lastSettings = builtSettings;
        builtLabels = MapScene.labelSignature(views, zoom, tagMode);
        builtZoom = zoom;
        lastBuild = lastTimerBuild = System.nanoTime();
        cooldownSig = MapScene.cooldownSignature(views);
        timerChatVersion = GuildWarTimers.version();
        timersDrawn = !cooldownSig.isEmpty() || !GuildWarTimers.activeAttacks(Instant.now()).isEmpty();
    }

    private enum AreaMode { NONE, LOADOUT, CLAIM }

    private static final double AREA_COVERAGE = 0.5;
    private static final int AREA_SELECT = 0xFF64FF64, AREA_DESELECT = 0xFFFF6464;

    private AreaMode areaMode() {
        if (previewPanel != null && previewPanel.editingClaim()) {
            return AreaMode.CLAIM;
        }

        if (picking != null) {
            return AreaMode.LOADOUT;
        }

        return AreaMode.NONE;
    }

    private boolean areaChanges(AreaMode mode, String name, boolean deselect) {
        boolean in;

        if (mode == AreaMode.CLAIM) {
            in = EconomyPreview.inClaim(name);
        } else {
            if (!ownsByName(name)) {
                return false;
            }

            in = picked.contains(name);
        }

        return in == deselect;
    }

    private final class AreaSelect extends julianh06.wynnextras.utils.UI.Widget {
        private boolean dragging, deselect;
        private AreaMode mode = AreaMode.NONE;
        private double startX, startY, endX, endY;
        private List<TerritoryView> covered = List.of();

        AreaSelect() {
            super(0, 0, 0, 0);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            AreaMode current = areaMode();

            if (current == AreaMode.NONE || !MinecraftUtils.isControlDown() || overRail(my)
                    || button != GLFW.GLFW_MOUSE_BUTTON_LEFT && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                return false;
            }

            dragging = true;
            mode = current;
            deselect = button == GLFW.GLFW_MOUSE_BUTTON_RIGHT;
            startX = endX = mx;
            startY = endY = my;
            covered = List.of();

            return true;
        }

        @Override
        public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
            if (!dragging) {
                return false;
            }

            endX = mx;
            endY = my;
            covered = cover();

            return true;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            if (!dragging) {
                return false;
            }

            dragging = false;
            endX = mx;
            endY = my;
            List<String> names = new ArrayList<>();

            for (TerritoryView t : cover()) {
                names.add(t.name());
            }

            covered = List.of();

            if (names.isEmpty() || areaMode() != mode || !MinecraftUtils.isControlDown()) {
                return true;
            }

            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());

            if (mode == AreaMode.CLAIM) {
                EconomyPreview.setClaim(names, !deselect);
            } else if (deselect) {
                names.forEach(picked::remove);
            } else {
                picked.addAll(names);
            }

            return true;
        }

        /** Territories mostly inside the box that the drag would change */
        private List<TerritoryView> cover() {
            double left = Math.min(startX, endX), right = Math.max(startX, endX);
            double top = Math.min(startY, endY), bottom = Math.max(startY, endY);
            List<TerritoryView> out = new ArrayList<>();

            if (right - left < 2 || bottom - top < 2) {
                return out;
            }

            for (TerritoryView t : views) {
                Bounds b = t.area();
                double x1 = map.toScreenX(Math.min(b.x1(), b.x2())), x2 = map.toScreenX(Math.max(b.x1(), b.x2()));
                double y1 = map.toScreenY(Math.min(b.z1(), b.z2())), y2 = map.toScreenY(Math.max(b.z1(), b.z2()));
                double size = (x2 - x1) * (y2 - y1);
                double overlap = Math.max(0, Math.min(x2, right) - Math.max(x1, left))
                        * Math.max(0, Math.min(y2, bottom) - Math.max(y1, top));

                if (size > 0 && overlap / size >= AREA_COVERAGE && areaChanges(mode, t.name(), deselect)) {
                    out.add(t);
                }
            }

            return out;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return false;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            if (!dragging) {
                return;
            }

            // The drag ends if Ctrl is let go or the mode it started in goes away
            if (areaMode() != mode || !MinecraftUtils.isControlDown()) {
                dragging = false;
                covered = List.of();

                return;
            }

            int color = AREA_SELECT;

            if (deselect) {
                color = AREA_DESELECT;
            }

            for (TerritoryView t : covered) {
                Bounds b = t.area();
                float x1 = map.toScreenX(Math.min(b.x1(), b.x2())), x2 = map.toScreenX(Math.max(b.x1(), b.x2()));
                float y1 = map.toScreenY(Math.min(b.z1(), b.z2())), y2 = map.toScreenY(Math.max(b.z1(), b.z2()));
                ui.fill(x1, y1, x2, y2, UiTheme.withAlpha(color, 0x60));
            }

            float left = (float) Math.min(startX, endX), right = (float) Math.max(startX, endX);
            float top = (float) Math.min(startY, endY), bottom = (float) Math.max(startY, endY);
            ui.fill(left, top, right, bottom, UiTheme.withAlpha(color, 0x32));
            ui.fill(left, top, right, top + 2, UiTheme.withAlpha(color, 0xC8));
            ui.fill(left, bottom - 2, right, bottom, UiTheme.withAlpha(color, 0xC8));
            ui.fill(left, top + 2, left + 2, bottom - 2, UiTheme.withAlpha(color, 0xC8));
            ui.fill(right - 2, top + 2, right, bottom - 2, UiTheme.withAlpha(color, 0xC8));
        }
    }

    /** All territories, or (filter on, guild known) only the player's guild's */
    private List<TerritoryView> resolveVisible() {
        List<TerritoryView> all = TerritoryStore.INSTANCE.resolve();
        boolean preview = EconomyPreview.active();

        // A running preview shows its claim under the player's guild until it is turned off
        if (preview) {
            all = EconomyPreview.simulate(all);
        }

        // While picking territories for a loadout only the guild's own are shown
        if (!cfg().onlyMyGuild && picking == null || !GuildProfile.isKnown() || claimViews) {
            return all;
        }

        Set<String> dropped = Set.of();

        if (preview) {
            dropped = EconomyPreview.removed();
        }

        Set<String> gone = dropped;

        return all.stream().filter(t -> GuildProfile.owns(t) && !gone.contains(t.name())).toList();
    }

    /** Own territories, or any territory while the guild is still unknown so the hover highlight keeps working */
    private boolean ownedByPlayer(TerritoryView t) {
        if (t == null) {
            return false;
        }

        if (!GuildProfile.isKnown()) {
            return true;
        }

        return GuildProfile.owns(t);
    }

    // Hover

    private TerritoryView territoryAt(double worldX, double worldZ) {
        if (!cfg().showTerritories) {
            return null;
        }

        TerritoryView best = null;
        long bestArea = Long.MAX_VALUE;

        for (TerritoryView t : views) {
            Bounds a = t.area();

            if (!a.contains(worldX, worldZ)) {
                continue;
            }

            // Overlapping territories: the smaller one is the more specific hit
            long area = (long) a.width() * a.height();

            if (area < bestArea) {
                best = t;
                bestArea = area;
            }
        }

        return best;
    }

    private void updateHover(int mouseX, int mouseY, float dt) {
        TerritoryView target = null;

        if (!closing && !overRail(mouseY) && !overUsage(mouseX, mouseY) && !map.isDragging()) {
            target = territoryAt(map.toWorldX(mouseX), map.toWorldZ(mouseY));
        }

        String name = null;

        if (target != null) {
            name = target.name();
        }

        String lit = null;

        if (ownedByPlayer(target)) {
            lit = name;
        }

        if (quickPopup != null && quickPopup.hoveredRouteTerritory() != null) {
            lit = quickPopup.hoveredRouteTerritory();
        }

        animateHighlight(lit, dt);

        long now = System.nanoTime();

        if (!Objects.equals(name, hoverName)) {
            hoverName = name;

            if (target != null) {
                showTip(target, now);
            }
        } else if (target != null && now - lastTipRefresh > 500_000_000L) {
            // Live data: resources and time held change while the box stays open
            showTip(target, now);
        }

        float step = 1;

        if (animated()) {
            step = dt / MapTooltip.FADE_SECONDS;
        }

        if (hoverName != null) {
            tipAlpha = Math.min(1, tipAlpha + step);
        } else {
            tipAlpha = Math.max(0, tipAlpha - step);
        }
    }

    private void showTip(TerritoryView t, long now) {
        tipLines = MapTooltip.build(t);
        tipName = t.name();
        lastTipRefresh = now;
    }

    /** Fades the lit-up territory in, and out before moving to the next one */
    private void animateHighlight(String want, float dt) {
        double step = 1;

        if (animated()) {
            step = dt / 0.14;
        }

        String name = highlight.name;
        double level = highlight.level;

        if (name != null && name.equals(want)) {
            level = Math.min(1, level + step);
        } else if (name != null) {
            level = Math.max(0, level - step);
        }

        if (level <= 0 || name == null) {
            name = want;

            if (want == null) {
                level = 0;
            } else {
                level = Math.min(1, step);
            }
        }

        if (Objects.equals(name, highlight.name) && Math.abs(level - highlight.level) < 0.001) {
            return;
        }

        highlight.name = name;
        highlight.level = level;
        rebuild();
    }

    // Markers

    /** Right click sets a marker (shift keeps the existing ones; clicking a marker removes it) */
    private void onMapRightClick(double worldX, double worldZ) {
        MinecraftClient client = MinecraftClient.getInstance();
        double reach = 8 / Math.max(map.zoom(), 0.001);
        int existing = -1;

        for (int i = 0; i < MARKERS.size(); i++) {
            MapScene.Marker m = MARKERS.get(i);

            if (Math.abs(m.x() - worldX) <= reach && Math.abs(m.z() - worldZ) <= reach) {
                existing = i;

                break;
            }
        }

        if (existing >= 0) {
            MARKERS.remove(existing);
        } else {
            if (!isShiftDown(client)) {
                MARKERS.clear();
            }

            TerritoryView t = territoryAt(worldX, worldZ);
            String name = null;

            if (t != null) {
                name = t.name();
            }

            MARKERS.add(new MapScene.Marker((int) Math.floor(worldX), (int) Math.floor(worldZ), name));
        }

        client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f));
        rebuild();
    }

    private static boolean isShiftDown(MinecraftClient client) {
        long handle = client.getWindow().getHandle();

        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }
}
