package julianh06.wynnextras.features.buildplanner.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import julianh06.wynnextras.features.buildplanner.WEBuilderRuntime;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.features.profileviewer.data.AbilityMapData;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class SavedAbilityTreeManager {
    private static final Type TREE_LIST_TYPE =
            new TypeToken<List<SavedAbilityTree>>() { }.getType();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final List<SavedAbilityTree> trees = new ArrayList<>();
    private boolean unreadable;

    SavedAbilityTreeManager(Path file) {
        this.file = file;
        load();
    }

    public static SavedAbilityTreeManager getInstance() {
        return Holder.INSTANCE;
    }

    public synchronized List<SavedAbilityTree> getAll(CharacterClass abilityClass) {
        String className = abilityClass.apiName();
        return trees.stream()
                .filter(tree -> className.equalsIgnoreCase(tree.characterClass()))
                .sorted(Comparator.comparingLong(SavedAbilityTree::savedAt).reversed())
                .toList();
    }

    public synchronized boolean save(SavedAbilityTree tree) {
        if (visibleName(tree.name()).isBlank() || tree.characterClass().isBlank()) {
            return false;
        }
        trees.removeIf(existing ->
                normalize(existing.name()).equals(normalize(tree.name()))
                        && normalize(existing.characterClass())
                                .equals(normalize(tree.characterClass())));
        trees.add(tree);
        return write();
    }

    public synchronized boolean saveDownloaded(String playerName, CharacterClass abilityClass, Set<String> nodes) {
        if (visibleName(playerName).isBlank() || abilityClass == CharacterClass.UNKNOWN || nodes.isEmpty()) {
            return false;
        }
        addCopy(new SavedAbilityTree(playerName, abilityClass.apiName(), nodes, System.currentTimeMillis()));
        return write();
    }

    public boolean importLegacyTrees() {
        Path directory = file.getParent().resolveSibling("trees");
        if (!Files.isDirectory(directory)) return false;

        List<SavedAbilityTree> presets = new ArrayList<>();
        try (var files = Files.list(directory)) {
            for (Path path : files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList()) {
                try (var reader = Files.newBufferedReader(path)) {
                    LegacyTree tree = GSON.fromJson(reader, LegacyTree.class);
                    presets.add(tree.toPreset(path));
                } catch (IOException | RuntimeException exception) {
                    PlannerLog.LOGGER.warn("Skipping invalid legacy tree {}", path.getFileName(), exception);
                }
            }
        } catch (IOException exception) {
            PlannerLog.LOGGER.warn("Could not read legacy trees", exception);
            return false;
        }
        if (presets.isEmpty()) return false;
        synchronized (this) {
            presets.forEach(this::addCopy);
            return write();
        }
    }

    private void addCopy(SavedAbilityTree tree) {
        String name = tree.name();
        for (int suffix = 2; ; suffix++) {
            String key = normalize(name);
            SavedAbilityTree existing = trees.stream()
                    .filter(t -> t.characterClass().equalsIgnoreCase(tree.characterClass())
                            && normalize(t.name()).equals(key))
                    .findFirst().orElse(null);
            if (existing == null) {
                trees.add(new SavedAbilityTree(name, tree.characterClass(), tree.selectedNodes(), tree.savedAt()));
                return;
            }
            if (existing.selectedNodes().equals(tree.selectedNodes())) return;
            name = tree.name() + " (" + suffix + ")";
        }
    }

    private record LegacyTree(String name, String visibleName, String className, AbilityMapData playerMap) {
        SavedAbilityTree toPreset(Path path) throws IOException {
            CharacterClass abilityClass = CharacterClass.parse(className);
            if (abilityClass == CharacterClass.UNKNOWN || playerMap == null || playerMap.pages == null) {
                throw new IllegalArgumentException("Missing class or player map");
            }
            Set<String> abilities = new HashSet<>();
            Set<String> unlocked = new HashSet<>();
            for (var page : playerMap.pages.values()) {
                if (page == null) continue;
                for (var node : page) {
                    if (node == null || !"ability".equalsIgnoreCase(node.type) || node.meta == null) continue;
                    String id = node.meta.id;
                    if (id == null || id.isBlank() || id.contains(",")) continue;
                    abilities.add(id);
                    if (node.unlocked) unlocked.add(id);
                }
            }
            if (abilities.isEmpty()) throw new IllegalArgumentException("No abilities in player map");
            String label = SavedAbilityTreeManager.visibleName(visibleName).isBlank() ? name : visibleName;
            if (SavedAbilityTreeManager.visibleName(label).isBlank()) {
                label = path.getFileName().toString().replaceFirst("[.]json$", "");
            }
            // Older PV exports contained only selected abilities but left every unlocked flag false.
            return new SavedAbilityTree(label, abilityClass.apiName(), unlocked.isEmpty() ? abilities : unlocked,
                    Files.getLastModifiedTime(path).toMillis());
        }
    }

    public synchronized boolean remove(SavedAbilityTree tree) {
        if (!trees.remove(tree)) {
            return false;
        }
        return write();
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try {
            List<SavedAbilityTree> loaded = GSON.fromJson(
                    Files.readString(file, StandardCharsets.UTF_8), TREE_LIST_TYPE);
            if (loaded == null) throw new IllegalArgumentException("Missing saved ability trees");
            for (SavedAbilityTree tree : loaded) {
                try {
                    if (tree == null || tree.name().isBlank() || tree.characterClass().isBlank()) {
                        throw new IllegalArgumentException("Invalid saved ability tree");
                    }
                    trees.add(tree);
                } catch (RuntimeException exception) {
                    unreadable = true;
                    PlannerLog.LOGGER.warn(
                            "Could not read a saved ability tree; preserving the original file.", exception);
                }
            }
        } catch (IOException | RuntimeException exception) {
            unreadable = true;
            PlannerLog.LOGGER.warn("Failed to load saved WynnExtras planner ability trees.", exception);
        }
    }

    private boolean write() {
        if (unreadable) return false;
        try {
            AtomicConfigWriter.write(file, GSON.toJson(trees, TREE_LIST_TYPE), "saved-ability-trees-");
            return true;
        } catch (IOException exception) {
            PlannerLog.LOGGER.warn("Failed to save WynnExtras planner ability trees.", exception);
            return false;
        }
    }

    private static String normalize(String value) {
        return visibleName(value).trim().toLowerCase(Locale.ROOT);
    }

    private static String visibleName(String value) {
        return value == null
                ? ""
                : value.replaceAll("(?i)[&\u00a7][0-9a-fk-or]", "");
    }

    private static final class Holder {
        private static final SavedAbilityTreeManager INSTANCE =
                new SavedAbilityTreeManager(
                        WEBuilderRuntime.configDirectory()
                                .resolve("saved-ability-trees.json"));
    }
}
