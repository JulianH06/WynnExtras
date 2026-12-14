package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.event.ChatEvent;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.compat.wynntils.WynntilsCompat;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.containernav.ContainerNavigation;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.ContainerSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigation.ItemSnapshot;
import julianh06.wynnextras.utils.containernav.ContainerNavigationRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.neoforged.bus.api.SubscribeEvent;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Port of SlateEco's GuildProfile and GuildTerritories. The player's guild comes from the Character Info menu
 * (compass), then {@code /gu manage} gives the owned territories, and its Territories pages give each territory's
 * upgrades, alerts and treasury bonus. One territory's settings screen gives the resource tick countdown.
 * Every menu is opened hidden through {@link ContainerNavigation}.
 */
@WEModule
public final class GuildProfile {
    public record TerritoryAlert(String title, String description) {}

    public record TerritoryDetail(String name, boolean headquarters, boolean hasAlerts, Double treasuryBonus,
                                  List<TerritoryAlert> alerts, Map<String, Integer> upgrades, Instant readAt,
                                  int page, int slot, List<ResourceInfo> resources) {}

    private static final long ATTEMPT_NANOS = 8_000_000_000L;
    private static final long RETRY_NANOS = 15_000_000_000L;
    private static final long RECHECK_NANOS = 150_000_000L;
    private static final int COMPASS_SLOT = 36 + 7;
    private static final int GUILD_INFO_SLOT = 26;
    private static final int MAX_PAGES = 30;
    private static final String[] RESOURCE_ORDER = {"EMERALDS", "ORE", "WOOD", "FISH", "CROPS"};

    private static final Pattern MANAGE_TITLE = Pattern.compile("^(?<guild>.+?)\\s*:\\s*Manage$");
    private static final Pattern GUILD_NAME_LINE = Pattern.compile("^(?<name>\\p{L}[\\p{L}\\s']*?)\\s*\\[(?<tag>[A-Za-z]{3,4})]$");
    private static final Pattern RANK_LINE = Pattern.compile("^Rank:\\s*(?<rank>[A-Za-z]+)$");
    private static final Pattern JOINED_MESSAGE = Pattern.compile("You have joined (?<guild>[A-Za-z\\s']+?)!\\s*$");
    private static final Pattern LEFT_MESSAGE = Pattern.compile("You have left [A-Za-z\\s']+?!\\s*$");
    private static final Pattern TERRITORY_NAME = Pattern.compile("^(?:\\[!]\\s*)?(?<name>.+?)(?<hq>\\s*\\(HQ\\))?$");
    private static final Pattern TREASURY_BONUS_LINE = Pattern.compile("Treasury Bonus:\\s*(?<n>[\\d.]+)\\s*%");
    private static final Pattern UPGRADE_LINE = Pattern.compile("^[-–]\\s*(?<name>.+?)\\s*\\[Lv\\.?\\s*(?<level>\\d+)]$");
    private static final Pattern TERRITORY_FOOTER = Pattern.compile("Left-Click to view territory|Click to Select|Click to Unselect", Pattern.CASE_INSENSITIVE);
    private static final Pattern GENERATION_LINE = Pattern.compile("^\\D*\\+(?<n>\\d+) (?<t>Emeralds|Ore|Wood|Fish|Crops) per Hour");
    private static final Pattern STORAGE_LINE = Pattern.compile("^\\D*?(?<c>\\d+)/(?<m>\\d+) stored");
    private static final Pattern TERRITORIES_TITLE = Pattern.compile(":\\s*Territories$");
    private static final Pattern RESOURCE_TICK_LINE = Pattern.compile("Resources move every (?<p>\\d+)s\\s*\\((?<r>\\d+)s\\)");

    private enum Stage { IDLE, IDENTITY, DETAILS, TERRITORIES }

    private static final Object GATE = new Object();
    private static final AtomicInteger VERSION = new AtomicInteger();

