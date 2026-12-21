package julianh06.wynnextras.features.inventory.data;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;
import com.google.common.collect.ImmutableBiMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.crafting.data.WynnDataService;
import julianh06.wynnextras.utils.ItemUtils;
import julianh06.wynnextras.utils.MinecraftUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.SinglePreparationResourceReloader;
import net.minecraft.util.Identifier;
import net.minecraft.util.profiler.Profiler;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.RandomAccess;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class BankItemModels extends SinglePreparationResourceReloader<Map<Identifier, BiMap<Float, String>>> {
    private static final Identifier CUSTOM_MODEL_DATA = Identifier.ofVanilla("custom_model_data");
    private static volatile Map<Identifier, BiMap<Float, String>> models = Map.of();

    static final Identifier POTION = Identifier.ofVanilla("potion");
    private static volatile BankLegacyModels legacy;
    private static volatile Map<String, String> learned = new ConcurrentHashMap<>();
    private static volatile int revision;
    private static volatile int learnedRevision;
    private static Path learnedFile;
    private static boolean dirty;
    private static long lastSave;
    private static ItemStack[] seen = new ItemStack[0];
    private static List<Map<Float, String>> history;
    private static WynnDataService.WynnDataSnapshot catalog;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(BankItemModels::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            seen = new ItemStack[0];
            saveLearned();
        });
        ResourceLoader.get(ResourceType.CLIENT_RESOURCES).registerReloader(
                Identifier.of(WynnExtras.MOD_ID, "bank_item_models"), new BankItemModels());
    }

    @Override
    protected Map<Identifier, BiMap<Float, String>> prepare(ResourceManager manager, Profiler profiler) {
        Map<Identifier, BiMap<Float, String>> result = new HashMap<>();
        for (String item : List.of("potion", "leather_helmet", "leather_chestplate",
                "leather_leggings", "leather_boots", "player_head")) {
            Identifier file = Identifier.ofVanilla("items/" + item + ".json");
            var resource = manager.getResource(file);
            if (resource.isEmpty()) continue;
            try (Reader reader = resource.get().getReader()) {
                BiMap<Float, String> table = parse(reader);
                if (!table.isEmpty()) result.put(Identifier.ofVanilla(item), table);
            } catch (IOException | RuntimeException e) {
                WynnExtras.LOGGER.warn("Could not read bank item models from {}", file, e);
            }
        }
        return Map.copyOf(result);
    }

    @Override
    protected void apply(Map<Identifier, BiMap<Float, String>> prepared, ResourceManager manager, Profiler profiler) {
        if (models.equals(prepared)) return;
        saveLearned();
        dirty = false;
        models = prepared;
        learned = new ConcurrentHashMap<>();
        legacy = null;
        learnedFile = null;
        history = null;
        catalog = null;
        seen = new ItemStack[0];
        invalidate();

        var active = prepared.get(POTION);
        if (active == null) return;
        var client = MinecraftClient.getInstance();
        var downloads = FabricLoader.getInstance().getGameDir().resolve("downloads");
        BankModelCache.IO.execute(() -> {
            Path file = BankModelCache.learnedFile(active);
            var saved = BankModelCache.learned(file);
            var tables = BankModelCache.history(downloads, active);
            client.execute(() -> {
                if (models != prepared) return;
                learnedFile = file;
                saved.forEach((key, path) -> {
                    if (path != null) learned.merge(key, path, BankLegacyModels::agree);
                });
                history = tables;
                rebuildCatalog();
            });
        });
    }

    private static void rebuildCatalog() {
        catalog = WynnDataService.getInstance().snapshot();
        var snapshot = catalog;
        var tables = history;
        CompletableFuture.supplyAsync(() -> new BankLegacyModels(tables, snapshot), BankModelCache.IO)
                .thenAcceptAsync(resolver -> {
                    if (tables != history || snapshot != catalog) return;
                    legacy = resolver;
                    invalidate();
                }, MinecraftClient.getInstance())
                .exceptionally(error -> {
                    WynnExtras.LOGGER.warn("Could not index legacy bank models", error);
                    return null;
                });
    }

    private static void invalidate() {
        revision++;
        CrossClassBankSearch.invalidateClassSelectionWeaponCache();
    }

    private static void tick(MinecraftClient client) {
        if (history != null && catalog != WynnDataService.getInstance().snapshot()) rebuildCatalog();
        if (!models.containsKey(POTION) || !MinecraftUtils.isOnWynncraft()) return;
        var slots = client.player.currentScreenHandler.slots;
        if (seen.length != slots.size()) seen = new ItemStack[slots.size()];
        boolean changed = false;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i).getStack();
            if (seen[i] == stack) continue;
            seen[i] = stack;
            if (learn(stack)) changed = true;
        }
        if (changed) {
            dirty = true;
            CrossClassBankSearch.invalidateClassSelectionWeaponCache();
        }
        if (System.currentTimeMillis() - lastSave > 10000) saveLearned();
    }

    static boolean learn(ItemStack stack) {
        if (stack.isEmpty() || !POTION.equals(stack.get(DataComponentTypes.ITEM_MODEL))
                || !stack.contains(DataComponentTypes.CUSTOM_NAME)) return false;
        String path = name(stack);
        if (path == null || (path.startsWith("item/wynn/gui/") && !path.startsWith("item/wynn/gui/loot/"))) return false;
        String name = BankLegacyModels.name(stack);
        if (name.isBlank()) return false;
        String key = BankLegacyModels.key(stack, name);
        String previous = learned.get(key);
        if (previous != null && (previous.isEmpty() || previous.equals(path))) return false;
        learned.put(key, previous == null ? path : "");
        learnedRevision++;
        return true;
    }

    private static void saveLearned() {
        if (!dirty || learnedFile == null) return;
        dirty = false;
        lastSave = System.currentTimeMillis();
        Path file = learnedFile;
        var snapshot = Map.copyOf(learned);
        BankModelCache.IO.execute(() -> BankModelCache.saveLearned(file, snapshot));
    }

    static BiMap<Float, String> parse(Reader reader) {
        BiMap<Float, String> table = HashBiMap.create();
        findModels(JsonParser.parseReader(reader), table);
        return ImmutableBiMap.copyOf(table);
    }

    // Wynncraft wraps the same base model table in multiple branches for GUI layers.
    private static void findModels(JsonElement node, BiMap<Float, String> names) {
        if (!names.isEmpty()) return;
        if (node.isJsonArray()) {
            for (JsonElement child : node.getAsJsonArray()) findModels(child, names);
        } else if (node.isJsonObject()) {
            JsonObject object = node.getAsJsonObject();
            if (object.has("entries") && object.has("property")
                    && CUSTOM_MODEL_DATA.equals(Identifier.tryParse(object.get("property").getAsString()))
                    && (!object.has("index") || object.get("index").getAsInt() == 0)) {
                Map<String, Integer> occurrences = new HashMap<>();
                for (JsonElement element : object.getAsJsonArray("entries")) {
                    JsonObject entry = element.getAsJsonObject();
                    if (!entry.has("model") || !entry.has("threshold")) continue;
                    String path = modelPath(entry.get("model"));
                    if (path == null) continue;
                    // Several powder tiers share one model. Keep their order within that model.
                    int number = occurrences.merge(path, 1, Integer::sum);
                    names.put(entry.get("threshold").getAsFloat(), number == 1 ? path : path + "#" + number);
                }
                return;
            }
            for (JsonElement child : object.asMap().values()) findModels(child, names);
        }
    }

    private static String modelPath(JsonElement node) {
        if (node.isJsonPrimitive()) {
            String path = node.getAsString();
            if (path.startsWith("minecraft:")) path = path.substring("minecraft:".length());
            return path.startsWith("item/wynn/") ? path : null;
        }
        if (node.isJsonObject() || node.isJsonArray()) {
            Iterable<JsonElement> children = node.isJsonObject() ? node.getAsJsonObject().asMap().values() : node.getAsJsonArray();
            for (JsonElement child : children) {
                String path = modelPath(child);
                if (path != null) return path;
            }
        }
        return null;
    }

    static boolean available() {
        return !models.isEmpty();
    }

    private static BiMap<Float, String> tableFor(ItemStack stack) {
        Identifier item = stack.get(DataComponentTypes.ITEM_MODEL);
        return item == null ? null : models.get(item);
    }

    static String name(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        Float id = ItemUtils.getFirsCustomModelDataFloat(stack);
        if (id == null) return null;
        BiMap<Float, String> table = tableFor(stack);
        return table == null ? null : table.get(id);
    }

    static List<String> names(List<ItemStack> stacks) {
        return available() ? stacks.stream().map(BankItemModels::name).toList() : null;
    }

    static List<ItemStack> display(List<ItemStack> stacks, List<String> names) {
        if (stacks == null || stacks.isEmpty()) return stacks;
        return new DisplayList(stacks, names);
    }

    // Search results and widgets retain this view, even across a resource reload.
    private static final class DisplayList extends AbstractList<ItemStack> implements RandomAccess {
        private final List<ItemStack> originals;
        private final List<String> names;
        private final ItemStack[] shown;
        private final Map<String, String> observed = new HashMap<>();
        private int modelRevision = -1;
        private int lastLearnedRevision = -1;

        private DisplayList(List<ItemStack> stacks, List<String> names) {
            originals = stacks;
            this.names = names != null && names.size() == stacks.size() ? names : null;
            shown = new ItemStack[stacks.size()];
        }

        @Override
        public int size() {
            return shown.length;
        }

        @Override
        public ItemStack get(int index) {
            int current = revision;
            int learnedAt = learnedRevision;
            if (modelRevision != current || (names == null && lastLearnedRevision != learnedAt && learnedModelsChanged())) {
                refresh();
                modelRevision = current;
            }
            lastLearnedRevision = learnedAt;
            return shown[index];
        }

        private boolean learnedModelsChanged() {
            for (var entry : observed.entrySet()) {
                if (!Objects.equals(entry.getValue(), learned.get(entry.getKey()))) return true;
            }
            return false;
        }

        private void refresh() {
            String[] paths = names == null ? new String[shown.length] : names.toArray(String[]::new);
            BankLegacyModels resolver = legacy;
            if (names == null && resolver != null) {
                observed.clear();
                resolver.resolve(originals, paths, learned, observed);
            }
            for (int i = 0; i < shown.length; i++) {
                shown[i] = display(originals.get(i), paths[i], shown[i]);
            }
        }
    }

    private static String equipmentSlotModel(ItemStack stack) {
        if (!POTION.equals(stack.get(DataComponentTypes.ITEM_MODEL)) || stack.contains(DataComponentTypes.TOOLTIP_STYLE)
                || !stack.getOrDefault(DataComponentTypes.LORE, LoreComponent.DEFAULT).lines().isEmpty()) return null;
        var label = stack.getCustomName();
        if (label == null) return null;
        return switch (label.getString()) {
            case "Helmet Slot" -> "item/wynn/gui/slot/helmet";
            case "Chestplate Slot" -> "item/wynn/gui/slot/chestplate";
            case "Leggings Slot" -> "item/wynn/gui/slot/leggings";
            case "Boots Slot" -> "item/wynn/gui/slot/boots";
            case "Ring Slot" -> "item/wynn/gui/slot/ring";
            case "Bracelet Slot" -> "item/wynn/gui/slot/bracelet";
            case "Necklace Slot" -> "item/wynn/gui/slot/necklace";
            default -> null;
        };
    }

    private static ItemStack display(ItemStack stack, String name, ItemStack previous) {
        if (stack == null || stack.isEmpty()) return stack;
        String slot = equipmentSlotModel(stack);
        if (slot != null) name = slot;
        if (name == null) return stack;
        BiMap<Float, String> table = tableFor(stack);
        if (table == null) return stack;
        Float id = table.inverse().get(name);
        CustomModelDataComponent data = stack.get(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (id == null || data == null || data.floats().isEmpty() || id.equals(data.floats().getFirst())) return stack;
        if (previous != null && id.equals(ItemUtils.getFirsCustomModelDataFloat(previous))) return previous;

        List<Float> floats = new ArrayList<>(data.floats());
        floats.set(0, id);
        ItemStack copy = stack.copy();
        copy.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(
                floats, data.flags(), data.strings(), data.colors()));
        return copy;
    }
}
