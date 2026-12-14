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

    private enum Place { CLOSED, TERRITORIES, TERRITORY, TOWER, BONUS, LOADOUTS, SELECT }

    private sealed interface Op permits Load, Level, Style, Borders, SetTax, ReadLoadouts, ApplyLoadout {}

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
    }

    private static final Pattern RESOURCE_PER_HOUR = Pattern.compile("^\\D*?(?<n>[+-]?\\d+) (?<t>Emeralds|Ore|Wood|Fish|Crops) per Hour");
    private static final Pattern RESOURCE_STORED = Pattern.compile("^\\D*?(?<s>\\d+)/(?<c>\\d+) stored(?:\\s*\\((?<t>\\d+) traversing\\))?");
    private static final Pattern TREASURY_BONUS = Pattern.compile("Treasury Generation Bonus:\\s*(?<v>.+)$");
    private static final Pattern NEXT_TIER = Pattern.compile("Next Tier in\\s*(?<v>.+)$");
    private static final Pattern LEVEL = Pattern.compile("\\[Lv\\.?\\s*(?<n>\\d+)]");
    private static final Pattern PERCENT = Pattern.compile("(?<n>\\d+)\\s*%");
    private static final Pattern TAX_PROMPT = Pattern.compile("tax value between", Pattern.CASE_INSENSITIVE);
    private static final int TOWER_MAX_LEVEL = 11;
    private static final Duration STEP_TIMEOUT = Duration.ofSeconds(4);
    private static final long WATCHDOG_NANOS = 10_000_000_000L;
    private static final long TAX_PROMPT_NANOS = 8_000_000_000L;
    // After the tax value is sent the server reopens the territory menu; it is waited for this long
    private static final long REOPEN_NANOS = 3_000_000_000L;
    private static final long RELEASE_IDLE_NANOS = 8_000_000_000L;
    private static final int PING_LIMIT_MS = 1500;
    private static final long PING_GRACE_NANOS = 3_000_000_000L;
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
    private static long awaitingTaxSince;
    private static boolean awaitingReopen;
    private static boolean holding;
    private static long awaitingReopenSince;
    private static long highPingSince;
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
        if (territories.isEmpty()) {
            return;
        }

        WynnExtras.LOGGER.info("[GuildMap] Queued loadout '{}' for {}", name, territories);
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

        int level = knownLevel(popupTerritory, action);

        for (Entry e : queue) {
            if (e.territory.equals(popupTerritory) && e.op instanceof Level l && l.action() == action) {
                level = Math.clamp(level + l.delta(), 0, maxLevel(action));
            }
        }

        return level;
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

    public static void level(QuickAction action, int delta) {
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
        Route shown = route();

        if (popupTerritory == null || shown == null || shown.fastest() == fastest && !global) {
            return;
        }

        enqueue(new Entry(popupTerritory, new Style(fastest, global)));
    }

    public static void borders(boolean closed, boolean global) {
        Route shown = route();

        if (popupTerritory == null || shown == null || shown.closed() == closed && !global) {
            return;
        }

        enqueue(new Entry(popupTerritory, new Borders(closed, global)));
    }

    /** Sets the tax or ally tax; {@code all} applies it to every territory */
    public static void tax(boolean ally, int value, boolean all) {
        if (popupTerritory == null) {
            return;
        }

        enqueue(new Entry(popupTerritory, new SetTax(ally, Math.clamp(value, TAX_MIN, TAX_MAX), all)));
    }

    /** Puts the set-aside changes back in the queue */
    public static void retry() {
        if (!stalledNow) {
            return;
        }

        WynnExtras.LOGGER.info("[GuildMap] Retrying {} territory changes", stalled.size());
        stalledNow = false;
        queue.addAll(stalled);
        stalled = List.of();
        changed();
    }

    /** Drops the set-aside changes, so the popup shows what the server last confirmed */
    public static void cancel() {
        if (!stalledNow) {
            return;
        }

        WynnExtras.LOGGER.info("[GuildMap] Cancelled {} territory changes", stalled.size());
        stalledNow = false;
        stalled = List.of();
        changed();
    }

    /** Clears everything and lets go of the hidden menu, for a disconnect, a reload or the map closing */
    public static void reset(String reason) {
        boolean held = holdsMenu();

        if (held || stalledNow) {
            WynnExtras.LOGGER.info("[GuildMap] Territory changes cleared ({})", reason);
        }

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

            if (reopened && !(client.currentScreen instanceof HandledScreen<?>)) {
                quietClose();
            }

            return;
        }

        if (queue.isEmpty()) {
            // An idle menu is let go so the map's own reads can run again, at once when the popup is closed
            if (place == Place.CLOSED && holding) {
                release();
            } else if (place != Place.CLOSED && (popupTerritory == null || now - idleSince > RELEASE_IDLE_NANOS)) {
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
        if (head.op instanceof ReadLoadouts || head.op instanceof ApplyLoadout) {
            loadoutStep(head);

            return;
        }

        if (place == Place.LOADOUTS || place == Place.SELECT) {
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

        if (place == Place.TERRITORIES) {
            step(fromOpen().activate(ContainerNavigation.Activation.itemName("Territory Loadouts")),
                    TerritorySession::inLoadoutsMenu, snapshot -> {
                        place = Place.LOADOUTS;
                        atTerritory = null;
                    });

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
        WynnExtras.LOGGER.info("[GuildMap] Read {} territory loadouts", loadouts.size());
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
            step(fromOpen().activate(ContainerNavigation.Activation.slot(0)), s -> true, snapshot -> head.clicks = 2);

            return;
        }

        step(fromOpen().activate(ContainerNavigation.Activation.slot(0)), s -> true, snapshot -> {
            WynnExtras.LOGGER.info("[GuildMap] Applied loadout '{}' to {}", a.name(), a.territories());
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

    private static void leaveLoadouts() {
        quietClose();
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
                fromOpen().activate(ContainerNavigation.Activation.itemName("Taxes"), button).timeout(STEP_TIMEOUT).read()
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
        if (awaitingTax == null || !TAX_PROMPT.matcher(text).find()) {
            return;
        }

        Entry entry = awaitingTax;
        SetTax t = (SetTax) entry.op;
        MinecraftClient client = MinecraftClient.getInstance();
        awaitingTax = null;

        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendChatMessage(Integer.toString(t.value()));
            WynnExtras.LOGGER.info("[GuildMap] Sent tax {} for {}", t.value(), entry.territory);
        }

        Known k = knownFor(entry.territory);
        k.taxes = applyTax(k.taxes, t);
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

    private static void run(ContainerNavigation navigation, Predicate<ContainerSnapshot> done, Consumer<ContainerSnapshot> then, int rereads) {
        int gen = generation;
        inFlight = true;
        stepStartedAt = System.nanoTime();
        changed();

        try {
            navigation.timeout(STEP_TIMEOUT).read().whenComplete((snapshot, error) -> MinecraftClient.getInstance().execute(() -> {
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

                if (rereads < REREADS) {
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
        }

        for (Entry e : queue) {
            // Reading the screen again needs no asking
            if (!(e.op instanceof Load)) {
                left.add(e);
            }

            if (e.op instanceof ApplyLoadout) {
                e.clicks = 0;
                e.restarted = false;
            }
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

        if (route != null) {
            k.route = route;
        }

        for (ItemSnapshot item : snapshot.containerItems()) {
            String name = GuildProfile.clean(item.name());

            if (name.contains("Guild Tower")) {
                k.towerStats = GuildProfile.cleanLore(item);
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

                k.taxes = new Taxes(tax, ally);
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
                    String name = stripLeading(line).replace("(HQ)", "").trim();

                    if (!name.isEmpty()) {
                        path.add(name);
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

    private static String stripLeading(String text) {
        int start = 0;

        while (start < text.length() && !Character.isLetterOrDigit(text.charAt(start))) {
            start++;
        }

        return text.substring(start);
    }

    static QuickAction bestAction(String name) {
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