    private static String name, tag, rank, headquarters;
    private static Set<String> territories = new HashSet<>();
    private static Map<String, TerritoryDetail> details = new HashMap<>();
    private static Map<String, TerritoryDetail> building = new HashMap<>();

    private static Stage stage = Stage.IDLE;
    private static boolean detailsPending, refreshWanted;
    private static long deadline, lastAttempt = Long.MIN_VALUE / 2;
    private static int pageCount, staleRetries, tickRetries;
    private static Runnable retry;
    private static long retryAt;

    private static double tickPeriod;
    private static long tickNextAt;

    /** Public so WynnExtras' module loader can create the chat listener */
    public GuildProfile() { ; }

    // Queries

    /** The guild name, "" when the player has no guild, null while still unknown */
    public static String name() {
        synchronized (GATE) {
            return name;
        }
    }

    public static String tag() {
        synchronized (GATE) {
            return tag;
        }
    }

    public static boolean isKnown() {
        return name() != null;
    }

    public static boolean hasGuild() {
        String current = name();

        return current != null && !current.isEmpty();
    }

    /** Changes whenever the guild or its territory details are (re)learned */
    public static int version() {
        return VERSION.get();
    }

    /** Territories owned by the player's guild, by API owner or from the guild menu */
    public static boolean owns(TerritoryView t) {
        if (t == null) {
            return false;
        }

        synchronized (GATE) {
            if (name == null || name.isEmpty()) {
                return false;
            }

            return name.equalsIgnoreCase(t.guild()) || tag != null && tag.equalsIgnoreCase(t.prefix())
                    || territories.contains(t.name());
        }
    }

    public static TerritoryDetail detail(String territory) {
        synchronized (GATE) {
            return details.get(territory);
        }
    }

    /** Seconds until the next resource tick, or -1 while unknown. Counts down locally and wraps every period */
    public static double resourceTickRemaining() {
        if (tickPeriod <= 0) {
            return -1;
        }

        double left = ((tickNextAt - System.nanoTime()) / 1e9) % tickPeriod;

        if (left < 0) {
            left += tickPeriod;
        }

        return left;
    }

    private static GuildMapConfig cfg() {
        return WynnExtrasConfig.INSTANCE.guildMap;
    }

    // Lifecycle

    /** Per tick upkeep: timeouts, delayed re-reads and chaining the queries one after another */
    public static void tick(MinecraftClient client) {
        adoptWynntilsGuild();
        long now = System.nanoTime();

        if (retry != null && now >= retryAt) {
            Runnable due = retry;
            retry = null;
            due.run();
        }

        if (stage != Stage.IDLE && now > deadline) {
            WynnExtras.LOGGER.warn("[GuildMap] Guild query timed out at stage {}", stage);

            if (stage == Stage.TERRITORIES) {
                finishTerritories(!building.isEmpty() && pageCount > 0);
            }

            closeHiddenMenus();

            stage = Stage.IDLE;
            detailsPending = false;
            holdHidden(false);
        }

        if (stage != Stage.IDLE || !hasGuild()) {
            return;
        }

        if ((detailsPending || refreshWanted) && hiddenMenuOpen(client)) {
            ContainerNavigationRuntime.forceClose();

            return;
        }

        if (detailsPending) {
            startDetails();
        } else if (refreshWanted) {
            refreshWanted = false;
            startTerritories();
        }
    }

    /** Learns the guild if it is still unknown and queues a fresh territory read; call when the map opens */
    public static void onMapOpened(MinecraftClient client) {
        if (!MinecraftUtils.isOnWynncraft()) {
            return;
        }

        if (cfg().readTerritoryDetails) {
            refreshWanted = true;
        }

        long now = System.nanoTime();

        if (stage != Stage.IDLE || now - lastAttempt < RETRY_NANOS) {
            return;
        }

        adoptWynntilsGuild();

        if (name() != null) {
            return;
        }

        lastAttempt = now;
        startIdentity();
    }

