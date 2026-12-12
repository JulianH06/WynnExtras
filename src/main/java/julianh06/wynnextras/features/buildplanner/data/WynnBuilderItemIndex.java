package julianh06.wynnextras.features.buildplanner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;

/** Small runtime index that translates the numeric item IDs stored in WynnBuilder links. */
public final class WynnBuilderItemIndex {
    private static final WynnBuilderItemIndex INSTANCE = new WynnBuilderItemIndex();
    private final Map<VersionKey, Snapshot> snapshots = new ConcurrentHashMap<>();
    private final AtomicBoolean loading = new AtomicBoolean();
    private volatile String error = "";

    private WynnBuilderItemIndex() {}

    public static WynnBuilderItemIndex getInstance() {
        return INSTANCE;
    }

    public String name(int id) {
        String version = WynnBuilderVersions.latest();
        Snapshot snapshot = snapshots.get(key(version));
        return snapshot == null ? null : snapshot.references.get(id);
    }

    public String name(String version, int id) {
        return snapshot(version).references.get(id);
    }

    public Integer id(String name) {
        return id(WynnBuilderVersions.latest(), name);
    }

    public Integer id(String version, String name) {
        if (name == null) return null;
        return snapshot(version).ids.get(name.toLowerCase(Locale.ROOT));
    }

    public boolean isReady() {
        return snapshots.containsKey(key(WynnBuilderVersions.latest()));
    }

    public boolean isLoading() {
        return loading.get();
    }

    public String error() {
        return error;
    }

    public void fetchAll() {
        if (!loading.compareAndSet(false, true)) return;
        try {
            String version = WynnBuilderVersions.latest();
            snapshots.put(key(version), parse(
                    WynnBuilderDataFiles.read(WynnBuilderDataFiles.File.ITEMS)));
            error = "";
        } catch (RuntimeException exception) {
            error = "Could not load WynnBuilder item IDs.";
            PlannerLog.LOGGER.warn("Could not load WynnBuilder item IDs.", exception);
        } finally {
            loading.set(false);
        }
    }

    private Snapshot snapshot(String version) {
        return snapshots.computeIfAbsent(key(version), value -> parse(
                WynnBuilderDataFiles.read(value.version, WynnBuilderDataFiles.File.ITEMS)));
    }

    private VersionKey key(String version) {
        return new VersionKey(version, WynnBuilderDataFiles.revision(version));
    }

    private Snapshot parse(JsonElement root) {
        if (root == null || !root.isJsonObject()) throw new IllegalArgumentException("Missing item object");
        JsonElement source = root.getAsJsonObject().get("items");
        if (source == null || !source.isJsonArray()) throw new IllegalArgumentException("Missing items array");
        Map<Integer, String> parsed = new LinkedHashMap<>();
        Map<String, Integer> ids = new LinkedHashMap<>();
        Map<Integer, Integer> redirects = new LinkedHashMap<>();
        for (JsonElement element : source.getAsJsonArray()) {
            try {
                JsonObject item = element.getAsJsonObject();
                int id = item.get("id").getAsInt();
                if (item.has("remapID")) {
                    redirects.put(id, item.get("remapID").getAsInt());
                    continue;
                }
                String reference = string(item, "name");
                if (reference.isBlank()) reference = string(item, "displayName");
                if (!reference.isBlank()) {
                    parsed.put(id, reference);
                    ids.put(reference.toLowerCase(Locale.ROOT), id);
                    String displayName = string(item, "displayName");
                    if (!displayName.isBlank()) ids.putIfAbsent(displayName.toLowerCase(Locale.ROOT), id);
                }
            } catch (RuntimeException exception) {
                PlannerLog.LOGGER.debug("Skipping malformed WynnBuilder item index entry.", exception);
            }
        }
        redirects.forEach((id, target) -> {
            String reference = resolveRedirect(parsed, redirects, target);
            if (reference != null) parsed.put(id, reference);
        });
        if (parsed.isEmpty()) throw new IllegalArgumentException("WynnBuilder item index is empty");
        return new Snapshot(Map.copyOf(parsed), Map.copyOf(ids));
    }

    private static String resolveRedirect(
            Map<Integer, String> references, Map<Integer, Integer> redirects, int target
    ) {
        for (int guard = 0; guard < 32; guard++) {
            String reference = references.get(target);
            if (reference != null) return reference;
            Integer next = redirects.get(target);
            if (next == null || next == target) return null;
            target = next;
        }
        return null;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private record Snapshot(Map<Integer, String> references, Map<String, Integer> ids) {}
    private record VersionKey(String version, long revision) {}
}
