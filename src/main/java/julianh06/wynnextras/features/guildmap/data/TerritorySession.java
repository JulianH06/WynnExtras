package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.utils.containernav.ContainerNavigation;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.ContainerSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.ItemSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigationRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TerritorySession {
    public record QuickAction(String id, String label, boolean bonus, String menuName, int group) {}
    public record Route(String tax, boolean fastest, boolean closed, List<String> path) {}
    public record Taxes(int tax, int ally) {}

    public enum Status { IDLE, WORKING, STALLED }

    public static final int GROUP_TOWER = 0, GROUP_TOWER_BONUS = 1, GROUP_TERRITORY_BONUS = 2, GROUP_RESOURCE_BONUS = 3;
    public static final int TAX_MIN = 5, TAX_MAX = 70;

    public static final List<QuickAction> ACTIONS = List.of(
            new QuickAction("damage", "Damage", false, "Damage", GROUP_TOWER),
            new QuickAction("attack", "Attack", false, "Attack", GROUP_TOWER),
            new QuickAction("health", "Health", false, "Health", GROUP_TOWER),
            new QuickAction("defence", "Defence", false, "Defence", GROUP_TOWER),
            new QuickAction("minions", "Stronger Minions", true, "Stronger Minions", GROUP_TOWER_BONUS),
            new QuickAction("multi", "Tower Multi-Attacks", true, "Tower Multi-Attack", GROUP_TOWER_BONUS),
            new QuickAction("aura", "Tower Aura", true, "Tower Aura", GROUP_TOWER_BONUS),
            new QuickAction("volley", "Tower Volley", true, "Tower Volley", GROUP_TOWER_BONUS),
            new QuickAction("gathering_xp", "Gathering Experience", true, "Gathering Experience", GROUP_TERRITORY_BONUS),
            new QuickAction("mob_xp", "Mob Experience", true, "Mob Experience", GROUP_TERRITORY_BONUS),
            new QuickAction("mob_damage", "Mob Damage", true, "Mob Damage", GROUP_TERRITORY_BONUS),
            new QuickAction("pvp_damage", "PvP Damage", true, "PvP Damage", GROUP_TERRITORY_BONUS),
            new QuickAction("xp_seeking", "XP Seeking", true, "XP Seeking", GROUP_TERRITORY_BONUS),
            new QuickAction("tome_seeking", "Tome Seeking", true, "Tome Seeking", GROUP_TERRITORY_BONUS),
            new QuickAction("emerald_seeking", "Emerald Seeking", true, "Emerald Seeking", GROUP_TERRITORY_BONUS),
            new QuickAction("resource_storage", "Larger Resource Storage", true, "Larger Resource Storage", GROUP_RESOURCE_BONUS),
            new QuickAction("emerald_storage", "Larger Emerald Storage", true, "Larger Emerald Storage", GROUP_RESOURCE_BONUS),
            new QuickAction("efficient_resources", "Efficient Resources", true, "Efficient Resource", GROUP_RESOURCE_BONUS),
            new QuickAction("efficient_emeralds", "Efficient Emeralds", true, "Efficient Emerald", GROUP_RESOURCE_BONUS),
            new QuickAction("resource_rate", "Resource Rate", true, "Resource Rate", GROUP_RESOURCE_BONUS),
            new QuickAction("emerald_rate", "Emerald Rate", true, "Emerald Rate", GROUP_RESOURCE_BONUS));

    private enum Place { CLOSED, TERRITORIES, TERRITORY, TOWER, BONUS, LOADOUTS, SELECT, LOADOUT_EDIT, LOADOUT_TOWER, LOADOUT_BONUS }

    private sealed interface Op permits Load, Level, Style, Borders, SetTax, ReadLoadouts, ApplyLoadout, LoadLoadout, EditLoadout,
            LoadoutChat, DeleteLoadout, SetHq, SetLevel {}

    private record SetLevel(QuickAction action, int target) implements Op {}

    private static final int SET_LEVEL_CLICKS = 16;

    private record SetHq() implements Op {}

    private record LoadLoadout(String name) implements Op {}

    private record EditLoadout(String name, LoadoutState from, LoadoutState target) implements Op {}

    private enum Field { TITLE, DESCRIPTION, TAX, ALLY }

    private record LoadoutChat(String name, Field field, String value) implements Op {}

    private record DeleteLoadout(String name) implements Op {}

    public static final class LoadoutState {
        public String title = "";
        public String description = "";
        public final Map<String, Integer> levels = new HashMap<>();
        public boolean fastest;
        public boolean closed;
        public boolean routeKnown;
        public int tax = -1;
        public int ally = -1;

        LoadoutState copy() {
            LoadoutState c = new LoadoutState();
            c.title = title;
            c.description = description;
            c.levels.putAll(levels);
            c.fastest = fastest;
            c.closed = closed;
            c.routeKnown = routeKnown;
            c.tax = tax;
            c.ally = ally;

            return c;
        }

        boolean sameClicks(LoadoutState o) {
            return levels.equals(o.levels) && fastest == o.fastest && closed == o.closed;
        }

        boolean same(LoadoutState o) {
            return sameClicks(o) && title.equals(o.title) && description.equals(o.description) && tax == o.tax && ally == o.ally;
        }
    }

    public interface Values {
        int level(QuickAction action);

        int maxLevel(QuickAction action);

        void level(QuickAction action, int delta);

        Route route();

        void style(boolean fastest, boolean global);

        void borders(boolean closed, boolean global);

        Taxes taxes();

        void tax(boolean ally, int value, boolean all);
    }

    public static final Values TERRITORY_VALUES = new Values() {
        @Override
        public int level(QuickAction action) {
            return TerritorySession.level(action);
        }

        @Override
        public int maxLevel(QuickAction action) {
            return TerritorySession.maxLevel(action);
        }

        @Override
        public void level(QuickAction action, int delta) {
            TerritorySession.level(action, delta);
        }

        @Override
        public Route route() {
            return TerritorySession.route();
        }

        @Override
        public void style(boolean fastest, boolean global) {
            TerritorySession.style(fastest, global);
        }

        @Override
        public void borders(boolean closed, boolean global) {
            TerritorySession.borders(closed, global);
        }

        @Override
        public Taxes taxes() {
            return TerritorySession.taxes();
        }

        @Override
        public void tax(boolean ally, int value, boolean all) {
            TerritorySession.tax(ally, value, all);
        }
    };

    public static final Values LOADOUT_VALUES = new Values() {
        @Override
        public int level(QuickAction action) {
            if (loadoutDraft == null) {
                return 0;
            }

            return loadoutDraft.levels.getOrDefault(action.id(), 0);
        }

        @Override
        public int maxLevel(QuickAction action) {
            return TerritorySession.maxLevel(action);
        }

        @Override
        public void level(QuickAction action, int delta) {
            if (loadoutDraft == null) {
                return;
            }

            loadoutDraft.levels.put(action.id(), Math.clamp(level(action) + delta, 0, maxLevel(action)));
            changed();
        }

        @Override
        public Route route() {
            if (loadoutDraft == null || !loadoutDraft.routeKnown) {
                return null;
            }

            return new Route("", loadoutDraft.fastest, loadoutDraft.closed, List.of());
        }

        @Override
        public void style(boolean fastest, boolean global) {
            if (loadoutDraft != null) {
                loadoutDraft.fastest = fastest;
                changed();
            }
        }

        @Override
        public void borders(boolean closed, boolean global) {
            if (loadoutDraft != null) {
                loadoutDraft.closed = closed;
                changed();
            }
        }

        @Override
        public Taxes taxes() {
            if (loadoutDraft == null) {
                return new Taxes(-1, -1);
            }

            return new Taxes(loadoutDraft.tax, loadoutDraft.ally);
        }

        @Override
        public void tax(boolean ally, int value, boolean all) {
            if (loadoutDraft == null) {
                return;
            }

            if (ally) {
                loadoutDraft.ally = Math.clamp(value, TAX_MIN, TAX_MAX);
            } else {
                loadoutDraft.tax = Math.clamp(value, TAX_MIN, TAX_MAX);
            }

            changed();
        }
    };

    public static final int TITLE_MAX = 20, DESCRIPTION_MAX = 140;

    private record ReadLoadouts() implements Op {}

    private record ApplyLoadout(String name, List<String> territories) implements Op {}

    /** A saved loadout from the Territory Loadouts menu: its description and hourly cost lines */
    public record Loadout(String name, List<String> description, List<String> cost) {}

    // Loadout entries belong to no territory; this key never matches a territory name
    private static final String LOADOUTS = "\u0000loadouts";

    private record Load() implements Op {}

    private record Level(QuickAction action, int delta) implements Op {}

    private record Style(boolean fastest, boolean global) implements Op {}

    private record Borders(boolean closed, boolean global) implements Op {}

    private record SetTax(boolean ally, int value, boolean all) implements Op {}

    private static final class Entry {
        final String territory;
        final Op op;
        int clicks;
        // Loadout apply: territories still to tick in Select Territories, and whether the menu was restarted once
        List<String> left = new ArrayList<>();
        boolean restarted;
        // Loadout editor: what was read, which level menus are done, and how far the double Update click got
        LoadoutState read;
        boolean towerDone;
        boolean bonusDone;
        int updates;
        int updateSlot = -1;
        int attempts;

        Entry(String territory, Op op) {
            this.territory = territory;
            this.op = op;
        }
    }

    /** {@code traversing} is on its way through this territory to the headquarters and takes no storage */
    public record ResourceLine(String type, long perHour, long stored, long capacity, long traversing) {}
    public record Resources(List<ResourceLine> lines, String bonus, String nextTier) {}

    private static List<Loadout> loadouts = List.of();
    private static final Map<String, Loadout> buildingLoadouts = new LinkedHashMap<>();
    private static boolean loadoutsRead;

    private static final class Known {
        final Map<String, Integer> levels = new HashMap<>();
        Route route;
        Taxes taxes = new Taxes(-1, -1);
        List<String> towerStats = List.of();
        Resources resources;
        // From the "Set as HQ" item: true when it says the territory "is set"; null until read
        Boolean hq;
    }

    private static final Pattern RESOURCE_PER_HOUR = Pattern.compile("^\\D*?(?<n>[+-]?\\d+) (?<t>Emeralds|Ore|Wood|Fish|Crops) per Hour");
    private static final Pattern RESOURCE_STORED = Pattern.compile("^\\D*?(?<s>\\d+)/(?<c>\\d+) stored(?:\\s*\\((?<t>\\d+) traversing\\))?");
    private static final Pattern TREASURY_BONUS = Pattern.compile("Treasury Generation Bonus:\\s*(?<v>.+)$");
    private static final Pattern NEXT_TIER = Pattern.compile("Next Tier in\\s*(?<v>.+)$");
    private static final Pattern LEVEL = Pattern.compile("\\[Lv\\.?\\s*(?<n>\\d+)]");
    private static final Pattern PERCENT = Pattern.compile("(?<n>\\d+)\\s*%");
    private static final Pattern TAX_PROMPT = Pattern.compile("^\\W*type\\b.*\\bin chat", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVEL_LOOSE = Pattern.compile("(?:Lv\\.?|Level:?)\\s*(?<n>\\d+)", Pattern.CASE_INSENSITIVE);
    private static final int TOWER_MAX_LEVEL = 11;
    private static final Duration STEP_TIMEOUT = Duration.ofSeconds(4);
    private static final long WATCHDOG_NANOS = 10_000_000_000L;
    private static final long TAX_PROMPT_NANOS = 8_000_000_000L;
    // After the tax value is sent the server reopens the territory menu; it is waited for this long
    private static final long REOPEN_NANOS = 3_000_000_000L;
    private static final long RELEASE_IDLE_NANOS = 8_000_000_000L;
    private static final int PING_LIMIT_MS = 1500;
    private static final long LATE_MENU_MILLIS = 6000;
    private static final long PING_GRACE_NANOS = 3_000_000_000L;
    private static final long SLOW_STEP_NANOS = 2_000_000_000L;
    private static final int REREADS = 6;

    private static final AtomicInteger VERSION = new AtomicInteger();
    private static final Deque<Entry> queue = new ArrayDeque<>();
    private static final Map<String, Known> known = new HashMap<>();
    private static List<Entry> stalled = List.of();
    private static String stallReason = "";
    private static String popupTerritory;
    private static Place place = Place.CLOSED;
    private static String atTerritory;
    private static ContainerSnapshot lastSnapshot;
    private static boolean seekRewind;
    private static boolean inFlight;
    private static long stepStartedAt;
    private static int generation;
    private static Entry awaitingTax;
    private static long cancelPromptUntil;
    private static String popupLoadout;
    private static LoadoutState loadoutServer;
    private static LoadoutState loadoutDraft;
    private static String editorName;
    private static long awaitingTaxSince;
    private static boolean awaitingReopen;
    private static boolean holding;
    private static long awaitingReopenSince;
    private static long highPingSince;
    private static long stepBegan;
    private static volatile int taxVersion;
    private static long idleSince;
    private static boolean stalledNow;

    private TerritorySession() {}

    // Queries for the popup

    public static int version() {
        return VERSION.get();
    }

    public static String territory() {
        return popupTerritory;
    }

    // Loadout editing

    public static void openLoadout(String name) {
        popupLoadout = name;
        loadoutServer = null;
        loadoutDraft = null;
        enqueue(new Entry(LOADOUTS, new LoadLoadout(name)));
    }

    public static void closeLoadout() {
        popupLoadout = null;
        loadoutServer = null;
        loadoutDraft = null;
        changed();
    }

    public static String loadoutName() {
        return popupLoadout;
    }

    public static boolean loadoutLoaded() {
        return loadoutDraft != null;
    }

    public static boolean loadoutDirty() {
        return loadoutDraft != null && loadoutServer != null && !loadoutDraft.same(loadoutServer);
    }

    public static boolean loadoutBusy() {
        for (Entry e : queue) {
            if (isEditorOp(e.op) || e.op instanceof DeleteLoadout) {
                return true;
            }
        }

        return awaitingTax != null && awaitingTax.op instanceof LoadoutChat;
    }

    public static String loadoutTitle() {
        if (loadoutDraft == null) {
            return "";
        }

        return loadoutDraft.title;
    }

    public static String loadoutDescription() {
        if (loadoutDraft == null) {
            return "";
        }

        return loadoutDraft.description;
    }

    public static void loadoutTitle(String title) {
        if (loadoutDraft == null) {
            return;
        }

        loadoutDraft.title = title;

        if (title.length() > TITLE_MAX) {
            loadoutDraft.title = title.substring(0, TITLE_MAX);
        }

        changed();
    }

    public static void loadoutDescription(String description) {
        if (loadoutDraft == null) {
            return;
        }

        loadoutDraft.description = description;

        if (description.length() > DESCRIPTION_MAX) {
            loadoutDraft.description = description.substring(0, DESCRIPTION_MAX);
        }

        changed();
    }

    public static void revertLoadout() {
        if (loadoutServer != null) {
            loadoutDraft = loadoutServer.copy();
            changed();
        }
    }

    public static void saveLoadout() {
        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        if (!loadoutDirty() || popupLoadout == null) {
            return;
        }

        String name = popupLoadout;
        LoadoutState from = loadoutServer;
        LoadoutState target = loadoutDraft.copy();

        if (!target.sameClicks(from)) {
            enqueue(new Entry(LOADOUTS, new EditLoadout(name, from, target)));
        }

        if (!target.description.equals(from.description) && !target.description.isBlank()) {
            enqueue(new Entry(LOADOUTS, new LoadoutChat(name, Field.DESCRIPTION, target.description)));
        }

        if (target.tax != from.tax && target.tax >= TAX_MIN) {
            enqueue(new Entry(LOADOUTS, new LoadoutChat(name, Field.TAX, Integer.toString(target.tax))));
        }

        if (target.ally != from.ally && target.ally >= TAX_MIN) {
            enqueue(new Entry(LOADOUTS, new LoadoutChat(name, Field.ALLY, Integer.toString(target.ally))));
        }

        String finalName = name;

        if (!target.title.equals(from.title) && !target.title.isBlank()) {
            enqueue(new Entry(LOADOUTS, new LoadoutChat(name, Field.TITLE, target.title)));
            finalName = target.title;
        }

        popupLoadout = finalName;
        loadoutServer = target.copy();
        enqueue(new Entry(LOADOUTS, new LoadLoadout(finalName)));
        readLoadouts();
    }

    public static void deleteLoadout(String name) {
        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        enqueue(new Entry(LOADOUTS, new DeleteLoadout(name)));

        if (name.equals(popupLoadout)) {
            closeLoadout();
        }
    }

    public static Status status() {
        if (stalledNow) {
            return Status.STALLED;
        }

        if (inFlight || !queue.isEmpty() || awaitingTax != null) {
            return Status.WORKING;
        }

        return Status.IDLE;
    }

    public static List<Loadout> loadouts() {
        return loadouts;
    }

    public static boolean loadoutsRead() {
        return loadoutsRead;
    }

    public static boolean loadoutsLoading() {
        for (Entry e : queue) {
            if (e.op instanceof ReadLoadouts) {
                return true;
            }
        }

        return false;
    }

    public static void readLoadouts() {
        if (loadoutsLoading()) {
            return;
        }

        enqueue(new Entry(LOADOUTS, new ReadLoadouts()));
    }

    /** Queues applying a loadout to the given own territories */
    public static void applyLoadout(String name, List<String> territories) {
        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        if (territories.isEmpty()) {
            return;
        }

        enqueue(new Entry(LOADOUTS, new ApplyLoadout(name, List.copyOf(territories))));
    }

    public static int pending() {
        return queue.size();
    }

    public static String stallReason() {
        return stallReason;
    }

    public static boolean awaitingTaxPrompt() {
        return awaitingTax != null;
    }

    public static boolean taxInProgress() {
        return awaitingTax != null || awaitingReopen;
    }

    public static Map<String, Long> upkeep() {
        Map<String, Long> out = new HashMap<>();

        if (popupTerritory == null) {
            return out;
        }

        for (QuickAction action : ACTIONS) {
            UpgradeCosts.Cost cost = UpgradeCosts.of(action.menuName());

            if (cost != null) {
                out.merge(cost.resource(), cost.at(level(action)), Long::sum);
            }
        }

        return out;
    }

    public static boolean holdsMenu() {
        return place != Place.CLOSED || inFlight || !queue.isEmpty() || awaitingTax != null || awaitingReopen;
    }

    public static int level(QuickAction action) {
        if (popupTerritory == null) {
            return 0;
        }

        if (EconomyPreview.active()) {
            return EconomyPreview.level(popupTerritory, action);
        }

        return queuedLevel(popupTerritory, action);
    }

    /** A territory's level as last read, with the queued changes on top */
    public static int queuedLevel(String territory, QuickAction action) {
        int level = knownLevel(territory, action);

        for (Entry e : queue) {
            if (!e.territory.equals(territory)) {
                continue;
            }

            if (e.op instanceof Level l && l.action() == action) {
                level = Math.clamp(level + l.delta(), 0, maxLevel(action));
            } else if (e.op instanceof SetLevel l && l.action() == action) {
                level = Math.clamp(l.target(), 0, maxLevel(action));
            }
        }

        return level;
    }

    /** Queues clicks that bring a territory's upgrade to {@code target}, for a committed preview */
    public static void setLevel(String territory, QuickAction action, int target) {
        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        enqueue(new Entry(territory, new SetLevel(action, target)));
    }

    /** Opens the popup on a territory the preview added, which has no menu in game to read */
    public static void openPreview(String territory) {
        popupTerritory = territory;
        changed();
    }

    public static int maxLevel(QuickAction action) {
        if (!action.bonus()) {
            return TOWER_MAX_LEVEL;
        }

        UpgradeCosts.Cost cost = UpgradeCosts.of(action.menuName());

        if (cost == null) {
            return TOWER_MAX_LEVEL;
        }

        return cost.perHour().length - 1;
    }

    public static Route route() {
        if (popupTerritory == null) {
            return null;
        }

        Route route = knownFor(popupTerritory).route;

        if (route == null) {
            return null;
        }

        for (Entry e : queue) {
            if (!e.territory.equals(popupTerritory)) {
                continue;
            }

            if (e.op instanceof Style s) {
                route = new Route(route.tax(), s.fastest(), route.closed(), route.path());
            } else if (e.op instanceof Borders b) {
                route = new Route(route.tax(), route.fastest(), b.closed(), route.path());
            }
        }

        return route;
    }

    public static int taxVersion() {
        return taxVersion;
    }

    public static int taxOf(String territory) {
        Known k = known.get(GuildProfile.key(territory));

        if (k == null || k.taxes == null) {
            return -1;
        }

        return k.taxes.tax();
    }

    public static Taxes taxes() {
        if (popupTerritory == null) {
            return new Taxes(-1, -1);
        }

        Taxes taxes = knownFor(popupTerritory).taxes;

        for (Entry e : queue) {
            if (e.territory.equals(popupTerritory) && e.op instanceof SetTax t) {
                taxes = applyTax(taxes, t);
            }
        }

        if (awaitingTax != null && awaitingTax.territory.equals(popupTerritory) && awaitingTax.op instanceof SetTax t) {
            taxes = applyTax(taxes, t);
        }

        return taxes;
    }

    public static Resources resources() {
        if (popupTerritory == null) {
            return null;
        }

        return knownFor(popupTerritory).resources;
    }

    public static List<String> towerStats() {
        if (popupTerritory == null) {
            return List.of();
        }

        return knownFor(popupTerritory).towerStats;
    }

    // Changes from the popup

    public static void open(String territory) {
        if (territory.equals(popupTerritory)) {
            return;
        }

        popupTerritory = territory;
        boolean loading = false;

        for (Entry e : queue) {
            if (e.territory.equals(territory) && e.op instanceof Load) {
                loading = true;
            }
        }

        if (!loading) {
            enqueue(new Entry(territory, new Load()));
        }

        changed();
    }

    public static void close() {
        popupTerritory = null;
        changed();
    }

    public static void mapClosed() {
        long now = System.nanoTime();
        boolean slow = highPingSince != 0 || inFlight && now - stepStartedAt > SLOW_STEP_NANOS;

        if (stalledNow || slow) {
            reset("map closed while the server is slow");
        }
    }

    public static boolean idle() {
        return queue.isEmpty() && !inFlight && awaitingTax == null && !awaitingReopen && !stalledNow;
    }

    public static void indexRoute(String territory) {
        enqueue(new Entry(territory, new Load()));
    }

    public static void level(QuickAction action, int delta) {
        if (popupTerritory != null && EconomyPreview.active()) {
            EconomyPreview.set(popupTerritory, action, EconomyPreview.level(popupTerritory, action) + delta);

            return;
        }

        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        if (popupTerritory == null) {
            return;
        }

        int shown = level(action);

        if (delta > 0 && shown >= maxLevel(action) || delta < 0 && shown <= 0) {
            return;
        }

        enqueue(new Entry(popupTerritory, new Level(action, delta)));
    }

    public static void style(boolean fastest, boolean global) {
        // A preview only plans upgrades, and nothing reaches the game until it is committed
        if (EconomyPreview.active()) {
            return;
        }

        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        Route shown = route();

        if (popupTerritory == null || shown == null || shown.fastest() == fastest && !global) {
            return;
        }

        enqueue(new Entry(popupTerritory, new Style(fastest, global)));
    }

    public static void borders(boolean closed, boolean global) {
        // A preview only plans upgrades, and nothing reaches the game until it is committed
        if (EconomyPreview.active()) {
            return;
        }

        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        Route shown = route();

        if (popupTerritory == null || shown == null || shown.closed() == closed && !global) {
            return;
        }

        enqueue(new Entry(popupTerritory, new Borders(closed, global)));
    }

    public static void tax(boolean ally, int value, boolean all) {
        // A preview only plans upgrades, and nothing reaches the game until it is committed
        if (EconomyPreview.active()) {
            return;
        }

        if (!GuildProfile.canManageTerritories()) {
            return;
        }

        if (popupTerritory == null) {
            return;
        }

        enqueue(new Entry(popupTerritory, new SetTax(ally, Math.clamp(value, TAX_MIN, TAX_MAX), all)));
    }

    /** Whether the open territory is the headquarters; null until its menu has been read */
    public static Boolean hq() {
        if (popupTerritory == null) {
            return null;
        }

        if (EconomyPreview.active()) {
            return popupTerritory.equals(EconomyPreview.hq());
        }

        return knownFor(popupTerritory).hq;
    }

    public static boolean hqQueued() {
        if (popupTerritory == null || EconomyPreview.active()) {
            return false;
        }

        for (Entry e : queue) {
            if (e.territory.equals(popupTerritory) && e.op instanceof SetHq) {
                return true;
            }
        }

        return false;
    }

    /** Clicks "Set as HQ" twice, waiting for the server after each click */
    public static void setHq() {
        // A preview moves its own HQ, at any rank; nothing reaches the game until it is committed
        if (EconomyPreview.active()) {
            EconomyPreview.setHq(popupTerritory);

            return;
        }

        if (!GuildProfile.canSetHq()) {
            return;
        }

        if (popupTerritory == null || hqQueued() || !Boolean.FALSE.equals(hq())) {
            return;
        }

        enqueue(new Entry(popupTerritory, new SetHq()));
    }

    /** Queues "Set as HQ" on any territory, for a committed preview */
    public static void setHqOf(String territory) {
        if (!GuildProfile.canSetHq()) {
            return;
        }

        enqueue(new Entry(territory, new SetHq()));
    }

    public static void retry() {
        if (!stalledNow) {
            return;
        }

        stalledNow = false;
        queue.addAll(stalled);
        stalled = List.of();
        changed();
    }

    public static void cancel() {
        if (!stalledNow) {
            return;
        }

        stalledNow = false;
        stalled = List.of();
        changed();
    }

    public static void reset(String reason) {
        boolean held = holdsMenu();
        generation++;
        queue.clear();
        stalled = List.of();
        stalledNow = false;
        inFlight = false;
        awaitingTax = null;
        awaitingReopen = false;
        popupTerritory = null;
        atTerritory = null;
        lastSnapshot = null;
        place = Place.CLOSED;
        highPingSince = 0;

        if (held) {
            release();
        }

        changed();
    }

    // Replaying the queue

    public static void tick(MinecraftClient client) {
        long now = System.nanoTime();

        if (stalledNow) {
            // With the map closed there is no dialog to retry or cancel from
            if (!GuildProfile.mapOpen()) {
                reset("stalled with the map closed");
            }

            return;
        }

        if (client.player == null || client.getNetworkHandler() == null) {
            if (holdsMenu()) {
                reset("not connected");
            }

            return;
        }

        if (!queue.isEmpty() || inFlight || awaitingTax != null) {
            idleSince = now;

            if (pingTooHigh(client, now)) {
                stall("ping above " + PING_LIMIT_MS + " ms");

                return;
            }
        }

        if (inFlight) {
            if (now - stepStartedAt > WATCHDOG_NANOS) {
                stall("no answer from the server");
            }

            return;
        }

        if (awaitingTax != null) {
            if (now - awaitingTaxSince > TAX_PROMPT_NANOS) {
                stall("the server never asked for the tax value");
            }

            return;
        }

        // The menu the server reopens after the tax answer stays hidden and is closed quietly, so the map stays up
        if (awaitingReopen) {
            boolean reopened = client.player.currentScreenHandler != client.player.playerScreenHandler;

            if (!reopened && now - awaitingReopenSince < REOPEN_NANOS) {
                return;
            }

            awaitingReopen = false;
            Entry next = queue.peek();

            if (reopened && !(client.currentScreen instanceof HandledScreen<?>) && next != null && next.op instanceof LoadoutChat) {
                adoptOpenMenu();
            } else if (reopened && !(client.currentScreen instanceof HandledScreen<?>)) {
                quietClose();
            }

            return;
        }

        if (queue.isEmpty()) {
            // An idle menu is let go so the map's own reads can run again, at once when the popup is closed
            if (place == Place.CLOSED && holding) {
                release();
            } else if (place != Place.CLOSED && (popupTerritory == null && !RouteIndex.pending() || now - idleSince > RELEASE_IDLE_NANOS)) {
                release();
            }

            return;
        }

        if (GuildProfile.busy() || client.currentScreen instanceof HandledScreen<?>) {
            return;
        }

        advance(queue.peek());
    }

    private static void advance(Entry head) {
        if (isLoadoutOp(head.op)) {
            loadoutStep(head);

            return;
        }

        if (place == Place.LOADOUTS || place == Place.SELECT || inEditor()) {
            leaveLoadouts();

            return;
        }

        if (place == Place.CLOSED) {
            MinecraftClient client = MinecraftClient.getInstance();

            // /gu manage cannot open over a menu left behind, such as the one the tax prompt closed late
            if (client.player.currentScreenHandler != client.player.playerScreenHandler) {
                quietClose();

                return;
            }

            openTerritories();

            return;
        }

        if (!head.territory.equals(atTerritory)) {
            towardsTerritories(head.territory);

            return;
        }

        Place need = placeFor(head.op);

        if (place != need) {
            move(need);

            return;
        }

        perform(head);
    }

    private static Place placeFor(Op op) {
        if (op instanceof SetLevel l) {
            if (l.action().bonus()) {
                return Place.BONUS;
            }

            return Place.TOWER;
        }

        if (op instanceof Level l) {
            if (l.action().bonus()) {
                return Place.BONUS;
            }

            return Place.TOWER;
        }

        return Place.TERRITORY;
    }

    private static void openTerritories() {
        hold(true);
        step(new ContainerNavigation("/gu manage").activate(ContainerNavigation.Activation.itemName("Territories")).leaveOpen(),
                GuildProfile::isTerritoriesMenu, snapshot -> {
                    place = Place.TERRITORIES;
                    atTerritory = null;
                    seekRewind = true;
                });
    }

    // Loadouts

    private static void loadoutStep(Entry head) {
        if (place == Place.CLOSED) {
            MinecraftClient client = MinecraftClient.getInstance();

            if (client.player.currentScreenHandler != client.player.playerScreenHandler) {
                quietClose();

                return;
            }

            openTerritories();

            return;
        }

        if (place == Place.TOWER || place == Place.BONUS) {
            back(Place.TERRITORY);

            return;
        }

        if (place == Place.TERRITORY) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Back")), GuildProfile::isTerritoriesMenu, snapshot -> {
                place = Place.TERRITORIES;
                atTerritory = null;
            });

            return;
        }

        if (place == Place.SELECT && !(head.op instanceof ApplyLoadout && head.clicks > 0)) {
            leaveLoadouts();

            return;
        }

        if (inEditor() && !isEditorOp(head.op)) {
            leaveLoadouts();

            return;
        }

        if (place == Place.TERRITORIES) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Territory Loadouts")),
                    TerritorySession::inLoadoutsMenu, snapshot -> {
                        place = Place.LOADOUTS;
                        atTerritory = null;
                    });

            return;
        }

        if (isEditorOp(head.op)) {
            editorStep(head);

            return;
        }

        if (head.op instanceof DeleteLoadout d) {
            deleteStep(head, d);

            return;
        }

        if (head.op instanceof ApplyLoadout a) {
            applyStep(head, a);

            return;
        }

        readLoadoutPage(head);
    }

    private static void readLoadoutPage(Entry head) {
        ContainerSnapshot menu = lastSnapshot;

        if (head.clicks == 0) {
            head.clicks = 1;
            buildingLoadouts.clear();

            if (menu != null && hasItem(menu, "Previous Page")) {
                leaveLoadouts();

                return;
            }
        }

        if (menu != null) {
            for (ItemSnapshot item : menu.containerItems()) {
                Loadout loadout = parseLoadout(item);

                if (loadout != null) {
                    buildingLoadouts.put(loadout.name(), loadout);
                }
            }
        }

        if (menu != null && hasItem(menu, "Next Page")) {
            String signature = signature(menu);
            head.clicks++;
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                    snapshot -> { ; });

            return;
        }

        loadouts = List.copyOf(buildingLoadouts.values());
        loadoutsRead = true;
        queue.poll();

        if (head.clicks > 1) {
            leaveLoadouts();
        }

        changed();
    }

    private static void applyStep(Entry head, ApplyLoadout a) {
        ContainerSnapshot menu = lastSnapshot;

        if (menu == null) {
            step(fromOpen(), s -> true, snapshot -> { ; });

            return;
        }

        if (head.clicks == 0) {
            for (ItemSnapshot item : menu.containerItems()) {
                if (GuildProfile.clean(item.name()).equalsIgnoreCase(a.name()) && parseLoadout(item) != null) {
                    step(fromOpen().activate(ContainerNavigation.Activation.slot(item.slot())), TerritorySession::inSelectMenu,
                            snapshot -> {
                                place = Place.SELECT;
                                head.clicks = 1;
                                head.left = new ArrayList<>(a.territories());
                            });

                    return;
                }
            }

            if (hasItem(menu, "Next Page")) {
                String signature = signature(menu);
                step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                        snapshot -> { ; });

                return;
            }

            if (!head.restarted && hasItem(menu, "Previous Page")) {
                head.restarted = true;
                leaveLoadouts();

                return;
            }

            WynnExtras.LOGGER.warn("[GuildMap] Loadout '{}' was not found; it was not applied", a.name());
            queue.poll();
            changed();

            return;
        }

        if (head.clicks == 1) {
            for (ItemSnapshot item : menu.containerItems()) {
                String name = GuildProfile.clean(item.name());
                String match = null;

                for (String wanted : head.left) {
                    if (GuildProfile.key(wanted).equals(GuildProfile.key(name))) {
                        match = wanted;
                    }
                }

                if (match != null) {
                    String ticked = match;
                    step(fromOpen().activate(ContainerNavigation.Activation.slot(item.slot())), s -> true,
                            snapshot -> head.left.remove(ticked));

                    return;
                }
            }

            if (hasItem(menu, "Next Page")) {
                String signature = signature(menu);
                step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                        snapshot -> { ; });

                return;
            }

            if (!head.left.isEmpty()) {
                WynnExtras.LOGGER.warn("[GuildMap] Loadout '{}': not in Select Territories: {}", a.name(), head.left);
            }

            if (head.left.size() == a.territories().size()) {
                queue.poll();
                leaveLoadouts();
                changed();

                return;
            }

            // The first click on the top left slot asks to confirm, the second applies
            clickWhenShown(0, snapshot -> head.clicks = 2);

            return;
        }

        clickWhenShown(0, snapshot -> {
            queue.poll();

            // Their levels changed on the server; they are read again when shown
            for (String territory : a.territories()) {
                knownFor(territory).levels.clear();
            }

            leaveLoadouts();

            if (popupTerritory != null && a.territories().contains(popupTerritory)) {
                queue.addFirst(new Entry(popupTerritory, new Load()));
            }
        });
    }

    private static boolean isLoadoutOp(Op op) {
        return op instanceof ReadLoadouts || op instanceof ApplyLoadout || isEditorOp(op) || op instanceof DeleteLoadout;
    }

    private static boolean isEditorOp(Op op) {
        return op instanceof LoadLoadout || op instanceof EditLoadout || op instanceof LoadoutChat;
    }

    private static boolean inEditor() {
        return place == Place.LOADOUT_EDIT || place == Place.LOADOUT_TOWER || place == Place.LOADOUT_BONUS;
    }

    private static List<String> editorNames(Entry head) {
        if (head.op instanceof LoadLoadout l) {
            return List.of(l.name());
        }

        if (head.op instanceof EditLoadout e) {
            return List.of(e.name());
        }

        LoadoutChat c = (LoadoutChat) head.op;

        if (c.field() == Field.TITLE && head.clicks == 2) {
            return List.of(c.value(), c.name());
        }

        return List.of(c.name());
    }

    private static boolean namedIn(String name, List<String> names) {
        for (String n : names) {
            if (n.equalsIgnoreCase(name)) {
                return true;
            }
        }

        return false;
    }

    private static void editorStep(Entry head) {
        List<String> names = editorNames(head);

        if (place == Place.LOADOUTS) {
            openEditor(head, names);

            return;
        }

        // A few tries, then the queue stops instead of going round /gu manage forever
        if (editorName == null || !namedIn(editorName, names)) {
            head.attempts++;

            if (head.attempts > 3) {
                stall("could not reach the loadout " + names.get(0));

                return;
            }

            leaveLoadouts();

            return;
        }

        switch (head.op) {
            case LoadLoadout l -> loadStep(head, l);

            case EditLoadout e -> editStep(head, e);

            case LoadoutChat c -> chatStep(head, c);

            default -> { ; }
        }
    }

    private static void openEditor(Entry head, List<String> names) {
        ContainerSnapshot menu = lastSnapshot;

        if (menu == null) {
            step(fromOpen(), s -> true, snapshot -> { ; });

            return;
        }

        for (ItemSnapshot item : menu.containerItems()) {
            String clicked = GuildProfile.clean(item.name());

            if (namedIn(clicked, names) && parseLoadout(item) != null) {
                // The editor's title shows the loadout's number, not its name, so the clicked name is kept
                step(fromOpen().activate(ContainerNavigation.Activation.slot(item.slot()), ContainerNavigation.MouseButton.SECONDARY),
                        TerritorySession::inLoadoutEditor, snapshot -> {
                            place = Place.LOADOUT_EDIT;
                            editorName = clicked;
                        });

                return;
            }
        }

        if (hasItem(menu, "Next Page")) {
            String signature = signature(menu);
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                    snapshot -> { ; });

            return;
        }

        if (!head.restarted && hasItem(menu, "Previous Page")) {
            head.restarted = true;
            leaveLoadouts();

            return;
        }

        WynnExtras.LOGGER.warn("[GuildMap] Loadout {} was not found; dropping that step", names);
        queue.poll();
        changed();
    }

    private static void loadStep(Entry head, LoadLoadout l) {
        if (head.read == null) {
            head.read = new LoadoutState();
        }

        LoadoutState st = head.read;

        if (place != Place.LOADOUT_EDIT) {
            backToEditor();

            return;
        }

        if (head.clicks == 0) {
            parseEditor(lastSnapshot, st);
            head.clicks = 1;
        }

        if (!head.towerDone) {
            step(fromOpen().activate(editorItem("Tower")), s -> inLevelMenu(s, false), snapshot -> {
                place = Place.LOADOUT_TOWER;
                readStateLevels(snapshot, st, false);
                head.towerDone = true;
            });

            return;
        }

        if (!head.bonusDone) {
            step(fromOpen().activate(editorItem("Bonus")), s -> inLevelMenu(s, true), snapshot -> {
                place = Place.LOADOUT_BONUS;
                readStateLevels(snapshot, st, true);
                head.bonusDone = true;
            });

            return;
        }

        queue.poll();
        st.title = editorName;

        for (Loadout listed : loadouts) {
            if (listed.name().equalsIgnoreCase(editorName) && !listed.description().isEmpty()) {
                st.description = String.join(" ", listed.description());
            }
        }

        if (popupLoadout != null && popupLoadout.equalsIgnoreCase(l.name())) {
            popupLoadout = editorName;
            boolean keepDraft = loadoutDraft != null && loadoutServer != null && !loadoutDraft.same(loadoutServer);
            loadoutServer = st.copy();

            if (!keepDraft) {
                loadoutDraft = st.copy();
            }
        }

        exitEditor();
        changed();
    }

    /** Moves each level towards the target one click at a time, then the route, then updates */
    private static void editStep(Entry head, EditLoadout e) {
        if (head.clicks > 150) {
            WynnExtras.LOGGER.warn("[GuildMap] Loadout '{}': levels would not settle; updating what changed", e.name());
            head.towerDone = true;
            head.bonusDone = true;
        }

        if (place == Place.LOADOUT_TOWER || place == Place.LOADOUT_BONUS) {
            boolean bonus = place == Place.LOADOUT_BONUS;

            if (!(bonus && head.bonusDone || !bonus && head.towerDone) && clickTowardsTarget(head, e.target(), bonus)) {
                return;
            }

            if (bonus) {
                head.bonusDone = true;
            } else {
                head.towerDone = true;
            }

            backToEditor();

            return;
        }

        if (!head.towerDone && levelsDiffer(e.from(), e.target(), false)) {
            step(fromOpen().activate(editorItem("Tower")), s -> inLevelMenu(s, false), snapshot -> place = Place.LOADOUT_TOWER);

            return;
        }

        head.towerDone = true;

        if (!head.bonusDone && levelsDiffer(e.from(), e.target(), true)) {
            step(fromOpen().activate(editorItem("Bonus")), s -> inLevelMenu(s, true), snapshot -> place = Place.LOADOUT_BONUS);

            return;
        }

        head.bonusDone = true;
        LoadoutState now = new LoadoutState();
        parseEditor(lastSnapshot, now);

        // In the loadout editor left click changes the borders and right click the style
        if (e.target().routeKnown && now.routeKnown && now.fastest != e.target().fastest && head.updates == 0) {
            step(fromOpen().activate(editorItem("Route"), ContainerNavigation.MouseButton.SECONDARY), s -> true, snapshot -> { ; });

            return;
        }

        if (e.target().routeKnown && now.routeKnown && now.closed != e.target().closed && head.updates == 0) {
            step(fromOpen().activate(editorItem("Route"), ContainerNavigation.MouseButton.PRIMARY), s -> true, snapshot -> { ; });

            return;
        }

        updateLoadout(head);
    }

    private static boolean levelsDiffer(LoadoutState from, LoadoutState target, boolean bonus) {
        for (QuickAction action : ACTIONS) {
            if (action.bonus() == bonus && !Objects.equals(from.levels.get(action.id()), target.levels.get(action.id()))) {
                return true;
            }
        }

        return false;
    }

    private static boolean clickTowardsTarget(Entry head, LoadoutState target, boolean bonus) {
        ContainerSnapshot menu = lastSnapshot;

        if (menu == null) {
            return false;
        }

        for (QuickAction action : ACTIONS) {
            Integer want = target.levels.get(action.id());

            if (action.bonus() != bonus || want == null) {
                continue;
            }

            int now = levelOf(menu, action);
            int slot = slotOf(menu, action);

            if (now < 0 || now == want || slot < 0) {
                continue;
            }

            ContainerNavigation.MouseButton button = ContainerNavigation.MouseButton.PRIMARY;

            if (now > want) {
                button = ContainerNavigation.MouseButton.SECONDARY;
            }

            head.clicks++;
            step(fromOpen().activate(ContainerNavigation.Activation.slot(slot), button), s -> levelOf(s, action) != now, snapshot -> { ; });

            return true;
        }

        return false;
    }

    private static int slotOf(ContainerSnapshot snapshot, QuickAction action) {
        for (ItemSnapshot item : snapshot.containerItems()) {
            if (bestAction(GuildProfile.clean(item.name())) == action) {
                return item.slot();
            }
        }

        return -1;
    }

    private static void chatStep(Entry head, LoadoutChat c) {
        if (place != Place.LOADOUT_EDIT) {
            backToEditor();

            return;
        }

        if (head.clicks == 2) {
            updateLoadout(head);

            return;
        }

        ContainerNavigation.Activation item = editorItem("Taxes");
        ContainerNavigation.MouseButton button = ContainerNavigation.MouseButton.PRIMARY;

        if (c.field() == Field.TITLE || c.field() == Field.DESCRIPTION) {
            item = ContainerNavigation.Activation.item(TerritorySession::isSign);
        }

        if (c.field() == Field.DESCRIPTION || c.field() == Field.ALLY) {
            button = ContainerNavigation.MouseButton.SECONDARY;
        }

        queue.poll();
        awaitingTax = head;
        awaitingTaxSince = System.nanoTime();
        int gen = generation;
        inFlight = true;
        stepStartedAt = System.nanoTime();
        fromOpen().activate(item, button).timeout(stepTimeout()).read()
                .whenComplete((snapshot, error) -> MinecraftClient.getInstance().execute(() -> {
                    if (gen != generation) {
                        return;
                    }

                    inFlight = false;

                    if (!awaitingReopen) {
                        place = Place.CLOSED;
                        editorName = null;
                        lastSnapshot = null;
                        quietClose();
                    }

                    hold(true);
                }));
    }

    private static void updateLoadout(Entry head) {
        ContainerSnapshot menu = lastSnapshot;

        if (head.updateSlot < 0 && menu != null) {
            for (ItemSnapshot item : menu.containerItems()) {
                if (GuildProfile.clean(item.name()).contains("Update Loadout")) {
                    head.updateSlot = item.slot();
                }
            }
        }

        if (head.updateSlot < 0) {
            WynnExtras.LOGGER.warn("[GuildMap] No Update Loadout button in the editor; leaving it");
            queue.poll();
            leaveLoadouts();
            changed();

            return;
        }

        if (head.updates == 0) {
            head.updates = 1;
            step(fromOpen().activate(ContainerNavigation.Activation.slot(head.updateSlot)), s -> true, snapshot -> { ; });

            return;
        }

        int slot = head.updateSlot;
        step(fromOpen().activate(ContainerNavigation.Activation.slot(slot)), s -> true, snapshot -> {
            queue.poll();
            placeFromMenu(snapshot);
        });
    }

    private static void deleteStep(Entry head, DeleteLoadout d) {
        ContainerSnapshot menu = lastSnapshot;

        if (menu == null) {
            step(fromOpen(), s -> true, snapshot -> { ; });

            return;
        }

        for (ItemSnapshot item : menu.containerItems()) {
            if (GuildProfile.clean(item.name()).equalsIgnoreCase(d.name()) && parseLoadout(item) != null) {
                step(fromOpen().activate(ContainerNavigation.Activation.slot(item.slot()), ContainerNavigation.MouseButton.SHIFT_PRIMARY),
                        s -> true, snapshot -> {
                            queue.poll();
                            List<Loadout> rest = new ArrayList<>(loadouts);
                            rest.removeIf(x -> x.name().equalsIgnoreCase(d.name()));
                            loadouts = List.copyOf(rest);
                            placeFromMenu(snapshot);
                        });

                return;
            }
        }

        if (hasItem(menu, "Next Page")) {
            String signature = signature(menu);
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                    snapshot -> { ; });

            return;
        }

        if (!head.restarted && hasItem(menu, "Previous Page")) {
            head.restarted = true;
            leaveLoadouts();

            return;
        }

        WynnExtras.LOGGER.warn("[GuildMap] Loadout '{}' was not found; nothing deleted", d.name());
        queue.poll();
        changed();
    }

    private static void adoptOpenMenu() {
        step(fromOpen(), s -> true, TerritorySession::placeFromMenu);
    }

    private static void placeFromMenu(ContainerSnapshot snapshot) {
        if (inLoadoutEditor(snapshot)) {
            place = Place.LOADOUT_EDIT;

            // A reopened editor is the one the queue was working on; its title only shows a number
            if (editorName == null && queue.peek() != null && isEditorOp(queue.peek().op)) {
                editorName = editorNames(queue.peek()).get(0);
            }
        } else if (inLoadoutsMenu(snapshot)) {
            place = Place.LOADOUTS;
            editorName = null;
        } else {
            leaveLoadouts();
        }
    }

    private static void backToEditor() {
        step(fromOpen().activate(editorItem("Back")), TerritorySession::inLoadoutEditor, snapshot -> place = Place.LOADOUT_EDIT);
    }

    private static void exitEditor() {
        step(fromOpen().activate(editorItem("Back")), s -> true, TerritorySession::placeFromMenu);
    }

    private static ContainerNavigation.Activation editorItem(String word) {
        String lower = word.toLowerCase(Locale.ROOT);

        return ContainerNavigation.Activation.item(i -> !isSign(i) && GuildProfile.clean(i.name()).toLowerCase(Locale.ROOT).contains(lower));
    }

    private static boolean isSign(ItemSnapshot item) {
        return item.itemId().getPath().contains("sign");
    }

    private static boolean inLoadoutEditor(ContainerSnapshot snapshot) {
        return GuildProfile.clean(snapshot.containerName()).startsWith("Territory Loadout:");
    }

    private static void parseEditor(ContainerSnapshot snapshot, LoadoutState st) {
        if (snapshot == null) {
            return;
        }

        for (ItemSnapshot item : snapshot.containerItems()) {
            String name = GuildProfile.clean(item.name());
            List<String> lore = GuildProfile.cleanLore(item);

            if (isSign(item)) {
                List<String> text = new ArrayList<>();

                for (String line : lore) {
                    if (!line.toLowerCase(Locale.ROOT).contains("click")) {
                        text.add(line);
                    }
                }

                st.description = String.join(" ", text);
            } else if (name.contains("Route")) {
                for (String line : lore) {
                    if (line.startsWith("Style:")) {
                        st.fastest = line.substring(6).trim().toLowerCase(Locale.ROOT).startsWith("fast");
                        st.routeKnown = true;
                    } else if (line.startsWith("Borders:")) {
                        st.closed = line.substring(8).trim().toLowerCase(Locale.ROOT).startsWith("closed");
                    }
                }
            } else if (name.equalsIgnoreCase("Taxes")) {
                for (String line : lore) {
                    Matcher m = PERCENT.matcher(line);

                    if (!m.find()) {
                        continue;
                    }

                    if (line.startsWith("Ally Tax")) {
                        st.ally = Integer.parseInt(m.group("n"));
                    } else if (line.startsWith("Tax")) {
                        st.tax = Integer.parseInt(m.group("n"));
                    }
                }
            }
        }
    }

    private static void readStateLevels(ContainerSnapshot snapshot, LoadoutState st, boolean bonus) {
        for (QuickAction action : ACTIONS) {
            if (action.bonus() != bonus) {
                continue;
            }

            int level = levelOf(snapshot, action);

            if (level >= 0) {
                st.levels.put(action.id(), level);
            }
        }
    }

    private static void leaveLoadouts() {
        quietClose();
        editorName = null;
        place = Place.CLOSED;
        atTerritory = null;
        lastSnapshot = null;
    }

    private static boolean inLoadoutsMenu(ContainerSnapshot snapshot) {
        return GuildProfile.clean(snapshot.containerName()).contains("Loadouts");
    }

    private static boolean inSelectMenu(ContainerSnapshot snapshot) {
        return GuildProfile.clean(snapshot.containerName()).contains("Select Territories");
    }

    private static Loadout parseLoadout(ItemSnapshot item) {
        List<String> lore = GuildProfile.cleanLore(item);
        boolean loadable = false;

        for (String line : lore) {
            if (line.toLowerCase(Locale.ROOT).contains("click to load")) {
                loadable = true;
            }
        }

        if (!loadable) {
            return null;
        }

        List<String> description = new ArrayList<>();
        List<String> cost = new ArrayList<>();
        boolean inCost = false;

        for (String line : lore) {
            if (line.contains("Click")) {
                break;
            }

            if (line.startsWith("Total Cost")) {
                inCost = true;

                continue;
            }

            if (inCost) {
                cost.add(stripLeading(line));
            } else {
                description.add(line);
            }
        }

        return new Loadout(GuildProfile.clean(item.name()), List.copyOf(description), List.copyOf(cost));
    }

    /** Backs out of another territory, or pages through the Territories menu to the wanted one and opens it */
    private static void towardsTerritories(String target) {
        if (place == Place.TOWER || place == Place.BONUS) {
            back(Place.TERRITORY);

            return;
        }

        if (place == Place.TERRITORY) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Back")), GuildProfile::isTerritoriesMenu, snapshot -> {
                place = Place.TERRITORIES;
                atTerritory = null;
                seekRewind = true;
            });

            return;
        }

        ContainerSnapshot menu = lastSnapshot;

        if (menu == null) {
            step(fromOpen(), GuildProfile::isTerritoriesMenu, snapshot -> { ; });

            return;
        }

        for (ItemSnapshot item : menu.containerItems()) {
            GuildProfile.TerritoryDetail detail = GuildProfile.parseTerritoryItem(GuildProfile.clean(item.name()),
                    GuildProfile.cleanLore(item), Instant.now(), 0, item.slot());

            if (detail != null && GuildProfile.key(detail.name()).equals(GuildProfile.key(target))) {
                step(fromOpen().activate(ContainerNavigation.Activation.slot(item.slot())), TerritorySession::inTerritoryScreen,
                        snapshot -> {
                            place = Place.TERRITORY;
                            atTerritory = target;
                            readTerritoryScreen(target, snapshot);
                        });

                return;
            }
        }

        String signature = signature(menu);

        if (seekRewind && hasItem(menu, "Previous Page")) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Previous Page")), s -> !signature(s).equals(signature),
                    snapshot -> { ; });

            return;
        }

        seekRewind = false;

        if (hasItem(menu, "Next Page")) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Next Page")), s -> !signature(s).equals(signature),
                    snapshot -> { ; });

            return;
        }

        // The guild no longer holds it: its changes cannot be made
        WynnExtras.LOGGER.warn("[GuildMap] {} is not in the Territories menu; dropping its changes", target);
        queue.removeIf(e -> e.territory.equals(target));
        seekRewind = true;
        changed();
    }

    private static void move(Place need) {
        if (need == Place.TERRITORY || place == Place.TOWER || place == Place.BONUS) {
            back(Place.TERRITORY);

            return;
        }

        if (need == Place.TOWER) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Guild Tower")), s -> inLevelMenu(s, false),
                    snapshot -> {
                        place = Place.TOWER;
                        readLevels(atTerritory, snapshot, false);
                    });

            return;
        }

        step(fromOpen().activate(ContainerNavigation.Activation.itemName("Bonus")), s -> inLevelMenu(s, true), snapshot -> {
            place = Place.BONUS;
            readLevels(atTerritory, snapshot, true);
        });
    }

    private static void back(Place to) {
        String territory = atTerritory;
        step(fromOpen().activate(ContainerNavigation.Activation.itemName("Back")), TerritorySession::inTerritoryScreen, snapshot -> {
            place = to;
            readTerritoryScreen(territory, snapshot);
        });
    }

    private static void perform(Entry head) {
        String territory = head.territory;

        switch (head.op) {
            case Load load -> {
                queue.poll();
                changed();
            }

            case ReadLoadouts r -> { ; }

            case ApplyLoadout a -> { ; }

            case LoadLoadout l -> { ; }

            case EditLoadout e -> { ; }

            case LoadoutChat c -> { ; }

            case DeleteLoadout d -> { ; }

            case SetHq h -> {
                if (Boolean.TRUE.equals(knownFor(territory).hq) || head.clicks >= 2) {
                    queue.poll();
                    changed();
                    GuildProfile.refreshSoon();

                    return;
                }

                step(fromOpen().activate(ContainerNavigation.Activation.itemName("Set as HQ")), s -> true, snapshot -> {
                    head.clicks++;
                    readTerritoryScreen(territory, snapshot);
                });
            }

            case Level l -> {
                int before = knownLevel(territory, l.action());

                if (l.delta() > 0 && before >= maxLevel(l.action()) || l.delta() < 0 && before <= 0) {
                    queue.poll();
                    changed();

                    return;
                }

                ContainerNavigation.MouseButton button = ContainerNavigation.MouseButton.PRIMARY;

                if (l.delta() < 0) {
                    button = ContainerNavigation.MouseButton.SECONDARY;
                }

                step(fromOpen().activate(ContainerNavigation.Activation.item(i -> bestAction(GuildProfile.clean(i.name())) == l.action()), button),
                        s -> levelOf(s, l.action()) != before, snapshot -> {
                            readLevels(territory, snapshot, l.action().bonus());
                            queue.poll();
                        });
            }

            case SetLevel l -> {
                int before = knownLevel(territory, l.action());
                int target = Math.clamp(l.target(), 0, maxLevel(l.action()));

                if (before == target || head.clicks >= SET_LEVEL_CLICKS) {
                    queue.poll();
                    changed();

                    return;
                }

                ContainerNavigation.MouseButton button = ContainerNavigation.MouseButton.PRIMARY;

                if (target < before) {
                    button = ContainerNavigation.MouseButton.SECONDARY;
                }

                step(fromOpen().activate(ContainerNavigation.Activation.item(i -> bestAction(GuildProfile.clean(i.name())) == l.action()), button),
                        s -> levelOf(s, l.action()) != before, snapshot -> {
                            head.clicks++;
                            readLevels(territory, snapshot, l.action().bonus());
                        });
            }

            case Style s -> routeClick(head, s.fastest(), s.global(), true);

            case Borders b -> routeClick(head, b.closed(), b.global(), false);

            case SetTax t -> {
                ContainerNavigation.MouseButton button;

                if (t.ally()) {
                    button = ContainerNavigation.MouseButton.SECONDARY;

                    if (t.all()) {
                        button = ContainerNavigation.MouseButton.SHIFT_SECONDARY;
                    }
                } else {
                    button = ContainerNavigation.MouseButton.PRIMARY;

                    if (t.all()) {
                        button = ContainerNavigation.MouseButton.SHIFT_PRIMARY;
                    }
                }

                // The server closes the menu and asks for the value in chat; onChat answers it
                queue.poll();
                awaitingTax = head;
                awaitingTaxSince = System.nanoTime();
                int gen = generation;
                inFlight = true;
                stepStartedAt = System.nanoTime();
                fromOpen().activate(ContainerNavigation.Activation.itemName("Taxes"), button).timeout(stepTimeout()).read()
                        .whenComplete((snapshot, error) -> MinecraftClient.getInstance().execute(() -> {
                            if (gen != generation) {
                                return;
                            }

                            inFlight = false;
                            place = Place.CLOSED;
                            atTerritory = null;
                            lastSnapshot = null;
                            // The server usually closes the menu itself; anything left is closed so the next change starts
                            // clean, keeping guild menus hidden for the menu the server reopens after the answer
                            quietClose();
                            hold(true);
                        }));
            }
        }
    }

    /**
     * Left click cycles the style, right click the borders, and shift makes it global. A global change to the value the
     * territory already has needs a second click to flip back, so the entry stays queued until it shows the wanted value
     */
    private static void routeClick(Entry head, boolean want, boolean global, boolean style) {
        String territory = head.territory;
        Route now = knownFor(territory).route;

        if (now != null && routeValue(now, style) == want && (!global || head.clicks > 0)) {
            queue.poll();
            changed();

            return;
        }

        ContainerNavigation.MouseButton button;

        if (style) {
            button = ContainerNavigation.MouseButton.PRIMARY;

            if (global) {
                button = ContainerNavigation.MouseButton.SHIFT_PRIMARY;
            }
        } else {
            button = ContainerNavigation.MouseButton.SECONDARY;

            if (global) {
                button = ContainerNavigation.MouseButton.SHIFT_SECONDARY;
            }
        }

        Route before = now;
        step(fromOpen().activate(ContainerNavigation.Activation.itemName("Trading Route"), button), s -> {
            Route r = parseRoute(s);

            return r != null && (before == null || routeValue(r, style) != routeValue(before, style));
        }, snapshot -> {
            head.clicks++;
            readTerritoryScreen(territory, snapshot);
        });
    }

    private static boolean routeValue(Route route, boolean style) {
        if (style) {
            return route.fastest();
        }

        return route.closed();
    }

    /** The server asks for the tax value in chat after the Taxes click; the queued value is sent as the answer */
    public static void onChat(String text) {
        if (!TAX_PROMPT.matcher(text).find()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();

        if (awaitingTax == null) {
            if (System.nanoTime() < cancelPromptUntil && client.getNetworkHandler() != null) {
                cancelPromptUntil = 0;
                client.getNetworkHandler().sendChatMessage("cancel");
            }

            return;
        }

        Entry entry = awaitingTax;
        awaitingTax = null;

        if (entry.op instanceof LoadoutChat c) {
            if (client.getNetworkHandler() != null) {
                client.getNetworkHandler().sendChatMessage(c.value());
            }

            entry.clicks = 2;
            queue.addFirst(entry);
            hold(true);
            awaitingReopen = true;
            awaitingReopenSince = System.nanoTime();
            place = Place.CLOSED;
            editorName = null;
            changed();

            return;
        }

        SetTax t = (SetTax) entry.op;

        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendChatMessage(Integer.toString(t.value()));
        }

        Known k = knownFor(entry.territory);
        k.taxes = applyTax(k.taxes, t);
        taxVersion++;
        hold(true);
        awaitingReopen = true;
        awaitingReopenSince = System.nanoTime();
        place = Place.CLOSED;

        if (entry.territory.equals(popupTerritory)) {
            queue.addFirst(new Entry(entry.territory, new Load()));
        }
        atTerritory = null;
        changed();
    }

    // Steps

    private static ContainerNavigation fromOpen() {
        return ContainerNavigation.fromOpenContainer().leaveOpen();
    }

    /** Runs one navigation; when the answer does not match yet the open menu is read again a few times */
    private static void step(ContainerNavigation navigation, Predicate<ContainerSnapshot> done, Consumer<ContainerSnapshot> then) {
        run(navigation, done, then, 0);
    }

    /** Longer with a high ping, so a slow server answers inside the step instead of after it gave up */
    private static Duration stepTimeout() {
        long ping = 0;
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.getNetworkHandler() != null && client.player != null) {
            PlayerListEntry self = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());

            if (self != null) {
                ping = Math.max(0, self.getLatency());
            }
        }

        return STEP_TIMEOUT.plusMillis(Math.min(11_000, ping * 3));
    }

    /** Clicks a slot once the open menu shows an item there; a laggy server can fill it a little later */
    private static void clickWhenShown(int slot, Consumer<ContainerSnapshot> then) {
        ContainerSnapshot menu = lastSnapshot;

        if (menu == null || menu.item(slot).isEmpty()) {
            step(fromOpen(), s -> s.item(slot).isPresent(), snapshot -> { ; });

            return;
        }

        step(fromOpen().activate(ContainerNavigation.Activation.slot(slot)), s -> true, then);
    }

    private static void run(ContainerNavigation navigation, Predicate<ContainerSnapshot> done, Consumer<ContainerSnapshot> then, int rereads) {
        int gen = generation;
        inFlight = true;

        if (rereads == 0) {
            stepBegan = System.nanoTime();
        }

        stepStartedAt = System.nanoTime();
        changed();

        try {
            navigation.timeout(stepTimeout()).read().whenComplete((snapshot, error) -> MinecraftClient.getInstance().execute(() -> {
                if (gen != generation) {
                    return;
                }

                inFlight = false;

                if (error != null) {
                    stall(describe(error));

                    return;
                }

                lastSnapshot = snapshot;

                if (done.test(snapshot)) {
                    then.accept(snapshot);
                    changed();

                    return;
                }

                // Lag only makes the wait longer, so rereads go on for the step's whole time
                if (rereads < REREADS || System.nanoTime() - stepBegan < stepTimeout().toNanos()) {
                    run(fromOpen(), done, then, rereads + 1);

                    return;
                }

                stall("the menu did not change as expected");
            }));
        } catch (RuntimeException e) {
            inFlight = false;
            stall(e.getMessage());
        }
    }

    private static String describe(Throwable error) {
        Throwable cause = error;

        while (cause.getCause() != null && !(cause instanceof ContainerNavigation.NavigationException)) {
            cause = cause.getCause();
        }

        return cause.getMessage();
    }

    /** Sets the whole queue aside and lets go of the menu; the popup asks to retry or cancel */
    private static void stall(String reason) {
        WynnExtras.LOGGER.warn("[GuildMap] Territory changes stopped: {}", reason);
        List<Entry> left = new ArrayList<>();

        if (awaitingTax != null) {
            left.add(awaitingTax);
            cancelPromptUntil = System.nanoTime() + 15_000_000_000L;
        }

        for (Entry e : queue) {
            // Reading the screen again needs no asking
            if (!(e.op instanceof Load)) {
                left.add(e);
            }

            if (e.op instanceof ApplyLoadout || e.op instanceof LoadLoadout || e.op instanceof EditLoadout) {
                e.clicks = 0;
                e.restarted = false;
                e.towerDone = false;
                e.bonusDone = false;
            }

            e.updates = 0;
            e.updateSlot = -1;
            e.attempts = 0;
        }

        generation++;
        queue.clear();
        inFlight = false;
        awaitingTax = null;
        awaitingReopen = false;
        highPingSince = 0;
        release();

        if (left.isEmpty()) {
            changed();

            return;
        }

        stalled = left;
        stallReason = reason;
        stalledNow = true;
        changed();
    }

    private static boolean pingTooHigh(MinecraftClient client, long now) {
        PlayerListEntry self = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());

        if (self == null || self.getLatency() <= PING_LIMIT_MS) {
            highPingSince = 0;

            return false;
        }

        if (highPingSince == 0) {
            highPingSince = now;
        }

        return now - highPingSince > PING_GRACE_NANOS;
    }

    private static void hold(boolean on) {
        holding = on;
        GuildMapConfig c = WynnExtrasConfig.INSTANCE.guildMap;
        ContainerNavigationRuntime.suppression(c.hideGuildContainer);
        ContainerNavigationRuntime.holdAll(on && c.hideGuildContainer);
    }

    /** Closes the open menu with the server without ending the hold that keeps guild menus hidden */
    private static void quietClose() {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player == null || client.player.currentScreenHandler == client.player.playerScreenHandler) {
            return;
        }

        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new CloseHandledScreenC2SPacket(client.player.currentScreenHandler.syncId));
        }

        client.player.currentScreenHandler.onClosed(client.player);
        client.player.currentScreenHandler = client.player.playerScreenHandler;
    }

    private static void release() {
        place = Place.CLOSED;
        atTerritory = null;
        lastSnapshot = null;
        ContainerNavigationRuntime.forceClose();
        hold(false);
        // A menu the server sends after a step gave up is closed instead of shown over the map
        ContainerNavigationRuntime.swallowLate(LATE_MENU_MILLIS);
    }

    private static void changed() {
        VERSION.incrementAndGet();
    }

    // Reading menus

    private static Known knownFor(String territory) {
        return known.computeIfAbsent(GuildProfile.key(territory), k -> new Known());
    }

    /** The server's level, or the Territories menu's when the upgrade menu has not been opened yet */
    private static int knownLevel(String territory, QuickAction action) {
        Integer level = knownFor(territory).levels.get(action.id());

        if (level != null) {
            return level;
        }

        GuildProfile.TerritoryDetail detail = GuildProfile.detail(territory);

        if (detail == null) {
            return 0;
        }

        for (Map.Entry<String, Integer> e : detail.upgrades().entrySet()) {
            if (bestAction(e.getKey()) == action) {
                return e.getValue();
            }
        }

        return 0;
    }

    private static void readLevels(String territory, ContainerSnapshot snapshot, boolean bonus) {
        Known k = knownFor(territory);

        for (QuickAction action : ACTIONS) {
            if (action.bonus() != bonus) {
                continue;
            }

            int level = levelOf(snapshot, action);

            if (level >= 0) {
                k.levels.put(action.id(), level);
            }
        }
    }

    private static void readTerritoryScreen(String territory, ContainerSnapshot snapshot) {
        if (territory == null) {
            return;
        }

        Known k = knownFor(territory);
        Route route = parseRoute(snapshot);
        // Any territory screen opened from the map can set the resource tick, which the guild menu read may have missed
        GuildProfile.readTick(snapshot);

        if (route != null) {
            k.route = route;
            RouteIndex.observed(territory, route);
        }

        for (ItemSnapshot item : snapshot.containerItems()) {
            String name = GuildProfile.clean(item.name());

            if (name.contains("Guild Tower")) {
                k.towerStats = GuildProfile.cleanLore(item);
            } else if (name.equalsIgnoreCase("Set as HQ")) {
                boolean set = String.join(" ", GuildProfile.cleanLore(item)).toLowerCase(Locale.ROOT).contains("is set");

                // There is one headquarters, so every other territory read before stops being it
                if (set) {
                    for (Known other : known.values()) {
                        if (other != k && Boolean.TRUE.equals(other.hq)) {
                            other.hq = false;
                        }
                    }
                }

                k.hq = set;
            } else if (name.equalsIgnoreCase("Resources")) {
                k.resources = parseResources(GuildProfile.cleanLore(item));
            } else if (name.equalsIgnoreCase("Taxes")) {
                int tax = -1, ally = -1;

                for (String line : GuildProfile.cleanLore(item)) {
                    Matcher m = PERCENT.matcher(line);

                    if (!line.toLowerCase(Locale.ROOT).contains("tax") || !m.find()) {
                        continue;
                    }

                    if (line.toLowerCase(Locale.ROOT).contains("ally")) {
                        ally = Integer.parseInt(m.group("n"));
                    } else {
                        tax = Integer.parseInt(m.group("n"));
                    }
                }

                Taxes read = new Taxes(tax, ally);

                if (!read.equals(k.taxes)) {
                    taxVersion++;
                }

                k.taxes = read;
            }
        }
    }

    private static Resources parseResources(List<String> lore) {
        List<ResourceLine> lines = new ArrayList<>();
        String bonus = "", nextTier = "";
        String type = null;
        long perHour = 0;

        for (String line : lore) {
            Matcher m = RESOURCE_PER_HOUR.matcher(line);

            if (m.find()) {
                type = m.group("t").toUpperCase(Locale.ROOT);
                perHour = Long.parseLong(m.group("n").replace("+", ""));

                continue;
            }

            m = RESOURCE_STORED.matcher(line);

            if (m.find() && type != null) {
                long traversing = 0;

                if (m.group("t") != null) {
                    traversing = Long.parseLong(m.group("t"));
                }

                lines.add(new ResourceLine(type, perHour, Long.parseLong(m.group("s")), Long.parseLong(m.group("c")), traversing));
                type = null;

                continue;
            }

            m = TREASURY_BONUS.matcher(line);

            if (m.find()) {
                bonus = m.group("v").trim();

                continue;
            }

            m = NEXT_TIER.matcher(line);

            if (m.find()) {
                nextTier = m.group("v").trim();
            }
        }

        return new Resources(List.copyOf(lines), bonus, nextTier);
    }

    private static Route parseRoute(ContainerSnapshot snapshot) {
        for (ItemSnapshot item : snapshot.containerItems()) {
            if (!GuildProfile.clean(item.name()).contains("Trading Route")) {
                continue;
            }

            String tax = "", style = "", borders = "";
            List<String> path = new ArrayList<>();

            for (String raw : item.lore()) {
                String line = GuildProfile.clean(raw);

                if (line.isEmpty()) {
                    continue;
                }

                if (line.startsWith("Route Tax:")) {
                    tax = line.substring(10).trim();
                } else if (line.startsWith("Style:")) {
                    style = line.substring(6).trim();
                } else if (line.startsWith("Borders:")) {
                    borders = line.substring(8).trim();
                } else if (startsWithGlyph(raw)) {
                    Matcher stop = ROUTE_STOP.matcher(stripLeading(line).replace("(HQ)", "").trim());

                    if (!stop.matches() || stop.group("name").isBlank()) {
                        continue;
                    }

                    String name = stop.group("name").trim();
                    path.add(name);

                    if (stop.group("tax") != null) {
                        noteRouteTax(name, Integer.parseInt(stop.group("tax")), stop.group("tag"));
                    }
                }
            }

            return new Route(tax, style.toLowerCase(Locale.ROOT).startsWith("fast"),
                    borders.toLowerCase(Locale.ROOT).startsWith("closed"), List.copyOf(path));
        }

        return null;
    }

    private static boolean startsWithGlyph(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);

            if (c == '§') {
                i++;

                continue;
            }

            if (Character.isWhitespace(c)) {
                continue;
            }

            return c > 127;
        }

        return false;
    }

    private record RouteTax(int tax, String tag) {}

    // Taxes other guilds charge, as trading routes list them
    private static final Map<String, RouteTax> ROUTE_TAXES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Pattern ROUTE_STOP = Pattern.compile(
            "^(?<name>.+?)\\s*(?:\\((?<tax>\\d+)\\s*%\\))?\\s*(?:\\[(?<tag>[^\\]]*)])?\\s*$");

    private static void noteRouteTax(String territory, int tax, String tag) {
        String owner = "";

        if (tag != null) {
            owner = tag.trim();
        }

        RouteTax read = new RouteTax(tax, owner);

        if (!read.equals(ROUTE_TAXES.put(GuildProfile.key(territory), read))) {
            taxVersion++;
        }
    }

    /**
     * The tax a territory charges guilds passing through: read from its own screen, else from a trading route that
     * went through it while the same guild held it; -1 when neither is known
     */
    public static int knownTax(String territory, String owner) {
        int read = taxOf(territory);

        if (read >= 0) {
            return read;
        }

        RouteTax seen = ROUTE_TAXES.get(GuildProfile.key(territory));

        if (seen == null || owner != null && !seen.tag().isEmpty() && !seen.tag().equalsIgnoreCase(owner)) {
            return -1;
        }

        return seen.tax();
    }

    private static String stripLeading(String text) {
        int start = 0;

        while (start < text.length() && !Character.isLetterOrDigit(text.charAt(start))) {
            start++;
        }

        return text.substring(start);
    }

    // Item and upgrade names repeat endlessly, and levels are looked up every frame
    private static final Map<String, java.util.Optional<QuickAction>> BEST_ACTIONS = new java.util.concurrent.ConcurrentHashMap<>();

    static QuickAction bestAction(String name) {
        return BEST_ACTIONS.computeIfAbsent(name, n -> java.util.Optional.ofNullable(findAction(n))).orElse(null);
    }

    private static QuickAction findAction(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        QuickAction best = null;

        for (QuickAction action : ACTIONS) {
            String wanted = action.menuName().toLowerCase(Locale.ROOT);

            if (lower.contains(wanted) && (best == null || wanted.length() > best.menuName().length())) {
                best = action;
            }
        }

        return best;
    }

    private static int levelOf(ContainerSnapshot snapshot, QuickAction action) {
        for (ItemSnapshot item : snapshot.containerItems()) {
            String name = GuildProfile.clean(item.name());

            if (bestAction(name) != action) {
                continue;
            }

            Matcher m = LEVEL.matcher(name);

            if (m.find()) {
                return Integer.parseInt(m.group("n"));
            }

            m = LEVEL_LOOSE.matcher(name);

            if (m.find()) {
                return Integer.parseInt(m.group("n"));
            }

            for (String line : GuildProfile.cleanLore(item)) {
                m = LEVEL_LOOSE.matcher(line);

                if (m.find() && !line.toLowerCase(Locale.ROOT).contains("next")) {
                    return Integer.parseInt(m.group("n"));
                }
            }
        }

        return -1;
    }

    private static boolean inLevelMenu(ContainerSnapshot snapshot, boolean bonus) {
        int found = 0;

        for (QuickAction action : ACTIONS) {
            if (action.bonus() == bonus && levelOf(snapshot, action) >= 0) {
                found++;
            }
        }

        return found >= 3;
    }

    private static boolean inTerritoryScreen(ContainerSnapshot snapshot) {
        return hasItem(snapshot, "Guild Tower") && hasItem(snapshot, "Bonus") && !GuildProfile.isTerritoriesMenu(snapshot);
    }

    private static boolean hasItem(ContainerSnapshot snapshot, String text) {
        String wanted = text.toLowerCase(Locale.ROOT);

        for (ItemSnapshot item : snapshot.containerItems()) {
            if (GuildProfile.clean(item.name()).toLowerCase(Locale.ROOT).contains(wanted)) {
                return true;
            }
        }

        return false;
    }

    private static String signature(ContainerSnapshot snapshot) {
        StringBuilder sb = new StringBuilder();

        for (ItemSnapshot item : snapshot.containerItems()) {
            sb.append(GuildProfile.clean(item.name())).append('|');
        }

        return sb.toString();
    }

    private static Taxes applyTax(Taxes taxes, SetTax t) {
        if (t.ally()) {
            return new Taxes(taxes.tax(), t.value());
        }

        return new Taxes(t.value(), taxes.ally());
    }

    private static void enqueue(Entry entry) {
        queue.add(entry);
        changed();
    }
}
