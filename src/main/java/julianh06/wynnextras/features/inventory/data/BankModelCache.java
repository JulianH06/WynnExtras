package julianh06.wynnextras.features.inventory.data;

import com.google.common.hash.Hashing;
import com.google.common.io.ByteStreams;
import com.google.gson.Gson;
import julianh06.wynnextras.core.WynnExtras;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import java.util.zip.ZipFile;

final class BankModelCache {
    static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "WynnExtras bank models");
        thread.setDaemon(true);
        return thread;
    });
    private static final Gson GSON = new Gson();
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("wynnextras/cache/bank-models");
    private record History(Set<String> downloads, List<Map<Float, String>> tables) {}
    private record Learned(Map<String, String> models) {}

    private BankModelCache() {}

    static Path learnedFile(Map<Float, String> active) {
        String key = Hashing.sha256().hashString(new TreeMap<>(active).toString(), StandardCharsets.UTF_8).toString();
        return DIRECTORY.resolve(key + ".json.gz");
    }

    static Map<String, String> learned(Path file) {
        Learned learned = read(file, Learned.class);
        return learned == null || learned.models == null ? Map.of() : learned.models;
    }

    static void saveLearned(Path file, Map<String, String> models) {
        write(file, new Learned(models));
    }

    // Only the potion dispatch carries Wynncraft's shifting equipment and consumable IDs.
    static List<Map<Float, String>> history(Path downloads, Map<Float, String> active) {
        Path file = DIRECTORY.resolve("history-v1.json.gz");
        History saved = read(file, History.class);
        Set<String> seen = new HashSet<>();
        List<Map<Float, String>> tables = new ArrayList<>();
        if (saved != null && saved.downloads != null && saved.tables != null) {
            seen.addAll(saved.downloads);
            for (var table : saved.tables) {
                if (table != null && !table.isEmpty()) tables.add(table);
            }
        }
        int previous = seen.size();
        if (Files.isDirectory(downloads)) {
            try (var files = Files.find(downloads, 2, (path, attrs) -> attrs.isRegularFile()
                    && path.getFileName().toString().matches("[a-f0-9]{40}"))) {
                files.forEach(path -> {
                    String hash = path.getFileName().toString();
                    if (seen.contains(hash)) return;
                    try (ZipFile zip = new ZipFile(path.toFile())) {
                        var entry = zip.getEntry("assets/minecraft/items/potion.json");
                        if (entry != null) {
                            try (var input = ByteStreams.limit(zip.getInputStream(entry), 8 * 1024 * 1024);
                                 var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                                var table = BankItemModels.parse(reader);
                                if (!table.isEmpty() && !tables.contains(table)) tables.add(table);
                            }
                        }
                        seen.add(hash);
                    } catch (IOException | RuntimeException e) {
                        WynnExtras.LOGGER.debug("Skipping unreadable pack {}", hash, e);
                    }
                });
            } catch (IOException | RuntimeException e) {
                WynnExtras.LOGGER.warn("Could not scan local bank item models", e);
            }
        }
        boolean newTable = !tables.contains(active);
        if (newTable) tables.add(active);
        if (newTable || seen.size() != previous) write(file, new History(seen, tables));
        return List.copyOf(tables);
    }

    private static <T> T read(Path file, Class<T> type) {
        if (!Files.isRegularFile(file)) return null;
        try (var input = Files.newInputStream(file);
             var reader = new InputStreamReader(new GZIPInputStream(input), StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        } catch (IOException | RuntimeException e) {
            WynnExtras.LOGGER.warn("Could not read bank model cache {}", file, e);
            return null;
        }
    }

    private static void write(Path file, Object data) {
        try {
            Files.createDirectories(DIRECTORY);
            Path temp = file.resolveSibling(file.getFileName() + ".tmp");
            try (var output = Files.newOutputStream(temp);
                 var writer = new OutputStreamWriter(new GZIPOutputStream(output), StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) {
            WynnExtras.LOGGER.warn("Could not write bank model cache {}", file, e);
        }
    }
}
