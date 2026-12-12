package julianh06.wynnextras.features.buildplanner.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;
import julianh06.wynnextras.features.buildplanner.WEBuilderRuntime;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.features.buildplanner.data.AtlasState;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Saves by stable tab ID: a removed screen must not overwrite the newly active tool's state. */
public final class ToolWorkspaceManager {
    private static final int SCHEMA_VERSION = 4;
    private static final Gson GSON = SavedBuildJson.create();
    private final Path file;
    private final List<Tab> tabs = new ArrayList<>();
    private final Map<String, CraftTarget> craftTargets = new java.util.LinkedHashMap<>();
    private final Map<Type, String> activeByType = new EnumMap<>(Type.class);
    private String activeId;
    private Type activeType = Type.BUILDER;
    private String written = "";
    private String error = "";
    private boolean unreadable;

    ToolWorkspaceManager(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) {
                JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) throw new JsonParseException("Tool workspace root is not an object");
                JsonObject root = parsed.getAsJsonObject();
                WorkspaceData data = GSON.fromJson(root, WorkspaceData.class);
                if (data == null || data.schemaVersion() != SCHEMA_VERSION || data.tabs() == null
                        || data.activeType() == null || data.activeByType() == null
                        || data.craftTargets() == null) {
                    throw new JsonParseException("Invalid tool workspace");
                }
                List<Tab> loaded = new ArrayList<>();
                HashSet<String> ids = new HashSet<>();
                for (TabData entry : data.tabs()) {
                    if (entry == null) throw new JsonParseException("Missing tab");
                    Tab tab;
                    try {
                        tab = new Tab(entry.id(), entry.type(), entry.name(), entry.build(),
                                entry.craftCode(), entry.atlas());
                    } catch (RuntimeException exception) {
                        if (entry.type() != Type.CRAFTER) throw exception;
                        unreadable = true;
                        error = "Some saved crafter tabs could not be loaded. Your saved tabs were not changed";
                        PlannerLog.LOGGER.warn("Skipping invalid saved crafter tab {}.", entry.id(), exception);
                        continue;
                    }
                    if (!ids.add(tab.id())) throw new JsonParseException("Duplicate tab ID");
                    loaded.add(tab);
                }
                if (loaded.isEmpty()) {
                    Tab fallback = builder("Build 1", emptyBuild("Build 1"));
                    loaded.add(fallback);
                    ids.add(fallback.id());
                }
                tabs.addAll(loaded);
                activeType = data.activeType();
                activeId = ids.contains(data.activeId()) ? data.activeId() : null;
                for (var entry : data.activeByType().entrySet()) {
                    Tab active = find(entry.getValue());
                    if (active == null) continue;
                    if (active.type() != entry.getKey()) {
                        throw new JsonParseException("Invalid active tool tab");
                    }
                    activeByType.put(entry.getKey(), entry.getValue());
                }
                if (activeId == null) activeId = activeByType.get(activeType);
                if (activeId == null) {
                    Tab fallback = loaded.getFirst();
                    activeId = fallback.id();
                    activeType = fallback.type();
                }
                rememberAllActiveTabs();
                for (var entry : data.craftTargets().entrySet()) {
                    CraftTarget target = entry.getValue();
                    if (target == null || target.buildId() == null || !validSlot(target.slot())) {
                        throw new JsonParseException("Invalid craft destination");
                    }
                    Tab crafter = find(entry.getKey());
                    Tab build = find(target.buildId());
                    if (crafter == null || build == null) continue;
                    if (crafter.type() != Type.CRAFTER || build.type() != Type.BUILDER) {
                        throw new JsonParseException("Invalid craft destination");
                    }
                    craftTargets.put(entry.getKey(), target);
                }
                written = json();
            } else {
                Tab initial = builder("Build 1", emptyBuild("Build 1"));
                tabs.add(initial);
                activeId = initial.id();
                rememberAllActiveTabs();
                write();
            }
        } catch (IOException | JsonParseException | IllegalArgumentException exception) {
            unreadable = true;
            error = "Some data required to open your saved tabs could not be loaded. Your saved tabs were not changed";
            PlannerLog.LOGGER.error("Could not load tool workspace {}.", file, exception);
            tabs.clear();
            craftTargets.clear();
            Tab fallback = builder("Build 1", emptyBuild("Build 1"));
            tabs.add(fallback);
            activeId = fallback.id();
            activeType = Type.BUILDER;
            activeByType.put(Type.BUILDER, activeId);
        }
    }

    public static ToolWorkspaceManager getInstance() {
        return Holder.INSTANCE;
    }
    public synchronized List<Tab> tabs() { return List.copyOf(tabs); }
    public synchronized List<Tab> tabs(Type type) { return tabs.stream().filter(tab -> tab.type() == type).toList(); }
    public synchronized String activeId() { return activeId; }
    public synchronized Type activeType() { return activeType; }
    public synchronized Tab activeTab() { return activeId == null ? null : require(activeId); }
    public synchronized Tab activeTab(Type type) {
        String id = activeByType.get(type);
        return id == null ? null : find(id);
    }
    public synchronized String error() { return error; }
    public synchronized CraftTarget craftTarget(String id) { return craftTargets.get(id); }
    public synchronized Tab find(String id) { return tabs.stream().filter(tab -> tab.id().equals(id)).findFirst().orElse(null); }

    public synchronized boolean select(String id) {
        Tab tab = require(id);
        activeId = id;
        activeType = tab.type();
        activeByType.put(tab.type(), id);
        return write();
    }

    public synchronized boolean showType(Type type) {
        activeType = type;
        Tab active = activeTab(type);
        activeId = active == null ? null : active.id();
        return write();
    }

    public synchronized String add(Type type) {
        String prefix = switch (type) { case BUILDER -> "Build "; case CRAFTER -> "Craft "; case ATLAS -> "Atlas "; };
        int number = 1;
        while (hasName(prefix + number)) number++;
        String name = prefix + number;
        Tab tab = switch (type) {
            case BUILDER -> builder(name, emptyBuild(name));
            case CRAFTER -> new Tab(id(), type, name, null, CraftedItemCodec.encode(CraftedItemCodec.emptyCraft("bow")), null);
            case ATLAS -> new Tab(id(), type, name, null, null, AtlasState.defaults());
        };
        tabs.add(tab);
        activeId = tab.id();
        activeType = type;
        activeByType.put(type, tab.id());
        write();
        return tab.id();
    }

    public synchronized boolean updateBuild(String id, SavedBuild build) {
        Tab tab = requireType(id, Type.BUILDER);
        return replace(new Tab(id, tab.type(), build.name(), build, null, null));
    }

    public synchronized String defaultBuildName(String id) {
        requireType(id, Type.BUILDER);
        int number = 1;
        while (true) {
            String name = "Build " + number;
            if (tabs.stream().noneMatch(tab -> !tab.id().equals(id) && tab.name().equalsIgnoreCase(name))) {
                return name;
            }
            number++;
        }
    }

    public synchronized boolean updateCraft(String id, CraftedItemCodec.Craft craft) {
        Tab tab = requireType(id, Type.CRAFTER);
        return replace(new Tab(id, tab.type(), tab.name(), null, CraftedItemCodec.encode(craft), null));
    }

    public synchronized boolean rename(String id, String name) {
        Tab tab = require(id);
        String cleaned = name == null ? "" : name.trim();
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Tab name must not be empty");
        if (cleaned.length() > 64) throw new IllegalArgumentException("Tab name must not exceed 64 characters");
        if (tabs.stream().anyMatch(other -> !other.id().equals(id)
                && other.name().equalsIgnoreCase(cleaned))) {
            throw new IllegalArgumentException("A tab with this name already exists");
        }
        return replace(new Tab(tab.id(), tab.type(), cleaned,
                tab.type() == Type.BUILDER
                        ? new SavedBuild(cleaned, tab.build().characterClass(), tab.build().level(),
                                tab.build().equipment(), tab.build().powders(), tab.build().offhands(),
                                tab.build().assignedSkills(),
                                tab.build().tomes(), tab.build().aspects(), tab.build().boosts(),
                                tab.build().abilityTrees(),
                                tab.build().savedAt())
                        : tab.build(),
                tab.craftCode(), tab.atlas()));
    }

    public synchronized boolean updateAtlas(String id, AtlasState state) {
        Tab tab = requireType(id, Type.ATLAS);
        return replace(new Tab(id, tab.type(), tab.name(), null, null, state));
    }

    public synchronized boolean bindCraft(String id, String buildId, String slot) {
        requireType(id, Type.CRAFTER);
        requireType(buildId, Type.BUILDER);
        if (!validSlot(slot)) throw new IllegalArgumentException("Unknown equipment slot");
        craftTargets.put(id, new CraftTarget(buildId, slot));
        return write();
    }

    public synchronized boolean close(String id) {
        Tab closing = require(id);
        tabs.remove(closing);
        craftTargets.entrySet().removeIf(entry -> entry.getKey().equals(id) || entry.getValue().buildId().equals(id));
        if (closing.id().equals(activeByType.get(closing.type()))) {
            String replacement = tabs.stream().filter(tab -> tab.type() == closing.type())
                    .map(Tab::id).findFirst().orElse(null);
            if (replacement == null) activeByType.remove(closing.type());
            else activeByType.put(closing.type(), replacement);
        }
        if (java.util.Objects.equals(activeId, id)) {
            activeId = activeByType.get(closing.type());
            activeType = closing.type();
        }
        if (activeId != null) activeByType.put(require(activeId).type(), activeId);
        return write();
    }

    private boolean replace(Tab changed) {
        tabs.set(tabs.indexOf(require(changed.id())), changed);
        return write();
    }

    private Tab require(String id) {
        Tab tab = find(id);
        if (tab == null) throw new IllegalArgumentException("The tool tab is no longer open: " + id);
        return tab;
    }

    private Tab requireType(String id, Type type) {
        Tab tab = require(id);
        if (tab.type() != type) throw new IllegalArgumentException("Wrong tool tab type");
        return tab;
    }

    private boolean hasName(String name) { return tabs.stream().anyMatch(tab -> tab.name().equalsIgnoreCase(name)); }
    private static String id() { return UUID.randomUUID().toString(); }
    private static Tab builder(String name, SavedBuild build) { return new Tab(id(), Type.BUILDER, name, build, null, null); }
    private static SavedBuild emptyBuild(String name) {
        return new SavedBuild(name, "archer", 121, Map.of(), Map.of(), List.of(),
                new int[5], Map.of(), Map.of(), Map.of(), Map.of(), 0);
    }
    private void rememberAllActiveTabs() {
        if (activeId != null) {
            Tab current = require(activeId);
            activeByType.put(current.type(), current.id());
        }
        for (Type type : Type.values()) {
            if (activeByType.containsKey(type)) continue;
            tabs.stream().filter(tab -> tab.type() == type).findFirst()
                    .ifPresent(tab -> activeByType.put(type, tab.id()));
        }
    }

    private String json() { return GSON.toJson(new WorkspaceData(SCHEMA_VERSION,
            tabs.stream().map(tab -> new TabData(tab.id(), tab.type(), tab.name(), tab.build(), tab.craftCode(), tab.atlas())).toList(),
            activeId, activeType, Map.copyOf(activeByType), Map.copyOf(craftTargets))); }

    private static boolean validSlot(String slot) {
        return slot != null && (List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS", "WEAPON",
                "RING_1", "RING_2", "BRACELET", "NECKLACE").contains(slot)
                || slot.matches("OFFHAND_[1-3]"));
    }

    public record CraftTarget(String buildId, String slot) {
        public String slotType() {
            if (slot.startsWith("RING_")) return "ring";
            if (slot.startsWith("OFFHAND_")) return "weapon";
            return slot.toLowerCase(java.util.Locale.ROOT);
        }
    }

    private boolean write() {
        if (unreadable) return false;
        String json = json();
        if (json.equals(written)) { error = ""; return true; }
        try {
            AtomicConfigWriter.write(file, json, "tool-workspace-");
            written = json;
            error = "";
            return true;
        } catch (IOException exception) {
            error = "Could not save tool tabs. Changes stay in memory; see the log.";
            PlannerLog.LOGGER.error("Could not save tool workspace {}.", file, exception);
            return false;
        }
    }

    public enum Type { BUILDER, ATLAS, CRAFTER }
    public record Tab(String id, Type type, String name, SavedBuild build, String craftCode, AtlasState atlas) {
        public Tab {
            if (id == null || id.isBlank() || type == null || name == null || name.isBlank()) {
                throw new IllegalArgumentException("Invalid tool tab");
            }
            switch (type) {
                case BUILDER -> { if (build == null || craftCode != null || atlas != null) throw new IllegalArgumentException("Invalid build tab"); }
                case CRAFTER -> {
                    if (craftCode == null || build != null || atlas != null) throw new IllegalArgumentException("Invalid crafter tab");
                }
                case ATLAS -> { if (atlas == null || build != null || craftCode != null) throw new IllegalArgumentException("Invalid atlas tab"); }
            }
        }
    }
    private record TabData(String id, Type type, String name, SavedBuild build, String craftCode, AtlasState atlas) {}
    private record WorkspaceData(
            int schemaVersion,
            List<TabData> tabs,
            String activeId,
            Type activeType,
            Map<Type, String> activeByType,
            Map<String, CraftTarget> craftTargets
    ) {}
    private static final class Holder {
        private static final ToolWorkspaceManager INSTANCE = new ToolWorkspaceManager(
                WEBuilderRuntime.configDirectory().resolve("tool-workspace.json"));
    }
}
