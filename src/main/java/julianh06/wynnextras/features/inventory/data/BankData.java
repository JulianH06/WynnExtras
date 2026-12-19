package julianh06.wynnextras.features.inventory.data;

import julianh06.wynnextras.core.WynnExtras;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.annotations.SerializedName;
import com.google.gson.reflect.TypeToken;
import julianh06.wynnextras.features.misc.ItemStackDeserializer;
import julianh06.wynnextras.features.misc.ItemStackSerializer;
import julianh06.wynnextras.utils.OptionalTypeAdapter;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

public abstract class BankData {
    private static final long ASYNC_SAVE_DELAY_MS = 250;
    private static final ScheduledExecutorService SAVE_EXECUTOR = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "WynnExtras BankData Save");
        thread.setDaemon(true);
        return thread;
    });
    private static final ConcurrentHashMap<Path, AtomicLong> ASYNC_SAVE_GENERATIONS = new ConcurrentHashMap<>();

    private int lastPage = 1;
    @SerializedName("BankPages")
    private HashMap<Integer, List<ItemStack>> bankPages = new HashMap<>();
    @SerializedName("BankPageNames")
    private HashMap<Integer, String> bankPageNames = new HashMap<>();
    private String characterNickname = null;
    private String characterClass = null;
    private int characterLevel = 0; // For character banks - stores the character's combat level
    private List<String> characterGamemode = List.of();
    private ItemStack lastHeldWeapon = ItemStack.EMPTY;
    private List<ItemStack> playerInventory = List.of();
    private List<ItemStack> playerArmor = List.of();
    private transient List<ItemStack> ingredientPouch = null;
    /** Per-page bag counts keyed by "RAID|TIER" (e.g. "NOG|LEGENDARY" -> 3). Stored as plain
     *  numbers so they survive serialization without depending on Wynntils item annotations. */
    private HashMap<Integer, HashMap<String, Integer>> bagCounts = new HashMap<>();
    public abstract Path getConfigPath();

    public void save() {
        Path path = getConfigPath();
        saveGeneration(path).incrementAndGet();
        writeToPath(path, this);
    }

    public void saveAsyncDebounced() {
        Path path = getConfigPath();
        BankDataSaveSnapshot snapshot = createSaveSnapshot();
        AtomicLong pathGeneration = saveGeneration(path);
        long generation = pathGeneration.incrementAndGet();
        SAVE_EXECUTOR.schedule(() -> {
            if (pathGeneration.get() != generation) {
                return;
            }
            writeToPath(path, snapshot);
        }, ASYNC_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private static AtomicLong saveGeneration(Path path) {
        return ASYNC_SAVE_GENERATIONS.computeIfAbsent(path.toAbsolutePath().normalize(), ignored -> new AtomicLong());
    }

    private static void writeToPath(Path path, Object data) {
        Path tempPath = null;
        try {
            Files.createDirectories(path.getParent());
            tempPath = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");

            try (Writer writer = Files.newBufferedWriter(tempPath)) {
                getGson().toJson(data, writer);
            }
            try {
                Files.move(tempPath, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING);
            }
            tempPath = null;
        } catch (Exception e) {
            WynnExtras.LOGGER.error("[WynnExtras] Couldn't write bank data to {}.", path, e);
        } finally {
            if (tempPath != null) {
                try {
                    Files.deleteIfExists(tempPath);
                } catch (IOException ignored) {}
            }
        }
    }

    public void load() {
        Path path = getConfigPath();
        try {
            Files.createDirectories(path.getParent());
        } catch (IOException e) {
            WynnExtras.LOGGER.error("[WynnExtras] Couldn't create config directory:");
            e.printStackTrace();
        }

        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                BankData loaded = getGson().fromJson(reader, this.getClass());
                if (loaded != null) {
                    this.bankPages = loaded.bankPages != null ? loaded.bankPages : new HashMap<>();
                    this.lastPage = loaded.lastPage;
                    this.bankPageNames = loaded.bankPageNames != null ? loaded.bankPageNames : new HashMap<>();
                    this.characterNickname = loaded.characterNickname;
                    this.characterClass = loaded.characterClass;
                    this.characterLevel = loaded.characterLevel;
                    this.characterGamemode = loaded.characterGamemode != null ? List.copyOf(loaded.characterGamemode) : List.of();
                    this.lastHeldWeapon = loaded.lastHeldWeapon == null ? ItemStack.EMPTY : loaded.lastHeldWeapon.copy();
                    this.playerInventory = loaded.playerInventory != null ? loaded.playerInventory : List.of();
                    this.playerArmor = loaded.playerArmor != null ? loaded.playerArmor : List.of();
                    this.ingredientPouch = null;
                    this.bagCounts = loaded.bagCounts != null ? loaded.bagCounts : new HashMap<>();
                } else {
                    clearData();
                }
            } catch (Exception e) {
                WynnExtras.LOGGER.error("[WynnExtras] Couldn't load bank data from {}, using empty data.", path, e);
                clearData();
            }
        } else {
            clearData();
        }
    }

    private void clearData() {
        this.bankPages = new HashMap<>();
        this.lastPage = 1;
        this.bankPageNames = new HashMap<>();
        this.characterNickname = null;
        this.characterClass = null;
        this.characterLevel = 0;
        this.characterGamemode = List.of();
        this.lastHeldWeapon = ItemStack.EMPTY;
        this.playerInventory = List.of();
        this.playerArmor = List.of();
        this.ingredientPouch = null;
        this.bagCounts = new HashMap<>();
    }

    public int getLastPage() {
        return lastPage;
    }

    public void setLastPage(int lastPage) {
        this.lastPage = lastPage;
    }

    public void incrementLastPage() {
        lastPage++;
    }

    public HashMap<Integer, List<ItemStack>> getBankPages() {
        return bankPages;
    }

    public HashMap<Integer, String> getBankPageNames() {
        return bankPageNames;
    }

    public String getCharacterNickname() {
        return characterNickname;
    }

    public int getCharacterLevel() {
        return characterLevel;
    }

    public String getCharacterClass() {
        return characterClass;
    }

    public List<String> getCharacterGamemode() {
        return characterGamemode == null ? List.of() : characterGamemode;
    }

    public boolean isIronmanCharacter() {
        return getCharacterGamemode().stream()
                .filter(Objects::nonNull)
                .map(mode -> mode.toLowerCase(java.util.Locale.ROOT))
                .anyMatch(mode -> mode.contains("ironman"));
    }

    public void setCharacterInfo(String characterNickname, int characterLevel) {
        this.characterNickname = characterNickname;
        this.characterLevel = characterLevel;
    }

    public void setCharacterInfo(String characterNickname, int characterLevel, List<String> characterGamemode) {
        setCharacterInfo(characterNickname, characterLevel);
        this.characterGamemode = characterGamemode == null ? List.of() : List.copyOf(characterGamemode);
    }

    public void setCharacterState(String characterClass, int characterLevel) {
        this.characterClass = characterClass;
        this.characterLevel = characterLevel;
    }

    public ItemStack getLastHeldWeapon() {
        return lastHeldWeapon == null ? ItemStack.EMPTY : lastHeldWeapon;
    }

    public void setLastHeldWeapon(ItemStack lastHeldWeapon) {
        this.lastHeldWeapon = lastHeldWeapon == null ? ItemStack.EMPTY : lastHeldWeapon.copy();
    }

    public List<ItemStack> getPlayerInventory() {
        return playerInventory;
    }

    public List<ItemStack> getPlayerArmor() {
        return playerArmor;
    }

    public void setPlayerInventorySnapshot(List<ItemStack> playerInventory, List<ItemStack> playerArmor) {
        this.playerInventory = copyItemList(playerInventory);
        this.playerArmor = copyItemList(playerArmor);
    }

    public boolean hasIngredientPouchSnapshot() {
        return ingredientPouch != null;
    }

    public List<ItemStack> getIngredientPouch() {
        return ingredientPouch == null ? List.of() : ingredientPouch;
    }

    public void setIngredientPouchSnapshot(List<ItemStack> ingredientPouch) {
        this.ingredientPouch = copyItemList(ingredientPouch);
    }

    public HashMap<Integer, HashMap<String, Integer>> getBagCounts() {
        return bagCounts;
    }

    private static List<ItemStack> copyItemList(List<ItemStack> items) {
        if (items == null) return List.of();
        return items.stream()
                .map(stack -> stack == null ? null : stack.copy())
                .toList();
    }

    private BankDataSaveSnapshot createSaveSnapshot() {
        BankDataSaveSnapshot snapshot = new BankDataSaveSnapshot();
        snapshot.lastPage = lastPage;
        snapshot.bankPages = copyBankPages(bankPages);
        snapshot.bankPageNames = bankPageNames == null ? new HashMap<>() : new HashMap<>(bankPageNames);
        snapshot.characterNickname = characterNickname;
        snapshot.characterClass = characterClass;
        snapshot.characterLevel = characterLevel;
        snapshot.characterGamemode = characterGamemode == null ? List.of() : List.copyOf(characterGamemode);
        snapshot.lastHeldWeapon = lastHeldWeapon == null ? ItemStack.EMPTY : lastHeldWeapon.copy();
        snapshot.playerInventory = copyItemList(playerInventory);
        snapshot.playerArmor = copyItemList(playerArmor);
        snapshot.bagCounts = copyBagCounts(bagCounts);
        return snapshot;
    }

    private static HashMap<Integer, List<ItemStack>> copyBankPages(HashMap<Integer, List<ItemStack>> pages) {
        HashMap<Integer, List<ItemStack>> copy = new HashMap<>();
        if (pages == null) return copy;
        pages.forEach((page, items) -> copy.put(page, copyItemList(items)));
        return copy;
    }

    private static HashMap<Integer, HashMap<String, Integer>> copyBagCounts(HashMap<Integer, HashMap<String, Integer>> counts) {
        HashMap<Integer, HashMap<String, Integer>> copy = new HashMap<>();
        if (counts == null) return copy;
        counts.forEach((page, pageCounts) -> copy.put(page, pageCounts == null ? new HashMap<>() : new HashMap<>(pageCounts)));
        return copy;
    }

    private static class BankDataSaveSnapshot {
        private int lastPage = 1;
        @SerializedName("BankPages")
        private HashMap<Integer, List<ItemStack>> bankPages = new HashMap<>();
        @SerializedName("BankPageNames")
        private HashMap<Integer, String> bankPageNames = new HashMap<>();
        private String characterNickname = null;
        private String characterClass = null;
        private int characterLevel = 0;
        private List<String> characterGamemode = List.of();
        private ItemStack lastHeldWeapon = ItemStack.EMPTY;
        private List<ItemStack> playerInventory = List.of();
        private List<ItemStack> playerArmor = List.of();
        private HashMap<Integer, HashMap<String, Integer>> bagCounts = new HashMap<>();
    }

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapterFactory(new TypeAdapterFactory() {
                @SuppressWarnings("unchecked")
                public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
                    if (!Optional.class.isAssignableFrom(type.getRawType())) {
                        return null;
                    }
                    Type actualType = ((ParameterizedType) type.getType()).getActualTypeArguments()[0];
                    TypeAdapter<?> delegate = gson.getAdapter(TypeToken.get(actualType));
                    return (TypeAdapter<T>) new OptionalTypeAdapter<>(delegate);
                }
            })
            .registerTypeAdapter(ItemStack.class, new ItemStackSerializer())
            .registerTypeAdapter(ItemStack.class, new ItemStackDeserializer())
            .setPrettyPrinting()
            .create();

    public static Gson getGson() {
        return GSON;
    }
}