    /** Drops pending menu steps and closes a hidden menu left open; call when the map closes */
    public static void onMapClosed() {
        if (stage == Stage.TERRITORIES) {
            finishTerritories(!building.isEmpty());
        }

        if (stage != Stage.IDLE) {
            stage = Stage.IDLE;
            detailsPending = false;
        }

        retry = null;
        holdHidden(false);
        closeHiddenMenus();
    }

    @SubscribeEvent
    public void onChat(ChatEvent event) {
        onMessage(clean(event.message.getString()));
    }

    /** Keeps the guild current from Wynncraft's join and leave messages */
    public static void onMessage(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }

        Matcher joined = JOINED_MESSAGE.matcher(text);

        if (joined.find()) {
            synchronized (GATE) {
                name = joined.group("guild").trim();
                tag = null;
                rank = "Recruit";
                territories = new HashSet<>();
                details = new HashMap<>();
                headquarters = null;
            }

            detailsPending = true;
            VERSION.incrementAndGet();
        } else if (LEFT_MESSAGE.matcher(text).find()) {
            synchronized (GATE) {
                name = "";
                tag = null;
                rank = null;
                territories = new HashSet<>();
                details = new HashMap<>();
                headquarters = null;
            }

            detailsPending = false;
            VERSION.incrementAndGet();
        }
    }

    // Identity: Wynntils, or the Character Info menu

    /**
     * Wynntils already reads the guild from the Character Info menu on join, and a second compass click at the
     * same time collides with its query, so its result is used whenever it has one
     */
    private static void adoptWynntilsGuild() {
        if (name() != null || stage != Stage.IDLE || !WynntilsCompat.isLoaded()) {
            return;
        }

        try {
            Class<?> models = WynntilsCompat.requireClass("com.wynntils.core.components.Models");
            Object guild = models.getField("Guild").get(null);

            if (!Boolean.TRUE.equals(guild.getClass().getMethod("isInGuild").invoke(guild))) {
                return;
            }

            Object guildName = guild.getClass().getMethod("getGuildName").invoke(guild);

            if (!(guildName instanceof String found) || found.isBlank()) {
                return;
            }

            synchronized (GATE) {
                name = found.trim();
                tag = null;
            }

            detailsPending = true;
            VERSION.incrementAndGet();
            WynnExtras.LOGGER.info("[GuildMap] Guild from Wynntils: {}", found);
        } catch (ReflectiveOperationException | RuntimeException e) {
            WynnExtras.LOGGER.debug("[GuildMap] Wynntils guild unavailable: {}", e.getMessage());
        }
    }


    private static void startIdentity() {
        WynnExtras.LOGGER.info("[GuildMap] Opening the Character Info menu (compass) to learn the player's guild");
        start(Stage.IDENTITY);
        detailsPending = true;
        read(ContainerNavigation.fromInventoryClick(COMPASS_SLOT), GuildProfile::onIdentity);
    }

    private static void onIdentity(ContainerSnapshot snapshot) {
        stage = Stage.IDLE;

        if (snapshot == null) {
            detailsPending = false;
            WynnExtras.LOGGER.warn("[GuildMap] Character Info menu could not be read");

            return;
        }

        List<ItemSnapshot> items = snapshot.containerItems();
        ItemSnapshot guildItem = snapshot.item(GUILD_INFO_SLOT).filter(ItemSnapshot::containerSlot).orElse(null);
        List<ItemSnapshot> ordered = new ArrayList<>();

        // Prefer the guild item, but tolerate layout changes by scanning every item's lore
        if (guildItem != null) {
            ordered.add(guildItem);
        }

        ordered.addAll(items);

        for (ItemSnapshot item : ordered) {
            String foundName = null, foundTag = null, foundRank = null;

            for (String line : cleanLore(item)) {
                Matcher guild = GUILD_NAME_LINE.matcher(line);
                Matcher rankLine = RANK_LINE.matcher(line);

                if (foundName == null && guild.matches()) {
                    foundName = guild.group("name");
                    foundTag = guild.group("tag");
                } else if (rankLine.matches()) {
                    foundRank = rankLine.group("rank");
                }
            }

            if (foundName == null) {
                continue;
            }

            synchronized (GATE) {
                name = foundName;
                tag = foundTag;
                rank = foundRank;
            }

            VERSION.incrementAndGet();
            WynnExtras.LOGGER.info("[GuildMap] Guild: {} [{}]", foundName, foundTag);

            return;
        }

        detailsPending = false;
        WynnExtras.LOGGER.info("[GuildMap] No guild found in '{}' ({} items)", snapshot.containerName(), items.size());

        if (guildItem != null) {
            // The guild slot exists but names no guild: the player is not in one
            synchronized (GATE) {
                name = "";
                tag = null;
                rank = null;
            }

            VERSION.incrementAndGet();
        }
    }

    // Details: /gu manage

    private static void startDetails() {
        detailsPending = false;
        WynnExtras.LOGGER.info("[GuildMap] Running /gu manage to read the guild's territories");
        start(Stage.DETAILS);
        read(new ContainerNavigation("/gu manage"), GuildProfile::onDetails);
    }

    private static void onDetails(ContainerSnapshot snapshot) {
        stage = Stage.IDLE;

        if (snapshot == null) {
            WynnExtras.LOGGER.warn("[GuildMap] /gu manage could not be read");

            return;
        }

        Matcher title = MANAGE_TITLE.matcher(clean(snapshot.containerName()));

        if (!title.matches()) {
            WynnExtras.LOGGER.warn("[GuildMap] Unexpected guild menu title '{}'", snapshot.containerName());

            return;
        }

        Set<String> owned = new HashSet<>();
        String hq = null;

        for (ItemSnapshot item : snapshot.containerItems()) {
            if (!clean(item.name()).startsWith("Territories")) {
                continue;
            }

            for (String raw : cleanLore(item)) {
                // Entries look like "- Central Islands (HQ)"; the footer line is a hint, not a territory
                if (!raw.startsWith("-") && !raw.startsWith("–")) {
                    continue;
                }

                String territory = raw.replaceFirst("^[-–\\s]+", "");
                boolean isHq = territory.endsWith("(HQ)");

                if (isHq) {
                    territory = territory.substring(0, territory.length() - 4).trim();
                }

                if (territory.isEmpty()) {
                    continue;
                }

                owned.add(territory);

                if (isHq) {
                    hq = territory;
                }
            }
        }

        synchronized (GATE) {
            name = title.group("guild");
            territories = owned;
            headquarters = hq;
        }

        VERSION.incrementAndGet();
        WynnExtras.LOGGER.info("[GuildMap] Guild menu: {} ({} territories, HQ {})", title.group("guild"), owned.size(), hq);
    }

    // Territories: /gu manage > Territories, page by page, then one territory for the resource tick

    private static void startTerritories() {
        WynnExtras.LOGGER.info("[GuildMap] Reading guild territories (/gu manage > Territories)");
        start(Stage.TERRITORIES);
        holdHidden(true);
        building = new HashMap<>();
        pageCount = 0;
        staleRetries = 0;
        tickRetries = 0;
        read(new ContainerNavigation("/gu manage").activate(ContainerNavigation.Activation.itemName("Territories")).leaveOpen(),
                GuildProfile::onTerritoryPage);
    }

    private static void onTerritoryPage(ContainerSnapshot snapshot) {
        if (stage != Stage.TERRITORIES) {
            return;
        }

        deadline = System.nanoTime() + ATTEMPT_NANOS;

        if (snapshot == null) {
            finishTerritories(false);
            endTerritories();

            return;
        }

        if (!isTerritoriesMenu(snapshot)) {
            // The click may not have landed yet, so the snapshot can still be the previous menu
            if (staleRetries++ < 6) {
                WynnExtras.LOGGER.info("[GuildMap] Still on '{}', waiting for the Territories menu ({})", snapshot.containerName(), staleRetries);
                retryLater(() -> read(ContainerNavigation.fromOpenContainer().leaveOpen(), GuildProfile::onTerritoryPage));

                return;
            }

            endTerritories();

            return;
        }

        staleRetries = 0;
        pageCount++;
        boolean hasNext = false;

        for (ItemSnapshot item : snapshot.containerItems()) {
            String itemName = clean(item.name());

            if (itemName.toLowerCase(Locale.ROOT).contains("next page")) {
                hasNext = true;

                continue;
            }

            TerritoryDetail detail = parseTerritoryItem(itemName, cleanLore(item), Instant.now(), pageCount - 1, item.slot());

            if (detail != null) {
                building.put(detail.name(), detail);
            }
        }

        WynnExtras.LOGGER.info("[GuildMap] Territories page {}: {} territories so far", pageCount, building.size());

        if (hasNext && pageCount < MAX_PAGES) {
            read(ContainerNavigation.fromOpenContainer().activate(ContainerNavigation.Activation.itemName("Next Page")).leaveOpen(),
                    GuildProfile::onTerritoryPage);

            return;
        }

        int lastPage = pageCount - 1;
        finishTerritories(true);
        beginTickRead(lastPage);
    }

    /** The resource tick countdown only appears in a territory's settings screen, so one territory on the page is opened */
    private static void beginTickRead(int lastPage) {
        TerritoryDetail probe = null;
        List<TerritoryDetail> read;

        synchronized (GATE) {
            read = new ArrayList<>(details.values());
        }

        for (TerritoryDetail d : read) {
            if (d.page() == lastPage && !d.headquarters() && d.slot() >= 0) {
                probe = d;

                break;
            }
        }

        if (probe == null) {
            WynnExtras.LOGGER.info("[GuildMap] No territory to open for the resource tick");
            endTerritories();

            return;
        }

        read(ContainerNavigation.fromOpenContainer().activate(ContainerNavigation.Activation.slot(probe.slot())).leaveOpen(),
                GuildProfile::onTickRead);
    }

    private static void onTickRead(ContainerSnapshot snapshot) {
        if (stage != Stage.TERRITORIES) {
            return;
        }

        deadline = System.nanoTime() + ATTEMPT_NANOS;

        if (snapshot == null) {
            endTerritories();

            return;
        }

        // The snapshot can still be the Territories menu while the click is in flight
        if (isTerritoriesMenu(snapshot) && tickRetries++ < 10) {
            retryLater(() -> read(ContainerNavigation.fromOpenContainer().leaveOpen(), GuildProfile::onTickRead));

            return;
        }

        for (ItemSnapshot item : snapshot.containerItems()) {
            for (String line : item.lore()) {
                Matcher m = RESOURCE_TICK_LINE.matcher(clean(line));

                if (!m.find()) {
                    continue;
                }

                tickPeriod = Double.parseDouble(m.group("p"));
                tickNextAt = System.nanoTime() + (long) (Double.parseDouble(m.group("r")) * 1e9);
                WynnExtras.LOGGER.info("[GuildMap] Resource tick: every {}s, next in {}s", m.group("p"), m.group("r"));
            }
        }

        endTerritories();
    }

    private static void finishTerritories(boolean commit) {
        if (!commit || building.isEmpty()) {
            return;
        }

        synchronized (GATE) {
            details = building;
        }

        WynnExtras.LOGGER.info("[GuildMap] Read {} guild territories", building.size());
        building = new HashMap<>();
        VERSION.incrementAndGet();
    }

    private static void endTerritories() {
        stage = Stage.IDLE;
        retry = null;
        closeHiddenMenus();
        holdHidden(false);
    }

    /** Closes a menu kept open between steps, so a failed step never leaves one stuck and hidden */
    private static void closeHiddenMenus() {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player == null || client.player.currentScreenHandler == client.player.playerScreenHandler) {
            return;
        }

        ContainerNavigationRuntime.forceClose();
    }

    /** A server menu is open but not shown, left over from an earlier step that has not been closed yet */
    private static boolean hiddenMenuOpen(MinecraftClient client) {
        if (client.player == null || client.player.currentScreenHandler == client.player.playerScreenHandler) {
            return false;
        }

        return !(client.currentScreen instanceof HandledScreen<?>);
    }

    private static boolean isTerritoriesMenu(ContainerSnapshot snapshot) {
        if (TERRITORIES_TITLE.matcher(clean(snapshot.containerName())).find()) {
            return true;
        }

        for (ItemSnapshot item : snapshot.containerItems()) {
            List<String> lore = item.lore();

            if (!lore.isEmpty() && TERRITORY_FOOTER.matcher(clean(lore.getLast())).find()) {
                return true;
            }
        }

        return false;
    }

    // Parsing

    /** Parses one item of the Territories menu, or null when it is not a territory (pages, buttons, ...) */
    static TerritoryDetail parseTerritoryItem(String itemName, List<String> lore, Instant readAt, int page, int slot) {
        if (lore.isEmpty() || !TERRITORY_FOOTER.matcher(lore.getLast()).find()) {
            return null;
        }

        // Alerted territories carry a [!] badge glyph in front of the name, which is dropped up to the first letter
        String trimmed = itemName.trim();
        int nameStart = 0;

        while (nameStart < trimmed.length() && !Character.isLetterOrDigit(trimmed.charAt(nameStart))) {
            nameStart++;
        }

        boolean alertMarker = trimmed.substring(0, nameStart).contains("!");
        Matcher nameMatch = TERRITORY_NAME.matcher(trimmed.substring(nameStart));

        if (!nameMatch.matches()) {
            return null;
        }
        Double bonus = null;
        List<TerritoryAlert> alerts = new ArrayList<>();
        Map<String, Integer> upgrades = new LinkedHashMap<>();
        Map<String, Long> generation = new HashMap<>();
        Map<String, long[]> storage = new HashMap<>();
        String section = "";
        int storageIndex = 0;
        String alertTitle = null;
        List<String> description = new ArrayList<>();

        for (String line : lore) {
            if (line.startsWith("Alerts:")) {
                section = "alerts";

                continue;
            }

            if (line.startsWith("Upgrades:") || TERRITORY_FOOTER.matcher(line).find()) {
                if (alertTitle != null) {
                    alerts.add(new TerritoryAlert(alertTitle, String.join(" ", description)));
                    alertTitle = null;
                    description.clear();
                }

                if (line.startsWith("Upgrades:")) {
                    section = "upgrades";
                } else {
                    section = "";
                }

                continue;
            }

            Matcher g = GENERATION_LINE.matcher(line);
            Matcher st = STORAGE_LINE.matcher(line);
            Matcher t = TREASURY_BONUS_LINE.matcher(line);

            if (section.isEmpty() && g.find()) {
                generation.put(g.group("t").toUpperCase(Locale.ROOT), Long.parseLong(g.group("n")));

                continue;
            }

            if (section.isEmpty() && st.find()) {
                // Same symbols as the tooltip uses; the emerald line has none, so the menu's fixed order applies
                String type = RESOURCE_ORDER[Math.min(storageIndex, RESOURCE_ORDER.length - 1)];

                if (line.contains("Ⓑ")) {
                    type = "ORE";
                } else if (line.contains("Ⓒ")) {
                    type = "WOOD";
                } else if (line.contains("Ⓚ")) {
                    type = "FISH";
                } else if (line.contains("Ⓙ")) {
                    type = "CROPS";
                }

                storageIndex++;
                storage.put(type, new long[]{Long.parseLong(st.group("c")), Long.parseLong(st.group("m"))});

                continue;
            }

            if (t.find()) {
                bonus = Double.parseDouble(t.group("n"));

                continue;
            }

            if (section.equals("alerts")) {
                if (line.startsWith("-") || line.startsWith("–")) {
                    if (alertTitle != null) {
                        alerts.add(new TerritoryAlert(alertTitle, String.join(" ", description)));
                        description.clear();
                    }

                    alertTitle = line.replaceFirst("^[-–\\s]+", "");
                } else if (alertTitle != null) {
                    description.add(line);
                }
            } else if (section.equals("upgrades")) {
                Matcher u = UPGRADE_LINE.matcher(line);

                if (u.matches()) {
                    upgrades.put(u.group("name"), Integer.parseInt(u.group("level")));
                }
            }
        }

        if (alertTitle != null) {
            alerts.add(new TerritoryAlert(alertTitle, String.join(" ", description)));
        }

        List<ResourceInfo> resources = new ArrayList<>();

        for (String type : RESOURCE_ORDER) {
            long[] stored = storage.get(type);

            if (stored == null && !generation.containsKey(type)) {
                continue;
            }

            long current = -1, limit = -1;

            if (stored != null) {
                current = stored[0];
                limit = stored[1];
            }

            resources.add(new ResourceInfo(type, generation.getOrDefault(type, 0L), current, limit));
        }

        return new TerritoryDetail(stripGlyphs(nameMatch.group("name")), nameMatch.group("hq") != null,
                alertMarker || !alerts.isEmpty(), bonus, alerts, upgrades, readAt, page, slot, resources);
    }

    /** Strips formatting codes and the private use icon glyphs Wynncraft embeds in menu text */
    static String clean(String text) {
        if (text == null) {
            return "";
        }

        StringBuilder sb = new StringBuilder(text.length());

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == '§') {
                i++;

                continue;
            }

            int type = Character.getType(c);

            if (type == Character.PRIVATE_USE || type == Character.CONTROL || type == Character.FORMAT
                    || type == Character.SURROGATE || type == Character.UNASSIGNED) {
                continue;
            }

            sb.append(c);
        }

        return sb.toString().trim();
    }

    private static List<String> cleanLore(ItemSnapshot item) {
        List<String> lines = new ArrayList<>();

        for (String line : item.lore()) {
            String cleaned = clean(line);

            if (!cleaned.isEmpty()) {
                lines.add(cleaned);
            }
        }

        return lines;
    }

    /** The menu draws icon glyphs in front of names, which come through as stray non ASCII characters */
    private static String stripGlyphs(String text) {
        int start = 0;

        while (start < text.length() && !Character.isLetterOrDigit(text.charAt(start))) {
            start++;
        }

        return text.substring(start).trim();
    }

    // Navigation helpers

    private static void start(Stage next) {
        stage = next;
        deadline = System.nanoTime() + ATTEMPT_NANOS;
        ContainerNavigationRuntime.suppression(cfg().hideGuildContainer);
    }

    /** Hands the snapshot to {@code callback}, or null when the navigation failed */
    private static void read(ContainerNavigation navigation, Consumer<ContainerSnapshot> callback) {
        try {
            navigation.timeout(java.time.Duration.ofMillis(ATTEMPT_NANOS / 1_000_000)).read().whenComplete((snapshot, error) -> {
                if (error != null) {
                    WynnExtras.LOGGER.warn("[GuildMap] Guild menu step failed: {}", error.getMessage());
                    callback.accept(null);

                    return;
                }

                callback.accept(snapshot);
            });
        } catch (RuntimeException e) {
            WynnExtras.LOGGER.warn("[GuildMap] Guild menu step could not start: {}", e.getMessage());
            callback.accept(null);
        }
    }

    private static void retryLater(Runnable action) {
        retry = action;
        retryAt = System.nanoTime() + RECHECK_NANOS;
    }

    /** Keeps every server menu hidden while the territories are read, late open packets included */
    private static void holdHidden(boolean on) {
        ContainerNavigationRuntime.holdAll(on && cfg().hideGuildContainer);
    }
}
