package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.Bounds;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.ResourceInfo;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.Snapshot;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

public final class TerritoryStore {
    public static final String API = "api";
    public static final String ADVANCEMENT = "advancement";

    public static final TerritoryStore INSTANCE = new TerritoryStore();

    private final Map<String, Bounds> areas = new HashMap<>();
    private final Map<String, Map<String, Snapshot>> snapshots = new HashMap<>();
    private final Map<String, String> guildColors = new ConcurrentHashMap<>();
    private final AtomicInteger version = new AtomicInteger();
    // The last resolve, kept until the store changes; the same list each time lets callers cache by identity
    private List<TerritoryView> resolved;
    private int resolvedVersion = -1;

    /** Version is incremented whenever store content is changed, version() is thread safe */
    public int version() {
        return version.get();
    }

    public void setGuildColor(String prefix, String color) {
        if (!Objects.equals(guildColors.put(prefix, color), color)) {
            version.incrementAndGet();
        }
    }

    public synchronized boolean replaceSource(String source, Map<String, Snapshot> fresh, Map<String, Bounds> newAreas) {
        boolean changed = false;
        if (newAreas != null) {
            for (var e : newAreas.entrySet()) {
                if (!e.getValue().equals(areas.put(e.getKey(), e.getValue()))) {
                    changed = true;
                }
            }
        }

        for (var entry : snapshots.entrySet()) {
            if (!fresh.containsKey(entry.getKey()) && entry.getValue().remove(source) != null) {
                changed = true;
            }
        }

        for (var e : fresh.entrySet()) {
            Map<String, Snapshot> bySource = snapshots.computeIfAbsent(e.getKey(), k -> new HashMap<>());
            Snapshot old = bySource.get(source);
            Snapshot snap = e.getValue();
            boolean same = old != null && old.same(snap);

            if (!same) {
                changed = true;
            }

            bySource.put(source, same ? snap.withClaimedAt(old.claimedAt()) : snap);
        }

        if (changed) {
            version.incrementAndGet();
        }

        return changed;
    }

    public synchronized boolean updateAdvancements(Map<String, Snapshot> scanned) {
        boolean changed = false;
        for (var e : scanned.entrySet()) {
            Map<String, Snapshot> bySource = snapshots.computeIfAbsent(e.getKey(), k -> new HashMap<>());
            Snapshot fresh = e.getValue();
            Snapshot old = bySource.get(ADVANCEMENT);
            if (old != null) {
                if (old.same(fresh)) {
                    continue;
                }

                Instant at;

                if (!Objects.equals(old.guildName(), fresh.guildName()) || !Objects.equals(old.guildPrefix(), fresh.guildPrefix())) {
                    at = fresh.observedAt();
                } else {
                    at = old.claimedAt();
                }

                bySource.put(ADVANCEMENT, fresh.withClaimedAt(at));
            } else {
                bySource.put(ADVANCEMENT, fresh.withClaimedAt(null));
            }
            changed = true;
        }

        if (changed) {
            version.incrementAndGet();
        }

        return changed;
    }

    public synchronized List<TerritoryView> resolve() {
        int v = version.get();

        if (resolved != null && resolvedVersion == v) {
            return resolved;
        }

        resolved = List.copyOf(resolveFresh());
        resolvedVersion = v;

        return resolved;
    }

    private List<TerritoryView> resolveFresh() {
        List<TerritoryView> result = new ArrayList<>(areas.size());
        Comparator<Snapshot> byObserved = Comparator.comparing(Snapshot::observedAt);
        Comparator<Snapshot> byClaim = Comparator.comparing(Snapshot::claimedAt, Comparator.nullsFirst(Comparator.<Instant>naturalOrder())).thenComparing(byObserved);
        
        for (var e : areas.entrySet()) {
            String name = e.getKey();
            Collection<Snapshot> all = snapshots.getOrDefault(name, Map.of()).values();

            Snapshot owner = newest(all, s -> s.guildName() != null, byClaim);
            Snapshot routes = newest(all, s -> !s.routes().isEmpty(), byObserved);
            Snapshot treasury = newest(all, s -> s.treasury() != null, byObserved);
            Snapshot defences = newest(all, s -> s.defences() != null, byObserved);
            Snapshot resources = newest(all, s -> !s.resources().isEmpty(), byObserved);

            String guild = owner != null ? owner.guildName() : "No guild";
            String prefix = owner != null && owner.guildPrefix() != null ? owner.guildPrefix() : "";
            String color;
            
            if (owner == null) {
                color = "#808080";
            } else if (owner.guildColor() != null) {
                color = owner.guildColor();
            } else if (!prefix.isEmpty() && guildColors.containsKey(prefix)) {
                color = guildColors.get(prefix);
            } else {
                color = fallbackColor(prefix.isEmpty() ? guild : prefix);
            }

            result.add(new TerritoryView(name, e.getValue(), guild, prefix, color,
                    acquired(owner, all),
                    owner != null && owner.headquarters(),
                    routes != null ? routes.routes() : List.of(),
                    treasury != null ? treasury.treasury() : null,
                    defences != null ? defences.defences() : null,
                    resources != null ? resources.resources() : List.<ResourceInfo>of(),
                    owner != null ? owner.source() : ""));
        }

        return result;
    }

    private static Instant acquired(Snapshot owner, Collection<Snapshot> all) {
        if (owner == null) {
            return null;
        }

        if (API.equals(owner.source())) {
            return owner.claimedAt();
        }

        for (Snapshot s : all) {
            if (API.equals(s.source()) && sameGuild(s, owner)) {
                return s.claimedAt();
            }
        }

        return null;
    }

    private static boolean sameGuild(Snapshot a, Snapshot b) {
        if (a.guildPrefix() != null && b.guildPrefix() != null) {
            return a.guildPrefix().equals(b.guildPrefix());
        }

        return Objects.equals(a.guildName(), b.guildName());
    }

    private static Snapshot newest(Collection<Snapshot> all, Predicate<Snapshot> has, Comparator<Snapshot> order) {
        return all.stream().filter(has).max(order).orElse(null);
    }

    /** Wynntils' implementation of stable colour for guilds without a published one */
    public static String fallbackColor(String text) {
        int hash = 17;
        
        for (int i = 0; i < text.length(); i++) {
            hash = hash * 31 + text.charAt(i);
        }

        int r = 64 + (hash & 0xFF) % 192;
        int g = 64 + ((hash >> 8) & 0xFF) % 192;
        int b = 64 + ((hash >> 16) & 0xFF) % 192;

        return String.format("#%02x%02x%02x", r, g, b);
    }
}
