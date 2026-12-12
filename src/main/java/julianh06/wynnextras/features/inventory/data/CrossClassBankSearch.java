package julianh06.wynnextras.features.inventory.data;

import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.wynncraft.item.WynnItemData;
import julianh06.wynnextras.wynncraft.item.WynnItemParser;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.utils.SearchQueryParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Utility for searching across all character bank files.
 * Triggered when search query contains '@'.
 */
public class CrossClassBankSearch {
    private static final String CHARACTER_BANK_PREFIX = "characterbank_";
    private static final String JSON_SUFFIX = ".json";
    private static final int ACCOUNT_BANK_MAX_PAGES = 21;
    private static final int CHARACTER_BANK_MAX_PAGES = 12;
    private static final long CLASS_SELECTION_WEAPON_CACHE_MS = 30000L;
    private static final ExecutorService SEARCH_COORDINATOR = Executors.newSingleThreadExecutor(daemonThreadFactory("WynnExtras Bank Search Coordinator"));
    private static final Map<Path, CachedWeaponData> CLASS_SELECTION_WEAPON_CACHE = new ConcurrentHashMap<>();
    private static final Map<Path, CompletableFuture<CachedWeaponData>> CLASS_SELECTION_WEAPON_LOADS = new ConcurrentHashMap<>();
    private static final AtomicLong CLASS_SELECTION_WEAPON_CACHE_GENERATION = new AtomicLong();

    public record SearchRequest(
            Path configDir,
            String currentCharacterId,
            String query,
            boolean includeCurrentCharacter,
            boolean includeAccountBank,
            boolean allPages,
            Map<Integer, List<ItemStack>> accountBankPages,
            int accountLastPage,
            Map<Integer, List<ItemStack>> miscBucketPages,
            int miscBucketLastPage,
            Map<Integer, List<ItemStack>> bookshelfPages,
            int bookshelfLastPage,
            String currentCharacterNickname,
            int currentCharacterLevel,
            boolean currentIngredientPouchAvailable,
            List<ItemStack> currentIngredientPouch
    ) {}

    private record CachedWeaponData(List<CharacterWeaponData> characters, long loadedAtMs) {}
    private record CharacterWeaponData(String characterId, String nickname, int level, ItemStack weapon,
                                       long modifiedAtMs) {}

    /**
     * Result of a cross-class search
     */
    public static class SearchResult {
        public enum Type {
            BANK_PAGE,
            PLAYER_INVENTORY,
            INGREDIENT_POUCH,
            MISC_BUCKET,
            TOME_BOOKSHELF
        }

        public final String characterId;
        public final String characterNickname; // e.g., "Dark Wizard", "Archer", etc.
        public final int characterLevel; // Combat level of the character
        public final int pageNumber;
        public final List<ItemStack> matchingItems;
        public final List<ItemStack> pageItems;
        public final List<ItemStack> armorItems;
        public final Type type;

        public SearchResult(String characterId, String characterNickname, int characterLevel, int pageNumber, List<ItemStack> matchingItems, List<ItemStack> pageItems) {
            this(characterId, characterNickname, characterLevel, pageNumber, matchingItems, pageItems, Collections.emptyList(), Type.BANK_PAGE);
        }

        public SearchResult(String characterId, String characterNickname, int characterLevel, int pageNumber, List<ItemStack> matchingItems, List<ItemStack> pageItems, List<ItemStack> armorItems, Type type) {
            this.characterId = characterId;
            this.characterNickname = characterNickname;
            this.characterLevel = characterLevel;
            this.pageNumber = pageNumber;
            this.matchingItems = matchingItems;
            this.pageItems = pageItems;
            this.armorItems = armorItems;
            this.type = type;
        }
    }

    /**
     * Search across all character banks for items matching the query.
     * @param query The search query (without the @ prefix)
     * @return List of search results from all characters
     */
    public static List<SearchResult> searchAllCharacters(String query) {
        return search(createRequest(query, false, false, false));
    }

