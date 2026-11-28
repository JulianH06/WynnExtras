package julianh06.wynnextras.features.profileviewer.data;

import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.utils.WynncraftApiHandler;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class AbilityTreeCache {
    private static final Map<String, AbilityMapData> classMaps = new ConcurrentHashMap<>();
    private static final Map<String, AbilityTreeData> classTrees = new ConcurrentHashMap<>();
    private static final Map<String /* character uuid*/, AbilityMapData> playerTrees = new ConcurrentHashMap<>();
    private static final Set<String> loading = ConcurrentHashMap.newKeySet();

    public static boolean isLoading(String className) {
        return loading.contains(className);
    }

    public static void loadClassTree(String className) {
        if (!classMaps.containsKey(className) && loading.add(className)) {
            WynncraftApiHandler.fetchClassAbilityMap(className).thenAccept(tree -> {
                classMaps.put(className, tree);
                loading.remove(className);
            }).exceptionally(ex -> {
                WynnExtras.LOGGER.error("Failed to load ability map for " + className + ": " + ex.getMessage());
                loading.remove(className);
                return null;
            });
        }

        String treeKey = className + "tree";
        if (!classTrees.containsKey(className) && loading.add(treeKey)) {
            WynncraftApiHandler.fetchClassAbilityTree(className).thenAccept(tree -> {
                classTrees.put(className, tree);
                loading.remove(treeKey);
            }).exceptionally(ex -> {
                WynnExtras.LOGGER.error("Failed to load ability tree for " + className + ": " + ex.getMessage());
                loading.remove(treeKey);
                return null;
            });
        }
    }

    public static void loadCharacterTree(String characterUUID) {
        if (playerTrees.containsKey(characterUUID) || loading.contains(characterUUID)) return;

        loading.add(characterUUID);
        WynncraftApiHandler.fetchPlayerAbilityMap(PV.currentPlayerData.getUuid().toString(), characterUUID).thenAccept(tree -> {
            playerTrees.put(characterUUID, tree);
            loading.remove(characterUUID);
        }).exceptionally(ex -> {
            WynnExtras.LOGGER.error("Failed to load ability tree for " + characterUUID + ": " + ex.getMessage());
            loading.remove(characterUUID);
            return null;
        });
    }

    public static void cacheClassTree(String className, AbilityMapData tree) {
        classMaps.put(className, tree);
    }

    public static void cacheClassAbilityTree(String className, AbilityTreeData tree) {
        classTrees.put(className, tree);
    }

    public static AbilityMapData getClassMap(String className /* warrior, archer, etc. */) {
        return classMaps.get(className);
    }

    public static AbilityTreeData getClassTree(String className) {
        return classTrees.get(className);
    }

    public static void cachePlayerTree(String characterUUID, AbilityMapData tree) {
        playerTrees.put(characterUUID, tree);
    }

    public static AbilityMapData getPlayerTree(String characterUUID) {
        return playerTrees.get(characterUUID);
    }

    public static void clear() {
        classMaps.clear();
        classTrees.clear();
        playerTrees.clear();
    }
}

