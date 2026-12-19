package julianh06.wynnextras.features.abilitytree;

import julianh06.wynnextras.wynncraft.state.StatusEffectState;
import julianh06.wynnextras.utils.ContainerUtils;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.profileviewer.data.*;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import julianh06.wynnextras.wynncraft.state.CharacterState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TreeLoader {
    private static final String ABILITY_TREE_TITLE = "\uDAFF\uDFEA\uE000";
    private static final String ABILITY_TREE_ULTIMATE_TITLE = "\uDAFF\uDFEA\uE057";
    private static final String ABILITY_TREE_RESET_TITLE = "\uDAFF\uDFEA\uE001";
    static final int GUI_SETTLE_TICKS = 4;
    static int ticksSinceLastAction = 0;
    static long lastAbilityTreeMenuClick = 0;

    static boolean inCompassMenu = false;
    static boolean inTreeMenu = false;
    static boolean inResetMenu = false;
    static boolean wasStarted = false;
    static boolean treeMenuWasOpened = false;
    static boolean resetMenuWasOpened = false;
    static boolean wasReset = false;
    static AbstractContainerScreen<?> screen = null;
    static boolean resetTree = false;
    static List<AbilityMapData.Node> abilitiesToClick2 = null;
    static AbilityTreeData classTree = null;

    static public void resetAll() {
        treeMenuWasOpened = false;
        resetMenuWasOpened = false;
        wasReset = false;
        resetTree = false;
        abilitiesToClick2 = null;
        ticksSinceLastAction = 0;
        lastAbilityTreeMenuClick = 0;
        pendingReset = null;
    }

    public static void loadAbilityTree(String className, Set<String> abilityIds) {
        CharacterClass requestedClass = CharacterClass.parse(className);
        CharacterClass currentClass = activeCharacterClass();
        if (requestedClass == CharacterClass.UNKNOWN || currentClass != requestedClass) return;

        List<AbilityMapData.Node> nodes = ApiAbilityPlanner.planFromAbilityIds(className, abilityIds);
        if (nodes.isEmpty()) return;

        String classKey = className.toLowerCase(Locale.ROOT);
        AbilityTreeData liveClassTree = AbilityTreeCache.getClassTree(classKey);
        if (liveClassTree == null) {
            AbilityTreeCache.loadClassTree(classKey);
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                    Component.nullToEmpty("Loading ability data for " + className
                            + " from the Wynn API, please try again in a moment.")));
            return;
        }

        MinecraftUtils.mc().gui.setScreen(null);
        resetAll();
        wasStarted = true;
        resetTree = true;
        abilitiesToClick2 = nodes;
        classTree = liveClassTree;
    }

    public static CharacterClass activeCharacterClass() {
        return CharacterState.characterClass();
    }

    private static class PendingClick {
        String abilityName;
        int slot;
        int attempts;
        int sentRevision;
        int revisionRetries;
        int ticksWaiting;
        PendingClick(String abilityName, int slot, int sentRevision) {
            this.abilityName = abilityName;
            this.slot = slot;
            this.attempts = 0;
            this.sentRevision = sentRevision;
            this.revisionRetries = 0;
            this.ticksWaiting = 0;
        }
    }

    private static final int ABILITY_CLICK_RETRY_TICKS = 10;
    private static final int MAX_ATTEMPTS_PER_ABILITY = 15;
    private static final int ABILITY_MENU_SETTLE_TICKS = 2;
    private static final int PAGE_SWITCH_RETRY_TICKS = 10;
    private static final int MAX_PAGE_SWITCH_ATTEMPTS = 15;
    private static final int ABILITY_TREE_CONTENT_SLOTS = 54;
    private static PendingClick pendingClick = null;

    private static class PendingResetClick {
        String stage;
        int slot;
        int ticksWaiting;
        int attempts;
        PendingResetClick(String stage, int slot) {
            this.stage = stage;
            this.slot = slot;
            this.ticksWaiting = 0;
            this.attempts = 0;
        }
    }
    private static PendingResetClick pendingReset = null;
    private static final int RESET_CLICK_TIMEOUT = 5;
    private static final int MAX_RESET_ATTEMPTS = 15;

    private static boolean scrolledUp = false;
    private static ItemStack firstNode = null;
    private static long lastResetTryClick = 0;

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register((tick) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) return;
            Screen currScreen = client.gui.screen();
            if (currScreen == null) return;

            if (currScreen instanceof AbstractContainerScreen) screen = (AbstractContainerScreen<?>) currScreen;
            else screen = null;

            String InventoryTitle = currScreen.getTitle().getString();
            boolean oneTrue = inTreeMenu || inResetMenu;

            inCompassMenu = InventoryTitle.equals("\uDAFF\uDFDC\uE003");
            if(inCompassMenu && resetTree) {
                long now = System.currentTimeMillis();
                if (now - lastAbilityTreeMenuClick >= 500
                        && TreeLoader.clickOnNameInInventory("Ability Tree", screen, Minecraft.getInstance())) {
                    lastAbilityTreeMenuClick = now;
                }
                return;
            }

            inTreeMenu = InventoryTitle.equals(ABILITY_TREE_TITLE)
                    || InventoryTitle.equals(ABILITY_TREE_ULTIMATE_TITLE);
            inResetMenu = InventoryTitle.equals(ABILITY_TREE_RESET_TITLE);
            if (!inTreeMenu && !inResetMenu && !wasStarted && oneTrue) resetAll();
            if (wasStarted && inTreeMenu) wasStarted = false;
        });

        ClientTickEvents.END_CLIENT_TICK.register((tick) -> {
            if (!resetTree) return;
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null) return;
            LocalPlayer player = client.player;

            ticksSinceLastAction++;
            boolean hasTreeManipulation = StatusEffectState.hasEffect("Tree Manipulation");
            //hasTreeManipulation = false;
            if (ticksSinceLastAction < GUI_SETTLE_TICKS) return;

            if (pendingReset != null && screen != null) {
                pendingReset.ticksWaiting++;

                if (pendingReset.stage.equals("socket")) {
                    if (isSlotNamed(screen, pendingReset.slot, "Ability Shard")) {
                        pendingReset = null;
                        ticksSinceLastAction = 0;
                        return;
                    }

                    if (pendingReset.ticksWaiting >= RESET_CLICK_TIMEOUT) {
                        pendingReset.attempts++;
                        if (pendingReset.attempts > MAX_RESET_ATTEMPTS) {
                            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Couldn't insert an Ability Shard. Make sure you have 3 Ability Shards in your inventory.")));
                            resetAll();
                            return;
                        }
                        clickSlotHelper(pendingReset.slot, screen, client);
                        pendingReset.ticksWaiting = 0;
                    }
                    return;
                }

                if (pendingReset.stage.equals("confirm")) {
                    if (inTreeMenu && !inResetMenu) {
                        pendingReset = null;
                        resetTree = false;
                        return;
                    }

                    if (pendingReset.ticksWaiting >= RESET_CLICK_TIMEOUT) {
                        pendingReset.attempts++;
                        if (pendingReset.attempts > MAX_RESET_ATTEMPTS) {
                            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Reset failed due to lag, please try again.")));
                            resetAll();
                            return;
                        }
                        confirmReset(client, player, screen);
                        pendingReset.ticksWaiting = 0;
                    }
                }

                return;
            }

            if (!treeMenuWasOpened) {
                openTreeMenu(client, player);
                return;
            }

            if (hasTreeManipulation && inTreeMenu && !resetMenuWasOpened) {
                shiftClickSlotHelper(54 + 4, 1, screen);
                lastResetTryClick = System.currentTimeMillis();
                resetMenuWasOpened = true;
                wasReset = true;
                return;
            }

            if (inTreeMenu && !resetMenuWasOpened) {
                openTreeResetMenu(client, player, screen);
                return;
            }

            if (inResetMenu && !wasReset) {
                int emptySocket = findNamedSlot(screen, "Empty Socket");
                if (emptySocket >= 0) {
                    clickSlotHelper(emptySocket, screen, client);
                    pendingReset = new PendingResetClick("socket", emptySocket);
                    return;
                }

                if (countFilledAbilityShardSockets(screen) >= 3) {
                    confirmReset(client, player, screen);
                    pendingReset = new PendingResetClick("confirm", -1);
                    return;
                }
            }

            if (inTreeMenu && wasReset) {
                resetTree = false;
            }

        });

        int[] abilityClickTicks = {0};
        int[] currentPage = {1};
        AtomicInteger failCycles = new AtomicInteger();
        final int MAX_FAIL_CYCLES = 80;


        AtomicBoolean pendingPageSwitch = new AtomicBoolean(false);
        AtomicInteger pageSwitchTicks = new AtomicInteger();
        int[] pendingPageDirection = {0};
        int[] pendingPageTargetPage = {1};
        int[] pendingPageTargetSlot = {-1};
        int[] pageSwitchAttempts = {0};
        String[] pendingPageTargetName = {null};


        ClientTickEvents.END_CLIENT_TICK.register((tick) -> {
            if(System.currentTimeMillis() - lastResetTryClick < 1000) return;

            if (abilitiesToClick2 == null || abilitiesToClick2.isEmpty()) {
                abilityClickTicks[0] = 0;
                failCycles.set(0);
                pendingClick = null;
                return;
            }
            if (resetTree) {
                abilityClickTicks[0] = 0;
                currentPage[0] = 1;
                failCycles.set(0);
                pendingClick = null;
                pendingPageSwitch.set(false);
                pageSwitchTicks.set(0);
                pageSwitchAttempts[0] = 0;
                pendingPageTargetName[0] = null;
                pendingPageTargetSlot[0] = -1;
                return;
            }
            if (!inTreeMenu) {
                abilityClickTicks[0] = 0;
                return;
            }

            Minecraft client = Minecraft.getInstance();
            if (client.player == null || client.level == null || client.gui.screen() == null) {
                abilityClickTicks[0] = 0;
                return;
            }
            LocalPlayer player = client.player;
            AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) client.gui.screen();

            abilityClickTicks[0]++;
            if (abilityClickTicks[0] < ABILITY_MENU_SETTLE_TICKS) {
                return;
            }

            if (pendingPageSwitch.get()) {
                pageSwitchTicks.incrementAndGet();

                if (isAbilityShownAtSlot(screen, pendingPageTargetSlot[0], pendingPageTargetName[0])) {
                    currentPage[0] = pendingPageTargetPage[0];
                    pendingPageSwitch.set(false);
                    pageSwitchTicks.set(0);
                    pageSwitchAttempts[0] = 0;
                    pendingPageTargetName[0] = null;
                    pendingPageTargetSlot[0] = -1;
                    failCycles.set(0);
                } else {
                    if (pageSwitchTicks.get() >= PAGE_SWITCH_RETRY_TICKS) {
                        pageSwitchAttempts[0]++;
                        if (pageSwitchAttempts[0] > MAX_PAGE_SWITCH_ATTEMPTS) {
                            failCycles.set(MAX_FAIL_CYCLES);
                            pendingPageSwitch.set(false);
                            return;
                        }
                        String direction = pendingPageDirection[0] > 0 ? "Next Page" : "Previous Page";
                        clickOnAbility(client, player, direction, screen);
                        pageSwitchTicks.set(0);
                    }
                    return;
                }
            }


            if (failCycles.get() >= MAX_FAIL_CYCLES) {
                resetAll();
                if(MinecraftUtils.mc().gui.screen() != null) MinecraftUtils.mc().gui.screen().onClose();
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("Something went wrong! Try again")));
                abilitiesToClick2 = null;
                abilityClickTicks[0] = 0;
                failCycles.set(0);
                pendingClick = null;
                return;
            }

            if (pendingClick != null) {
                pendingClick.ticksWaiting++;

                if (isAbilityClickConfirmed(pendingClick, screen)) {
                    abilitiesToClick2.removeFirst();
                    failCycles.set(0);
                    pendingClick = null;
                } else {
                    int revision = screen.getMenu().getStateId();
                    if (pendingClick.revisionRetries < 3 && revision != pendingClick.sentRevision) {
                        pendingClick.attempts++;
                        pendingClick.revisionRetries++;
                        if (clickOnAbility(client, player, pendingClick.abilityName, screen) >= 0) {
                            pendingClick.sentRevision = revision;
                            pendingClick.ticksWaiting = 0;
                        }
                        return;
                    }
                    if (pendingClick.ticksWaiting >= ABILITY_CLICK_RETRY_TICKS) {
                        pendingClick.attempts++;
                        if (pendingClick.attempts > MAX_ATTEMPTS_PER_ABILITY) {
                            failCycles.set(MAX_FAIL_CYCLES);
                            return;
                        }
                        if (clickOnAbility(client, player, pendingClick.abilityName, screen) >= 0) {
                            pendingClick.sentRevision = screen.getMenu().getStateId();
                            pendingClick.ticksWaiting = 0;
                        }
                    }
                    return;
                }
            }
            if(abilitiesToClick2 == null) return;
            if(abilitiesToClick2.isEmpty()) {
                resetAll();
                if(MinecraftUtils.mc().gui.screen() != null) MinecraftUtils.mc().gui.screen().onClose();
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(Component.literal("Finished loading the ability tree.")));
                return;
            }

            AbilityMapData.Node abilityNode = abilitiesToClick2.getFirst();
            AbilityTreeData.Ability abilityFromNode = getAbilityFromNode(abilityNode, classTree);

            if (abilityFromNode == null) {
                return;
            }

            String abilityName = extractAbilityNameFromHtml(abilityFromNode.name);
            if (abilityName == null) {
                return;
            }
            int pageOffset = abilityNode.meta.page - currentPage[0];
            if (pageOffset != 0 && !pendingPageSwitch.get()) {
                String direction = pageOffset > 0 ? "Next Page" : "Previous Page";
                if (clickOnNameInInventory(direction, screen, client)) {
                    pendingPageDirection[0] = pageOffset > 0 ? 1 : -1;
                    pendingPageTargetPage[0] = currentPage[0] + pendingPageDirection[0];
                    pendingPageTargetSlot[0] = abilityFromNode.slot;
                    pendingPageTargetName[0] = abilityName;
                    pageSwitchAttempts[0] = 0;
                    pendingPageSwitch.set(true);
                    pageSwitchTicks.set(0);
                }
                return;
            }

            if (hasUnlockPrefix(abilityName, screen)) {
                int clickedSlot = clickOnAbility(client, player, abilityName, screen);
                if (clickedSlot >= 0) {
                    pendingClick = new PendingClick(
                            abilityName,
                            clickedSlot,
                            screen.getMenu().getStateId());
                }
                return;
            } else {
                int replacementIndex = findVisibleQueueCandidate(screen, currentPage[0]);
                if (replacementIndex > 0) {
                    AbilityMapData.Node replacement = abilitiesToClick2.remove(replacementIndex);
                    abilitiesToClick2.addFirst(replacement);
                    return;
                }

                failCycles.incrementAndGet();
            }
        });

    }

    public static String extractAbilityNameFromHtml(String html) {
        if (html == null) return null;
        // 1) Remove HTML tags and replace them with spaces so words do not merge.
        String plain = html.replaceAll("<[^>]+>", " ");
        // 2) Remove Minecraft color and formatting codes (§x).
        plain = plain.replaceAll("§.", "");
        // 3) Unescape common entities.
        plain = plain.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&#39;", "'")
                .replace("&quot;", "\"");
        // 4) Normalize typographic apostrophes to ASCII apostrophes.
        plain = plain.replace('\u2019', '\'').replace('\u2018', '\'');
        // 5) Remove control characters, collapse whitespace, and trim.
        plain = plain.replaceAll("[\\p{C}]+", " ").replaceAll("\\s+", " ").trim();
        // 6) Remove surrounding punctuation if it remains around the name.
        plain = plain.replaceAll("^[\\p{Punct}\\s]+", "").replaceAll("[\\p{Punct}\\s]+$", "");
        return plain.isEmpty() ? null : plain;
    }


    public static AbilityMapData.Node getNodeFromAbility(AbilityTreeData.Ability ability, AbilityMapData treeData) {
        int page = ability.page;

        for(AbilityMapData.Node node : treeData.pages.get(page)) {
            if(ability.coordinates.x != node.coordinates.x) {
                continue;
            }
            if(ability.coordinates.y != node.coordinates.y % 6) {
                continue;
            }
            return node;
        }

        return null;
    }


    public static AbilityTreeData.Ability getAbilityFromNode(AbilityMapData.Node node, AbilityTreeData treeData) {
        if (treeData == null) return null;
        if (node == null || node.meta == null || node.meta.id == null || node.meta.id.isEmpty()) return null;

        for (Map<String, AbilityTreeData.Ability> page : treeData.pages.values()) {
            if (page == null) continue;
            AbilityTreeData.Ability ability = page.get(node.meta.id);
            if (ability != null) return ability;
        }
        return null;
    }

    public static List<AbilityMapData.Node> convertNodeMapToList(AbilityMapData treeMap) {
        List<AbilityMapData.Node> result = new ArrayList<>();

        if(treeMap == null) return result;
        if(treeMap.pages == null) return result;

        for(List<AbilityMapData.Node> page : treeMap.pages.values()) {
            result.addAll(page);
        }

        return result;
    }

    public static List<AbilityTreeData.Ability> convertNodeTreeToList(AbilityTreeData treeData) {
        List<AbilityTreeData.Ability> result = new ArrayList<>();

        if(treeData == null) return result;
        if(treeData.pages == null) return result;

        for(Map<String, AbilityTreeData.Ability> page : treeData.pages.values()) {
            result.addAll(page.values());
        }

        return result;
    }

    private static String normalizeArchetypeKey(String display) {
        if (display == null) return null;
        return (display + " Archetype").toLowerCase();
    }

    private static Optional<String> extractArchetypeInfo(List<String> description) {
        if (description == null) return Optional.empty();
        Pattern archetypeLine = Pattern.compile("(.+?)\\s+Archetype", Pattern.CASE_INSENSITIVE);
        for (String line : description) {
            if (line == null) continue;
            String plain = line.replaceAll("<[^>]+>", "").replaceAll("§.", "").trim();
            Matcher m = archetypeLine.matcher(plain);
            if (m.find()) {
                return Optional.of(m.group(1).trim()); // e.g. "Paladin" (without the word "Archetype")
            }
        }
        return Optional.empty();
    }

    public static Optional<Integer> extractCountFromComponentsString(String componentsToString) {
        if (componentsToString == null) return Optional.empty();
        String plain = componentsToString.replaceAll("§.", ""); // remove all color and formatting codes
        Pattern p = Pattern.compile("\\b(\\d+)\\/(\\d+)\\b");
        Matcher m = p.matcher(plain);
        if (m.find()) {
            int max = Integer.parseInt(m.group(2));
            return Optional.of(max);
        }
        return Optional.empty();
    }

    public static Map<String, Integer> getArchetypeCounts(Map<String, AbilityTreeData.Archetype> archetypes) {
        Map<String, Integer> result = new HashMap<>();
        if (archetypes == null) return result;
        for (Map.Entry<String, AbilityTreeData.Archetype> e : archetypes.entrySet()) {
            String internalKey = e.getKey(); // z.B. your internal id like "monk" or similar
            AbilityTreeData.Archetype at = e.getValue();
            if (at == null) continue;

            ItemStack archetypeItem;
            try {
                archetypeItem = MinecraftUtils.inventory().getItem(at.slot);
            } catch (Exception ex) {
                continue;
            }
            if (archetypeItem == null) continue;

            String displayName = null;
            try {
                Object cn = archetypeItem.getCustomName();
                if (cn != null) displayName = String.valueOf(cn).trim(); //TODO: maybe remove the trim
            } catch (Exception ignored) {}

            String lore = null;
            try {
                if (archetypeItem.getComponents() != null) lore = archetypeItem.getComponents().toString();
            } catch (Exception ignored) {}

            Optional<Integer> res = lore == null ? Optional.empty() : extractCountFromComponentsString(lore);
            if (res.isEmpty()) continue;

            int count = res.get();

            // mapKey: if the displayed name exists, prefer that, else fallback to internal archetype key
            String mapKey;
            if (displayName != null && !"null".equalsIgnoreCase(displayName) && !displayName.isEmpty()) {
                mapKey = normalizeArchetypeKey(displayName);
            } else {
                // fallback: use the provided map key (internal) but normalize to the same format
                // If your archetypes keys are already like "Paladin Archetype", adapt accordingly.
                mapKey = (internalKey == null ? "" : internalKey.toLowerCase());
            }

            if (!mapKey.isEmpty()) result.put(mapKey, count);
        }
        return result;
    }

    public static List<AbilityTreeData.Ability> calculateNodeOrder(
            Map<String, AbilityTreeData.Archetype> archetypes,
            List<AbilityMapData.Node> nodez,
            List<String> unlockedNodes,
            AbilityTreeData treeData) {

        List<AbilityTreeData.Ability> result = new ArrayList<>();
        if (nodez == null || nodez.isEmpty()) return result;

        List<AbilityTreeData.Ability> nodes = new ArrayList<>();
        for(AbilityMapData.Node node : nodez) {
            nodes.add(getAbilityFromNode(node, treeData));
        }

        // Map: lowercased name -> Ability
        Map<String, AbilityTreeData.Ability> byName = new HashMap<>();
        for (AbilityTreeData.Ability a : nodes) {
            if (a == null || a.name == null) continue;
            byName.put(a.name.toLowerCase(), a);
        }

        // Normalisiere initial unlocked (lowercase)
        Set<String> unlocked = new HashSet<>();
        if (unlockedNodes != null) {
            for (String s : unlockedNodes) if (s != null) unlocked.add(s.toLowerCase());
            // keep unlockedNodes normalized as well
            unlockedNodes.clear();
            unlockedNodes.addAll(unlocked);
        }

        // State for DFS / topological sort
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();

        // Archetype counts (unlocks nodes when enough archetype points are available)
        Map<String, Integer> archetypeCounts = getArchetypeCounts(archetypes);
        // Ensure archetypeCounts keys are normalized (already done in getArchetypeCounts)

        Deque<AbilityTreeData.Ability> stack = new ArrayDeque<>();

        class Resolver {
            // returns true if node is resolved/unlocked (either already unlocked or added to stack)
            boolean resolve(String name) {
                if (name == null || name.isEmpty()) return true;
                String key = name.toLowerCase();
                if (unlocked.contains(key)) return true;
                if (visited.contains(key)) return true;
                if (visiting.contains(key)) {
                    throw new IllegalStateException("Cycle detected in requirements at: " + key);
                }

                AbilityTreeData.Ability node = byName.get(key);
                if (node == null) {
                    // Unknown requirement: treat as already unlocked to allow progress
                    unlocked.add(key);
                    if (unlockedNodes != null && !unlockedNodes.contains(key)) unlockedNodes.add(key);
                    return true;
                }

                // Archetype requirement check
                AbilityTreeData.ArchetypeRequirement arReq = null;
                if (node.requirements != null) arReq = node.requirements.ARCHETYPE;
                if (arReq != null) {
                    String arcName = arReq.name == null ? null : arReq.name.trim();
                    String arcKey = arcName == null ? null : normalizeArchetypeKey(arcName);
                    int need = arReq.amount;
                    int have = arcKey == null ? 0 : archetypeCounts.getOrDefault(arcKey, 0);
                    if (have < need) {
                        return false;
                    }
                }

                // Optional: check ABILITY_POINTS requirement here if needed
                // if (node.requirements != null && node.requirements.ABILITY_POINTS != null) { ... }

                visiting.add(key);

                // NODE requirement is a single node name
                if (node.requirements != null && node.requirements.NODE != null) {
                    String req = node.requirements.NODE.trim();
                    if (!req.isEmpty()) {
                        boolean ok = resolve(req);
                        if (!ok) {
                            visiting.remove(key);
                            return false;
                        }
                    }
                }

                visiting.remove(key);
                visited.add(key);

                if (!unlocked.contains(key)) {
                    stack.push(node);
                    unlocked.add(key);

                    // Extract the archetype and increment its counter when the ability exposes one.
                    try {
                        Optional<String> optDisplay = extractArchetypeInfo(node.description);
                        if (optDisplay.isPresent()) {
                            String display = optDisplay.get();
                            String internalArchetypeName = getInternalName(display, archetypes);
                            String mapKey = normalizeArchetypeKey(internalArchetypeName);
                            archetypeCounts.put(mapKey, archetypeCounts.getOrDefault(mapKey, 0) + 1);
                        }
                    } catch (Exception ignored) {
                    }

                    if (unlockedNodes != null) {
                        if (!unlockedNodes.contains(key)) unlockedNodes.add(key);
                    }
                }
                return true;
            }
        }

        Resolver resolver = new Resolver();

        // Resolve all nodes; nodes blocked by archetype requirements are retried later.
        for (AbilityTreeData.Ability a : nodes) {
            if (a == null || a.name == null) continue;
            String key = a.name.toLowerCase();
            if (unlocked.contains(key) || visited.contains(key)) continue;
            resolver.resolve(key);
        }

        // Retry when archetype dependencies are fulfilled later.
        boolean progress;
        do {
            progress = false;
            for (AbilityTreeData.Ability a : nodes) {
                if (a == null || a.name == null) continue;
                String key = a.name.toLowerCase();
                if (visited.contains(key)) continue;
                boolean resolved = resolver.resolve(key);
                if (resolved) progress = true;
            }
        } while (progress);

        // Convert the stack to the correct order (first resolved -> first in list)
        while (!stack.isEmpty()) result.add(stack.removeLast());

        return result;
    }

    public static String getInternalName(String displayName, Map<String, AbilityTreeData.Archetype> archetypes) {
        if (displayName == null || archetypes == null) return null;
        String target = normalizeDisplay(displayName);

        // 1) exact match against cleaned archetype.name field
        for (Map.Entry<String, AbilityTreeData.Archetype> e : archetypes.entrySet()) {
            AbilityTreeData.Archetype at = e.getValue();
            if (at == null) continue;
            String raw = at.name;
            String cand = normalizeDisplay(raw);
            if (cand.equals(target)) return e.getKey();
        }

        // 2) contains / word-match (handles cases where target is a substring)
        for (Map.Entry<String, AbilityTreeData.Archetype> e : archetypes.entrySet()) {
            AbilityTreeData.Archetype at = e.getValue();
            if (at == null) continue;
            String cand = normalizeDisplay(at.name);
            if (!cand.isEmpty() && (cand.contains(target) || target.contains(cand))) return e.getKey();
        }
        return null;
    }

    // Helper: removes HTML/color codes, normalizes apostrophes and hyphens, and collapses whitespace.
    private static String normalizeDisplay(String s) {
        if (s == null) return "";
        // remove tags -> replace with space so words don't merge
        String plain = s.replaceAll("<[^>]+>", " ");
        // remove minecraft color codes like §a
        plain = plain.replaceAll("§.", "");
        // unescape common entities
        plain = plain.replace("&nbsp;", " ").replace("&amp;", "&").replace("&#39;", "'").replace("&quot;", "\"");
        // normalize typographic apostrophes to ASCII
        plain = plain.replace('\u2019', '\'').replace('\u2018', '\'');
        // remove control chars, collapse spaces, trim and lowercase
        plain = plain.replaceAll("[\\p{C}]+", " ").replaceAll("\\s+", " ").trim().toLowerCase();
        return plain;
    }

    static public void openTreeMenu(Minecraft client, Player player) {
        int currentSlot = player.getInventory().getSelectedSlot();
        player.getInventory().setSelectedSlot(7);
        client.options.keyShift.setDown(true);
        client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
        client.options.keyShift.setDown(false);
        player.getInventory().setSelectedSlot(currentSlot);
        treeMenuWasOpened = true;
    }

    static public void openTreeResetMenu(Minecraft client, Player player, AbstractContainerScreen<?> screen) {
        if (!inTreeMenu) return;
        resetMenuWasOpened = clickOnNameInInventory("Reset", screen, client);
    }

    static public void confirmReset(Minecraft client, Player player, AbstractContainerScreen<?> screen) {
        if (!inResetMenu) return;
        wasReset = clickOnNameInInventory("Confirm", screen, client);
    }

    static public int clickOnAbility(Minecraft client, Player player, String nameToClick, AbstractContainerScreen<?> screen) {
        if (!inTreeMenu) return -1;
        // "Next Page" / "Previous Page" are menu buttons, not abilities — use the fuzzy matcher
        if (nameToClick.equals("Next Page") || nameToClick.equals("Previous Page")) {
            return clickOnNameInInventory(nameToClick, screen, client) ? 0 : -1;
        }
        // For ability clicks, use exact-name match to avoid hitting tiered names like
        // "Haste II" when the target is "Haste".
        for (int i = 0; i < screen.getMenu().slots.size(); i++) {
            Slot slot = screen.getMenu().slots.get(i);
            if (!slot.hasItem()) continue;
            if (isUnlockableAbilityName(slot.getItem().getHoverName().getString(), nameToClick)) {
                clickSlotHelper(i, screen, client);
                return i;
            }
        }
        return -1;
    }

    static public boolean hasUnlockPrefix(String ability, AbstractContainerScreen<?> screen) {
        for (int i = 0; i < screen.getMenu().slots.size(); i++) {
            Slot slot = screen.getMenu().slots.get(i);
            if (!slot.hasItem()) continue;
            if (isUnlockableAbilityName(slot.getItem().getHoverName().getString(), ability)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAbilityShownAtSlot(AbstractContainerScreen<?> screen, int slot, String ability) {
        if (ability == null || slot < 0 || slot >= screen.getMenu().slots.size()) return false;
        ItemStack stack = screen.getMenu().slots.get(slot).getItem();
        if (stack.isEmpty()) return false;
        String displayedName = stripFormatting(stack.getHoverName().getString());
        return displayedName.equals(ability) || isUnlockableAbilityName(displayedName, ability);
    }

    private static boolean isAbilityClickConfirmed(PendingClick click, AbstractContainerScreen<?> screen) {
        if (click.slot < 0 || click.slot >= screen.getMenu().slots.size()) return false;
        ItemStack stack = screen.getMenu().slots.get(click.slot).getItem();
        return !stack.isEmpty() && !isUnlockableAbilityName(stack.getHoverName().getString(), click.abilityName);
    }

    private static int findVisibleQueueCandidate(AbstractContainerScreen<?> screen, int currentPage) {
        for (int i = 1; i < abilitiesToClick2.size(); i++) {
            AbilityMapData.Node node = abilitiesToClick2.get(i);
            if (node == null || node.meta == null || node.meta.page != currentPage) continue;
            AbilityTreeData.Ability ability = getAbilityFromNode(node, classTree);
            if (ability == null) continue;
            String name = extractAbilityNameFromHtml(ability.name);
            if (name != null && hasUnlockPrefix(name, screen)) return i;
        }
        return -1;
    }

    private static String stripFormatting(String value) {
        if (value == null) return "";
        return value.replaceAll("§#[0-9a-fA-F]{8}", "").replaceAll("§.", "").trim();
    }

    private static boolean isUnlockableAbilityName(String displayedName, String ability) {
        if (displayedName == null || ability == null) return false;
        String stripped = stripFormatting(displayedName);
        String target = "Unlock " + ability;
        return stripped.equals(target) || stripped.equals(target + " ability");
    }

    private static int findNamedSlot(AbstractContainerScreen<?> screen, String name) {
        int limit = Math.min(ABILITY_TREE_CONTENT_SLOTS, screen.getMenu().slots.size());
        for (int i = 0; i < limit; i++) {
            if (isSlotNamed(screen, i, name)) return i;
        }
        return -1;
    }

    private static boolean isSlotNamed(AbstractContainerScreen<?> screen, int slot, String name) {
        if (screen == null || slot < 0 || slot >= screen.getMenu().slots.size()) return false;
        ItemStack stack = screen.getMenu().getSlot(slot).getItem();
        return !stack.isEmpty() && stripFormatting(stack.getHoverName().getString()).contains(name);
    }

    private static int countFilledAbilityShardSockets(AbstractContainerScreen<?> screen) {
        int filled = 0;
        for (int slot : new int[]{11, 15, 40}) {
            if (isSlotNamed(screen, slot, "Ability Shard")) filled++;
        }
        return filled;
    }

    static public boolean clickOnNameInInventory(String nameToClick, AbstractContainerScreen<?> screen, Minecraft client) {
        for (int i = 0; i < screen.getMenu().slots.size(); i++) {
            Slot slot = screen.getMenu().slots.get(i);
            if (!slot.hasItem() || slot.getItem().getCustomName() == null) continue;
            String name = slot.getItem().getCustomName().getString();

            if (name.contains(nameToClick)) {
                clickSlotHelper(i, screen, client);
                return true;
            }
        }
        return false;
    }

    static public void clickSlotHelper(int slotid, AbstractContainerScreen<?> screen, Minecraft client) {
        ContainerUtils.clickOnSlot(
                slotid,
                screen.getMenu().containerId,
                screen.getMenu().getStateId(),
                0,
                screen.getMenu().getItems());
        ticksSinceLastAction = 0;
    }

    private static void shiftClickSlotHelper(int slotId, int mouseButton, AbstractContainerScreen<?> screen) {
        ContainerUtils.shiftClickOnSlot(
                slotId,
                screen.getMenu().containerId,
                screen.getMenu().getStateId(),
                mouseButton,
                screen.getMenu().getItems());
        ticksSinceLastAction = 0;
    }
}