    public static SearchRequest createRequest(String query, boolean includeCurrentCharacter, boolean includeAccountBank, boolean allPages) {
        if (MinecraftUtils.player() == null) return null;

        Path configDir = FabricLoader.getInstance().getConfigDir()
                .resolve("wynnextras/" + MinecraftUtils.player().getUuid().toString());

        Map<Integer, List<ItemStack>> accountBankPages = includeAccountBank
                ? snapshotAccountBankPages()
                : Collections.emptyMap();
        int accountLastPage = includeAccountBank && AccountBankData.INSTANCE != null
                ? AccountBankData.INSTANCE.getLastPage()
                : 0;
        Map<Integer, List<ItemStack>> miscBucketPages = includeAccountBank
                ? snapshotBankPages(MiscBucketData.INSTANCE)
                : Collections.emptyMap();
        int miscBucketLastPage = includeAccountBank && MiscBucketData.INSTANCE != null
                ? MiscBucketData.INSTANCE.getLastPage()
                : 0;
        Map<Integer, List<ItemStack>> bookshelfPages = includeAccountBank
                ? snapshotBankPages(BookshelfData.INSTANCE)
                : Collections.emptyMap();
        int bookshelfLastPage = includeAccountBank && BookshelfData.INSTANCE != null
                ? BookshelfData.INSTANCE.getLastPage()
                : 0;

        SearchRequest request = new SearchRequest(
                configDir,
                BankOverlay.currentCharacterID,
                query == null ? "" : query,
                includeCurrentCharacter,
                includeAccountBank,
                allPages,
                accountBankPages,
                accountLastPage,
                miscBucketPages,
                miscBucketLastPage,
                bookshelfPages,
                bookshelfLastPage,
                CharacterBankData.INSTANCE.getCharacterNickname(),
                CharacterBankData.INSTANCE.getCharacterLevel(),
                CharacterBankData.INSTANCE.hasIngredientPouchSnapshot(),
                copyItemList(CharacterBankData.INSTANCE.getIngredientPouch())
        );
        return request;
    }

    public static CompletableFuture<List<SearchResult>> searchAsync(SearchRequest request) {
        if (request == null) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }

        return CompletableFuture.supplyAsync(() -> search(request), SEARCH_COORDINATOR);
    }

    /**
     * Loads the same ordered result set as {@link #search(SearchRequest)}, but publishes each
     * character as soon as its file has been read. The callback is invoked on the search worker.
     */
    public static CompletableFuture<Void> searchAsyncProgressive(SearchRequest request,
                                                                  java.util.function.Consumer<List<SearchResult>> onBatch) {
        if (request == null) {
            onBatch.accept(Collections.emptyList());
            return CompletableFuture.completedFuture(null);
        }

        return CompletableFuture.runAsync(() -> searchProgressively(request, onBatch), SEARCH_COORDINATOR);
    }

    private static void searchProgressively(SearchRequest request,
                                            java.util.function.Consumer<List<SearchResult>> onBatch) {
        SearchQueryParser.ParsedQuery parsedQuery = request.allPages()
                ? null
                : SearchQueryParser.parse(request.query());
        if (request.includeAccountBank()) {
            List<SearchResult> accountResults = request.allPages()
                    ? getAccountBankPages(request.accountBankPages(), request.accountLastPage())
                    : searchAccountBank(request.accountBankPages(), parsedQuery);
            if (!accountResults.isEmpty()) onBatch.accept(accountResults);
        }

        List<SearchResult> pouchResults = new ArrayList<>();
        if (request.configDir() != null && Files.exists(request.configDir())) {
            List<Path> bankFiles = new ArrayList<>(listCharacterBankFiles(request.configDir()));
            if (request.currentCharacterId() != null) {
                for (int i = 0; i < bankFiles.size(); i++) {
                    if (Objects.equals(getCharacterId(bankFiles.get(i)), request.currentCharacterId())) {
                        Path currentFile = bankFiles.remove(i);
                        bankFiles.add(0, currentFile);
                        break;
                    }
                }
            }
            for (Path file : bankFiles) {
                if (Thread.currentThread().isInterrupted()) return;
                String characterId = getCharacterId(file);
                if (isNullClassName(characterId)) continue;

                List<SearchResult> characterResults = searchCharacterFile(file, request, parsedQuery);
                characterResults.removeIf(result -> {
                    if (result.type != SearchResult.Type.INGREDIENT_POUCH) return false;
                    if (Objects.equals(result.characterId, request.currentCharacterId())) return true;
                    pouchResults.add(result);
                    return true;
                });
                if (!characterResults.isEmpty()) onBatch.accept(characterResults);
            }

            SearchResult currentPouch = searchCurrentIngredientPouch(request, parsedQuery);
            if (currentPouch != null) pouchResults.add(currentPouch);
        }
        if (!pouchResults.isEmpty()) onBatch.accept(pouchResults);

        if (request.includeAccountBank()) {
            List<SearchResult> storageResults = new ArrayList<>();
            storageResults.addAll(request.allPages()
                    ? getStoragePages(request.miscBucketPages(), request.miscBucketLastPage(), "__misc_bucket__", "Misc Bucket", SearchResult.Type.MISC_BUCKET)
                    : searchStoragePages(request.miscBucketPages(), parsedQuery, "__misc_bucket__", "Misc Bucket", SearchResult.Type.MISC_BUCKET));
            storageResults.addAll(request.allPages()
                    ? getStoragePages(request.bookshelfPages(), request.bookshelfLastPage(), "__tome_bookshelf__", "Tome Bookshelf", SearchResult.Type.TOME_BOOKSHELF)
                    : searchStoragePages(request.bookshelfPages(), parsedQuery, "__tome_bookshelf__", "Tome Bookshelf", SearchResult.Type.TOME_BOOKSHELF));
            if (!storageResults.isEmpty()) onBatch.accept(storageResults);
        }
    }

    public static List<SearchResult> search(SearchRequest request) {
        List<SearchResult> results = new ArrayList<>();
        if (request == null) return results;

        SearchQueryParser.ParsedQuery parsedQuery = request.allPages()
                ? null
                : SearchQueryParser.parse(request.query());

        List<SearchResult> miscBucketResults = Collections.emptyList();
        List<SearchResult> bookshelfResults = Collections.emptyList();
        if (request.includeAccountBank()) {
            results.addAll(request.allPages()
                    ? getAccountBankPages(request.accountBankPages(), request.accountLastPage())
                    : searchAccountBank(request.accountBankPages(), parsedQuery));
            miscBucketResults = request.allPages()
                    ? getStoragePages(request.miscBucketPages(), request.miscBucketLastPage(), "__misc_bucket__", "Misc Bucket", SearchResult.Type.MISC_BUCKET)
                    : searchStoragePages(request.miscBucketPages(), parsedQuery, "__misc_bucket__", "Misc Bucket", SearchResult.Type.MISC_BUCKET);
            bookshelfResults = request.allPages()
                    ? getStoragePages(request.bookshelfPages(), request.bookshelfLastPage(), "__tome_bookshelf__", "Tome Bookshelf", SearchResult.Type.TOME_BOOKSHELF)
                    : searchStoragePages(request.bookshelfPages(), parsedQuery, "__tome_bookshelf__", "Tome Bookshelf", SearchResult.Type.TOME_BOOKSHELF);
        }

        if (request.configDir() != null && Files.exists(request.configDir())) {
            List<SearchResult> characterResults = searchCharacterFiles(listCharacterBankFiles(request.configDir()), request, parsedQuery);
            characterResults.removeIf(result -> result.type == SearchResult.Type.INGREDIENT_POUCH
                    && Objects.equals(result.characterId, request.currentCharacterId()));
            SearchResult currentPouch = searchCurrentIngredientPouch(request, parsedQuery);
            if (currentPouch != null) characterResults.add(currentPouch);
            characterResults.stream()
                    .filter(result -> result.type != SearchResult.Type.INGREDIENT_POUCH)
                    .forEach(results::add);
            characterResults.stream()
                    .filter(result -> result.type == SearchResult.Type.INGREDIENT_POUCH)
                    .forEach(results::add);
        }

        results.addAll(miscBucketResults);
        results.addAll(bookshelfResults);
        return results;
    }

    private static SearchResult searchCurrentIngredientPouch(SearchRequest request,
                                                              SearchQueryParser.ParsedQuery query) {
        if (!request.currentIngredientPouchAvailable() || request.currentCharacterId() == null) return null;
        List<ItemStack> contents = request.currentIngredientPouch();
        if (!request.allPages()) {
            boolean hasMatch = contents.stream().anyMatch(stack -> matchesStack(stack, query));
            if (!hasMatch) return null;
        }
        return new SearchResult(
                request.currentCharacterId(),
                request.currentCharacterNickname(),
                request.currentCharacterLevel(),
                -1,
                contents,
                contents,
                Collections.emptyList(),
                SearchResult.Type.INGREDIENT_POUCH
        );
    }

    /**
     * Load a character bank file and search for matching items
     */
    private static List<SearchResult> searchCharacterBank(Path file, String characterId, SearchQueryParser.ParsedQuery query, String currentCharacterId) {
        List<SearchResult> results = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(file)) {
            BankData data = BankData.getGson().fromJson(reader, CharacterBankData.class);
            if (data == null || data.getBankPages() == null) return results;
            ensureIngredientPouchSnapshot(data);
            if (isInvalidCharacterBank(characterId, data)) return results;

            String nickname = data.getCharacterNickname();
            int level = data.getCharacterLevel();
            if (data.isIronmanCharacter()) {
                SearchResult pouchResult = searchIngredientPouch(characterId, nickname, level, data, query, false);
                if (pouchResult != null) results.add(pouchResult);
                return results;
            }

            for (Map.Entry<Integer, List<ItemStack>> entry : data.getBankPages().entrySet()) {
                int pageNum = entry.getKey();
                List<ItemStack> pageItems = entry.getValue();

                if (pageItems == null) continue;

                List<ItemStack> matchingItems = new ArrayList<>();

                for (ItemStack stack : pageItems) {
                    if (stack == null || stack.isEmpty()) continue;

                    WynnItemData itemModel = WynnItemParser.parse(stack).orElse(null);
                    if (SearchQueryParser.matches(stack, itemModel, query)) {
                        matchingItems.add(stack);
                    }
                }

                if (!matchingItems.isEmpty()) {
                    results.add(new SearchResult(characterId, nickname, level, pageNum, matchingItems, pageItems));
                }
            }

            if (!characterId.equals(currentCharacterId)) {
                SearchResult inventoryResult = searchPlayerInventory(characterId, nickname, level, data, query);
                if (inventoryResult != null) results.add(inventoryResult);
            }
            SearchResult pouchResult = searchIngredientPouch(characterId, nickname, level, data, query, false);
            if (pouchResult != null) results.add(pouchResult);
        } catch (Exception exception) {
            WynnExtras.LOGGER.warn("Could not load character bank search data from {}", file, exception);
        }

        return results;
    }

    public static ItemStack findLastHeldWeaponForClassSelection(String stableId, String name, String classType, int level,
                                                                boolean requireUniqueBankMatch) {
        if (MinecraftUtils.player() == null) return ItemStack.EMPTY;

        Path configDir = FabricLoader.getInstance().getConfigDir()
                .resolve("wynnextras/" + MinecraftUtils.player().getUuid().toString());
        if (!Files.exists(configDir)) return ItemStack.EMPTY;

        return findLastHeldWeapon(configDir, stableId, name, classType, level, requireUniqueBankMatch);
    }

    public static void invalidateClassSelectionWeaponCache() {
        CLASS_SELECTION_WEAPON_CACHE.clear();
        CLASS_SELECTION_WEAPON_CACHE_GENERATION.incrementAndGet();
        CLASS_SELECTION_WEAPON_LOADS.clear();
    }

    /**
     * Get ALL pages from ALL other characters (for just @ search with no filter)
     */
    public static List<SearchResult> getAllCharacterPages() {
        return search(createRequest("", false, false, true));
    }

    /**
     * Get ALL pages from ALL characters including the current one, with account bank on top
     */
    public static List<SearchResult> getAllCharacterPagesIncludingCurrent() {
        return search(createRequest("", true, true, true));
    }

    /**
     * Search across all character banks including the current one, with account bank on top
     */
    public static List<SearchResult> searchAllCharactersIncludingCurrent(String query) {
        return search(createRequest(query, true, true, false));
    }

    /**
     * Get all account bank pages as SearchResults
     */
    public static List<SearchResult> getAccountBankPages() {
        return getAccountBankPages(snapshotAccountBankPages(), AccountBankData.INSTANCE.getLastPage());
    }

    private static List<SearchResult> getAccountBankPages(Map<Integer, List<ItemStack>> accountBankPages, int accountLastPage) {
        List<SearchResult> results = new ArrayList<>();
        try {
            if (accountBankPages == null) return results;

            int pageCount = Math.min(Math.max(accountLastPage, accountBankPages.size()), ACCOUNT_BANK_MAX_PAGES);
            for (int pageNum = 0; pageNum < pageCount; pageNum++) {
                List<ItemStack> pageItems = accountBankPages.get(pageNum);
                if (pageItems == null) pageItems = Collections.emptyList();
                results.add(new SearchResult("__account__", "Account Bank", 0, pageNum, pageItems, pageItems));
            }
        } catch (Exception ignored) { }
        return results;
    }

    private static List<SearchResult> getStoragePages(Map<Integer, List<ItemStack>> pages, int lastPage, String storageId, String storageName, SearchResult.Type type) {
        List<SearchResult> results = new ArrayList<>();
        try {
            if (pages == null) return results;

            int pageCount = Math.clamp(lastPage, pages.size(), CHARACTER_BANK_MAX_PAGES);
            for (int pageNum = 0; pageNum < pageCount; pageNum++) {
                List<ItemStack> pageItems = pages.get(pageNum);
                if (pageItems == null) pageItems = Collections.emptyList();
                results.add(new SearchResult(storageId, storageName, 0, pageNum, pageItems, pageItems, Collections.emptyList(), type));
            }
        } catch (Exception ignored) { }
        return results;
    }

    private static ItemStack findLastHeldWeapon(Path configDir, String stableId, String name, String classType, int level,
                                                boolean requireUniqueBankMatch) {
        List<CharacterWeaponData> bankCharacters = getClassSelectionWeaponData(configDir);
        int bestScore = 0;
        int bestCount = 0;
        ItemStack bestWeapon = ItemStack.EMPTY;
        long bestModifiedAtMs = Long.MIN_VALUE;

        for (CharacterWeaponData character : bankCharacters) {
            int score = scoreClassSelectionBankMatch(character.characterId(), character.nickname(), character.level(),
                    stableId, name, classType, level);
            if (score <= 0) continue;

            if (score > bestScore) {
                bestScore = score;
                bestCount = 1;
                bestWeapon = character.weapon().copy();
                bestModifiedAtMs = character.modifiedAtMs();
            } else if (score == bestScore) {
                bestCount++;
                if (!requireUniqueBankMatch && shouldPreferHeldWeaponCandidate(character, bestWeapon, bestModifiedAtMs)) {
                    bestWeapon = character.weapon().copy();
                    bestModifiedAtMs = character.modifiedAtMs();
                }
            }
        }

        if (bestScore < 70) return ItemStack.EMPTY;
        if (requireUniqueBankMatch && bestCount != 1) return ItemStack.EMPTY;
        return bestWeapon;
    }

    private static boolean shouldPreferHeldWeaponCandidate(CharacterWeaponData candidate, ItemStack bestWeapon, long bestModifiedAtMs) {
        if (candidate.weapon().isEmpty()) return false;
        if (bestWeapon == null || bestWeapon.isEmpty()) return true;
        return candidate.modifiedAtMs() > bestModifiedAtMs;
    }

    private static List<CharacterWeaponData> getClassSelectionWeaponData(Path configDir) {
        long now = System.currentTimeMillis();
        CachedWeaponData cached = CLASS_SELECTION_WEAPON_CACHE.get(configDir);
        if (cached != null && now - cached.loadedAtMs() < CLASS_SELECTION_WEAPON_CACHE_MS) {
            return cached.characters();
        }

        CLASS_SELECTION_WEAPON_CACHE.remove(configDir, cached);
        long generation = CLASS_SELECTION_WEAPON_CACHE_GENERATION.get();
        CLASS_SELECTION_WEAPON_LOADS.computeIfAbsent(configDir, path -> {
            CompletableFuture<CachedWeaponData> load = CompletableFuture.supplyAsync(
                    () -> loadClassSelectionWeaponData(path), SEARCH_COORDINATOR);
            load.whenComplete((result, error) -> {
                CLASS_SELECTION_WEAPON_LOADS.remove(path, load);
                if (error == null && result != null && generation == CLASS_SELECTION_WEAPON_CACHE_GENERATION.get()) {
                    CLASS_SELECTION_WEAPON_CACHE.put(path, result);
                }
            });
            return load;
        });
        return Collections.emptyList();
    }

    private static CachedWeaponData loadClassSelectionWeaponData(Path configDir) {
        long loadedAtMs = System.currentTimeMillis();
        List<CharacterWeaponData> characters = new ArrayList<>();
        for (Path file : listCharacterBankFiles(configDir)) {
            String characterId = getCharacterId(file);
            if (isNullClassName(characterId)) continue;

            try (Reader reader = Files.newBufferedReader(file)) {
                BankData data = BankData.getGson().fromJson(reader, CharacterBankData.class);
                if (data == null || isInvalidCharacterBank(characterId, data)) continue;

                ItemStack weapon = data.getLastHeldWeapon();
                long modifiedAtMs = Files.getLastModifiedTime(file).toMillis();
                characters.add(new CharacterWeaponData(
                        characterId,
                        data.getCharacterNickname(),
                        data.getCharacterLevel(),
                        weapon == null ? ItemStack.EMPTY : weapon.copy(),
                        modifiedAtMs
                ));
            } catch (Exception ignored) { }
        }

        return new CachedWeaponData(characters, loadedAtMs);
    }

    private static int scoreClassSelectionBankMatch(String characterId, String nickname, int bankLevel, String stableId,
                                                    String name, String classType, int level) {
        String normalizedStableId = safeLower(stableId).replace("-", "");
        String normalizedCharacterId = safeLower(characterId).replace("-", "");
        if (!normalizedStableId.isEmpty() && !normalizedCharacterId.isEmpty()
                && (normalizedStableId.equals(normalizedCharacterId)
                || normalizedStableId.contains(normalizedCharacterId)
                || normalizedCharacterId.contains(normalizedStableId))) return 100;

        if (level > 0 && bankLevel == level) {
            String normalizedNickname = normalizeClassSelectionMatchText(nickname);
            String normalizedName = normalizeClassSelectionMatchText(name);
            String normalizedClassType = normalizeClassSelectionMatchText(classType);
            if (!normalizedNickname.isEmpty()
                    && (normalizedNickname.equals(normalizedName) || normalizedNickname.equals(normalizedClassType))) {
                return 70;
            }
        }
        return 0;
    }

    private static String safeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeClassSelectionMatchText(String value) {
        return safeLower(value).replaceAll("[^a-z0-9]", "");
    }

    /**
     * Search account bank pages with a query
     */
    private static List<SearchResult> searchAccountBank(SearchQueryParser.ParsedQuery query) {
        return searchAccountBank(snapshotAccountBankPages(), query);
    }

    private static List<SearchResult> searchAccountBank(Map<Integer, List<ItemStack>> accountBankPages, SearchQueryParser.ParsedQuery query) {
        List<SearchResult> results = new ArrayList<>();
        try {
            if (accountBankPages == null) return results;

            for (Map.Entry<Integer, List<ItemStack>> entry : accountBankPages.entrySet()) {
                int pageNum = entry.getKey();
                List<ItemStack> pageItems = entry.getValue();
                if (pageItems == null) continue;

                List<ItemStack> matchingItems = new ArrayList<>();
                for (ItemStack stack : pageItems) {
                    if (stack == null || stack.isEmpty()) continue;
                    WynnItemData itemModel = WynnItemParser.parse(stack).orElse(null);
                    if (SearchQueryParser.matches(stack, itemModel, query)) {
                        matchingItems.add(stack);
                    }
                }
                if (!matchingItems.isEmpty()) {
                    results.add(new SearchResult("__account__", "Account Bank", 0, pageNum, matchingItems, pageItems));
                }
            }
        } catch (Exception ignored) { }
        return results;
    }

    private static List<SearchResult> searchStoragePages(Map<Integer, List<ItemStack>> pages, SearchQueryParser.ParsedQuery query, String storageId, String storageName, SearchResult.Type type) {
        List<SearchResult> results = new ArrayList<>();
        try {
            if (pages == null) return results;

            for (Map.Entry<Integer, List<ItemStack>> entry : pages.entrySet()) {
                int pageNum = entry.getKey();
                List<ItemStack> pageItems = entry.getValue();
                if (pageItems == null) continue;

                List<ItemStack> matchingItems = new ArrayList<>();
                for (ItemStack stack : pageItems) {
                    if (matchesStack(stack, query)) matchingItems.add(stack);
                }
                if (!matchingItems.isEmpty()) {
                    results.add(new SearchResult(storageId, storageName, 0, pageNum, matchingItems, pageItems, Collections.emptyList(), type));
                }
            }
        } catch (Exception ignored) { }
        return results;
    }

    private static List<SearchResult> searchCharacterFile(Path file, SearchRequest request, SearchQueryParser.ParsedQuery parsedQuery) {
        String characterId = getCharacterId(file);

        if (isNullClassName(characterId)) return Collections.emptyList();
        if (!request.includeCurrentCharacter() && characterId.equals(request.currentCharacterId())) {
            return loadIngredientPouch(file, characterId, parsedQuery, request.allPages());
        }

        return request.allPages()
                ? loadAllPagesFromCharacter(file, characterId, request.currentCharacterId())
                : searchCharacterBank(file, characterId, parsedQuery, request.currentCharacterId());
    }

    private static List<SearchResult> loadIngredientPouch(Path file, String characterId,
                                                          SearchQueryParser.ParsedQuery query, boolean allPages) {
        try (Reader reader = Files.newBufferedReader(file)) {
            BankData data = BankData.getGson().fromJson(reader, CharacterBankData.class);
            if (data == null || isInvalidCharacterBank(characterId, data)) {
                return Collections.emptyList();
            }
            ensureIngredientPouchSnapshot(data);
            SearchResult result = searchIngredientPouch(characterId, data.getCharacterNickname(),
                    data.getCharacterLevel(), data, query, allPages);
            return result == null ? Collections.emptyList() : List.of(result);
        } catch (Exception exception) {
            WynnExtras.LOGGER.warn("Could not load ingredient pouch from {}", file, exception);
            return Collections.emptyList();
        }
    }

    private static List<SearchResult> searchCharacterFiles(List<Path> bankFiles, SearchRequest request, SearchQueryParser.ParsedQuery parsedQuery) {
        List<SearchResult> results = new ArrayList<>();
        if (bankFiles.isEmpty()) return results;

        String currentCharacterId = request.currentCharacterId();
        if (currentCharacterId != null) {
            for (Path file : bankFiles) {
                if (Objects.equals(getCharacterId(file), currentCharacterId)) {
                    results.addAll(searchCharacterFile(file, request, parsedQuery));
                    break;
                }
            }
        }

        for (Path file : bankFiles) {
            if (Objects.equals(getCharacterId(file), currentCharacterId)) continue;
            results.addAll(searchCharacterFile(file, request, parsedQuery));
        }

        return results;
    }

    private static List<Path> listCharacterBankFiles(Path configDir) {
        try (Stream<Path> files = Files.list(configDir)) {
            return files
                    .filter(CrossClassBankSearch::isCharacterBankFile)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        } catch (IOException e) {
            return Collections.emptyList();
        }
    }

    private static Map<Integer, List<ItemStack>> snapshotAccountBankPages() {
        return snapshotBankPages(AccountBankData.INSTANCE);
    }

    private static Map<Integer, List<ItemStack>> snapshotBankPages(BankData data) {
        if (data == null || data.getBankPages() == null) return Collections.emptyMap();

        return data.getBankPages().entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> copyItemList(entry.getValue())
                ));
    }

    private static List<ItemStack> copyItemList(List<ItemStack> items) {
        if (items == null) return Collections.emptyList();
        return items.stream()
                .map(stack -> stack == null ? null : stack.copy())
                .collect(Collectors.toList());
    }

    private static ThreadFactory daemonThreadFactory(String name) {
        AtomicInteger counter = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, name + "-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    /**
     * Load ALL pages from a character bank file (no filtering)
     */
    private static List<SearchResult> loadAllPagesFromCharacter(Path file, String characterId, String currentCharacterId) {
        List<SearchResult> results = new ArrayList<>();

        try (Reader reader = Files.newBufferedReader(file)) {
            BankData data = BankData.getGson().fromJson(reader, CharacterBankData.class);
            if (data == null || data.getBankPages() == null) {
                return results;
            }
            ensureIngredientPouchSnapshot(data);
            if (isInvalidCharacterBank(characterId, data)) {
                return results;
            }
            String nickname = data.getCharacterNickname();
            int level = data.getCharacterLevel();
            if (data.isIronmanCharacter()) {
                SearchResult pouchResult = searchIngredientPouch(characterId, nickname, level, data, null, true);
                if (pouchResult != null) results.add(pouchResult);
                return results;
            }

            int pageCount = Math.min(Math.max(data.getLastPage(), data.getBankPages().size()), CHARACTER_BANK_MAX_PAGES);
            for (int pageNum = 0; pageNum < pageCount; pageNum++) {
                List<ItemStack> pageItems = data.getBankPages().get(pageNum);
                if (pageItems == null) pageItems = Collections.emptyList();
                results.add(new SearchResult(characterId, nickname, level, pageNum, pageItems, pageItems));
            }
            if (!characterId.equals(currentCharacterId) && hasSavedPlayerInventory(data)) {
                results.add(new SearchResult(
                        characterId,
                        nickname,
                        level,
                        -1,
                        data.getPlayerInventory(),
                        data.getPlayerInventory(),
                        data.getPlayerArmor(),
                        SearchResult.Type.PLAYER_INVENTORY
                ));
            }
            SearchResult pouchResult = searchIngredientPouch(characterId, nickname, level, data, null, true);
            if (pouchResult != null) results.add(pouchResult);
        } catch (Exception exception) {
            WynnExtras.LOGGER.warn("Could not load character bank pages from {}", file, exception);
        }

        return results;
    }

    private static SearchResult searchPlayerInventory(String characterId, String nickname, int level, BankData data, SearchQueryParser.ParsedQuery query) {
        if (!hasSavedPlayerInventory(data)) return null;

        List<ItemStack> matchingItems = new ArrayList<>();
        for (ItemStack stack : data.getPlayerInventory()) {
            if (matchesStack(stack, query)) matchingItems.add(stack);
        }
        for (ItemStack stack : data.getPlayerArmor()) {
            if (matchesStack(stack, query)) matchingItems.add(stack);
        }

        if (matchingItems.isEmpty()) return null;
        return new SearchResult(
                characterId,
                nickname,
                level,
                -1,
                matchingItems,
                data.getPlayerInventory(),
                data.getPlayerArmor(),
                SearchResult.Type.PLAYER_INVENTORY
        );
    }

    private static SearchResult searchIngredientPouch(String characterId, String nickname, int level, BankData data,
                                                      SearchQueryParser.ParsedQuery query, boolean allPages) {
        if (!data.hasIngredientPouchSnapshot()) return null;

        List<ItemStack> contents = data.getIngredientPouch();
        if (!allPages) {
            List<ItemStack> matchingItems = contents.stream()
                    .filter(stack -> matchesStack(stack, query))
                    .toList();
            if (matchingItems.isEmpty()) return null;
        }
        return new SearchResult(
                characterId,
                nickname,
                level,
                -1,
                contents,
                contents,
                Collections.emptyList(),
                SearchResult.Type.INGREDIENT_POUCH
        );
    }

    private static void ensureIngredientPouchSnapshot(BankData data) {
        if (data.hasIngredientPouchSnapshot()) return;
        if (!(data instanceof CharacterBankData characterData)) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.isOnThread()) {
            characterData.updateIngredientPouchSnapshot(data.getPlayerInventory());
            return;
        }

        CompletableFuture<Void> reconstruction = new CompletableFuture<>();
        client.execute(() -> {
            try {
                characterData.updateIngredientPouchSnapshot(data.getPlayerInventory());
                reconstruction.complete(null);
            } catch (RuntimeException exception) {
                reconstruction.completeExceptionally(exception);
            }
        });
        reconstruction.join();
    }

    private static boolean matchesStack(ItemStack stack, SearchQueryParser.ParsedQuery query) {
        if (stack == null || stack.isEmpty()) return false;
        WynnItemData itemModel = WynnItemParser.parse(stack).orElse(null);
        return SearchQueryParser.matches(stack, itemModel, query);
    }

    private static boolean hasSavedPlayerInventory(BankData data) {
        return hasAnyItem(data.getPlayerInventory()) || hasAnyItem(data.getPlayerArmor());
    }

    private static boolean hasAnyItem(List<ItemStack> items) {
        if (items == null) return false;
        for (ItemStack stack : items) {
            if (stack != null && !stack.isEmpty()) return true;
        }
        return false;
    }

    private static boolean isCharacterBankFile(Path path) {
        String fileName = path.getFileName().toString();
        return fileName.startsWith(CHARACTER_BANK_PREFIX) && fileName.endsWith(JSON_SUFFIX);
    }

    private static String getCharacterId(Path file) {
        String fileName = file.getFileName().toString();
        return fileName.substring(CHARACTER_BANK_PREFIX.length(), fileName.length() - JSON_SUFFIX.length());
    }

    private static boolean isInvalidCharacterBank(String characterId, BankData data) {
        return isNullClassName(characterId);
    }

    private static boolean isNullClassName(String value) {
        return value != null && value.trim().equalsIgnoreCase("null");
    }
}
