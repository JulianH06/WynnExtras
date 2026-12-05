package julianh06.wynnextras.features.buildplanner.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.buildplanner.WEBuilderRuntime;
import julianh06.wynnextras.features.buildplanner.PlannerLog;
import julianh06.wynnextras.wynncraft.codec.WynnBuilderVersions;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class WynnBuilderDataFiles {
    private static final long REFRESH_INTERVAL_MILLIS = Duration.ofMinutes(60).toMillis();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Map<Key, JsonElement> DATA = new ConcurrentHashMap<>();
    private static final Map<String, Long> REVISIONS = new ConcurrentHashMap<>();
    private static final Set<String> STAGED_UPDATES = ConcurrentHashMap.newKeySet();
    private static volatile long lastRefreshMillis;

    private WynnBuilderDataFiles() {}

    public static JsonElement read(File file) {
        return read(WynnBuilderVersions.latest(), file);
    }

    public static JsonElement read(String version, File file) {
        Key key = new Key(requireVersion(version), file);
        JsonElement loaded = DATA.get(key);
        if (loaded != null) return loaded.deepCopy();
        synchronized (DATA) {
            loaded = DATA.get(key);
            if (loaded == null) {
                loaded = load(key);
                DATA.put(key, loaded);
            }
        }
        return loaded.deepCopy();
    }

    public static JsonElement readCached(File file) {
        return readCached(WynnBuilderVersions.latest(), file);
    }

    public static JsonElement readCached(String version, File file) {
        Key key = new Key(requireVersion(version), file);
        JsonElement loaded = DATA.get(key);
        if (loaded != null) return loaded.deepCopy();
        synchronized (DATA) {
            loaded = DATA.get(key);
            if (loaded == null) {
                Path path = path(key);
                if (!Files.isRegularFile(path)) return null;
                try {
                    loaded = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
                    DATA.put(key, loaded);
                } catch (IOException | RuntimeException exception) {
                    PlannerLog.LOGGER.warn("Ignoring invalid cached WynnBuilder data {}.", path, exception);
                    return null;
                }
            }
        }
        return loaded.deepCopy();
    }

    public static synchronized boolean refreshAll() {
        if (WynnExtrasConfig.INSTANCE.doNotFetchWEBuilderData) return false;
        long now = System.currentTimeMillis();
        if (now - lastRefreshMillis < REFRESH_INTERVAL_MILLIS) return false;
        lastRefreshMillis = now;
        WEBuilderCompatibilityService.RefreshTarget target = WEBuilderCompatibilityService.refreshCache();
        RefreshResult result = refresh(target.latestVersion(), target.dataBaseUrl());
        if (result.allAvailable) {
            WEBuilderCompatibilityService.publishRefresh(target);
        }
        return result.allAvailable && result.changed;
    }

    public static synchronized boolean refreshCompatibilityAndActivate(int requiredVersionIndex) {
        if (WynnExtrasConfig.INSTANCE.doNotFetchWEBuilderData) return false;
        WEBuilderCompatibilityService.RefreshTarget target = WEBuilderCompatibilityService.refreshCache();
        String requiredVersion = target.versionAt(requiredVersionIndex);
        if (requiredVersion == null) return false;

        boolean changed = false;
        Set<String> versions = new LinkedHashSet<>();
        versions.add(requiredVersion);
        versions.add(target.latestVersion());
        for (String version : versions) {
            RefreshResult result = refresh(version, target.dataBaseUrl());
            if (!result.allAvailable) return false;
            changed |= result.changed;
        }

        WEBuilderCompatibilityService.publishRefresh(target);
        WEBuilderCompatibilityService.activateCached();
        if (!requiredVersion.equals(WynnBuilderVersions.byIndex(requiredVersionIndex))) return false;
        activateCachedUpdates();
        return changed;
    }

    public static synchronized void refresh(String version) {
        refresh(version, WEBuilderCompatibilityService.dataBaseUrl());
    }

    private static RefreshResult refresh(String version, String dataBaseUrl) {
        String validatedVersion = requireVersion(version);
        boolean changedAny = false;
        Path staging = null;
        File currentFile = null;
        try {
            staging = createStagingDirectory(validatedVersion);
            for (File file : File.values()) {
                currentFile = file;
                Key key = new Key(validatedVersion, file);
                FetchResult result = fetch(key, dataBaseUrl, true);
                if (!write(staging.resolve(file.fileName), result.data)) {
                    return new RefreshResult(false, false);
                }
                Metadata metadata = result.metadata == null ? readMetadata(key) : result.metadata;
                if (!metadata.equals(Metadata.EMPTY)
                        && !writeMetadata(staging.resolve(file.fileName + ".headers.json"), metadata)) {
                    return new RefreshResult(false, false);
                }
                changedAny |= result.changed;
            }
            if (!commitSnapshot(validatedVersion, staging)) return new RefreshResult(false, false);
            staging = null;
        } catch (IOException | RuntimeException exception) {
            String name = currentFile == null ? "snapshot" : currentFile.fileName;
            PlannerLog.LOGGER.warn("Could not refresh WynnBuilder {} data for {}; cached data remains available.",
                    name, validatedVersion, exception);
            return new RefreshResult(false, false);
        } finally {
            if (staging != null) deleteQuietly(staging);
        }
        if (changedAny) STAGED_UPDATES.add(validatedVersion);
        return new RefreshResult(true, changedAny);
    }

    public static synchronized void activateCachedUpdates() {
        if (STAGED_UPDATES.isEmpty()) return;
        for (String version : Set.copyOf(STAGED_UPDATES)) {
            DATA.keySet().removeIf(key -> key.version.equals(version));
            REVISIONS.merge(version, 1L, Long::sum);
            STAGED_UPDATES.remove(version);
        }
    }

    public static long revision(String version) {
        return REVISIONS.getOrDefault(requireVersion(version), 0L);
    }

    private static JsonElement load(Key key) {
        Path path = path(key);
        if (Files.isRegularFile(path)) {
            try {
                return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException exception) {
                PlannerLog.LOGGER.warn("Ignoring invalid cached WynnBuilder data {}.", path, exception);
            }
        }
        JsonElement bundled = readBundled(key);
        if (bundled != null) return bundled;
        FetchResult fetched = fetch(key, WEBuilderCompatibilityService.dataBaseUrl(), false);
        if (write(path(key), fetched.data) && fetched.metadata != null) {
            writeMetadata(metadataPath(key), fetched.metadata);
        }
        return fetched.data;
    }

    private static FetchResult fetch(Key key, String dataBaseUrl, boolean conditional) {
        if (WynnExtrasConfig.INSTANCE.doNotFetchWEBuilderData) {
            throw new IllegalStateException("WEBuilder data fetching is disabled and no cache exists");
        }
        URI uri = URI.create(dataBaseUrl
                + key.version + "/" + key.file.fileName);
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(uri)
                    .header("Accept", "application/json")
                    .header("User-Agent", "WynnExtras-WEBuilder")
                    .timeout(Duration.ofSeconds(90)).GET();
            Metadata metadata = conditional ? readMetadata(key) : Metadata.EMPTY;
            if (!metadata.etag.isBlank()) request.header("If-None-Match", metadata.etag);
            if (!metadata.lastModified.isBlank()) request.header("If-Modified-Since", metadata.lastModified);
            HttpResponse<String> response = CLIENT.send(
                    request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 304) {
                JsonElement cached = readCached(key.version, key.file);
                if (cached == null) return fetch(key, dataBaseUrl, false);
                return new FetchResult(cached, false, null);
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("HTTP " + response.statusCode());
            }
            if (response.body().length() > 32_000_000) throw new IOException("Response is too large");
            JsonElement parsed = JsonParser.parseString(response.body());
            JsonElement current = DATA.get(key);
            if (current == null) current = readCached(key.version, key.file);
            if (current == null) current = readBundled(key);
            Metadata refreshedMetadata = new Metadata(
                    response.headers().firstValue("ETag").orElse(""),
                    response.headers().firstValue("Last-Modified").orElse(""));
            return new FetchResult(parsed, current == null || !current.equals(parsed), refreshedMetadata);
        } catch (IOException exception) {
            throw new IllegalStateException("WynnBuilder " + key.file.fileName
                    + " for " + key.version + " is unavailable and no cache exists", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while loading WynnBuilder " + key.file.fileName, exception);
        }
    }

    private static boolean write(Path target, JsonElement json) {
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(temporary, json.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            PlannerLog.LOGGER.warn("Could not cache WynnBuilder data {}.", target, exception);
            return false;
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
            }
        }
    }

    private static Metadata readMetadata(Key key) {
        Path path = metadataPath(key);
        if (!Files.isRegularFile(path)) return Metadata.EMPTY;
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) return Metadata.EMPTY;
            return new Metadata(string(parsed, "etag"), string(parsed, "lastModified"));
        } catch (IOException | RuntimeException exception) {
            return Metadata.EMPTY;
        }
    }

    private static boolean writeMetadata(Path target, Metadata metadata) {
        JsonObject value = new JsonObject();
        value.addProperty("etag", metadata.etag);
        value.addProperty("lastModified", metadata.lastModified);
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(temporary, value.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            PlannerLog.LOGGER.debug("Could not cache WynnBuilder response metadata {}.", target, exception);
            return false;
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
            }
        }
    }

    private static String string(JsonElement source, String key) {
        JsonElement value = source.getAsJsonObject().get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static Path path(Key key) {
        return versionDirectory(key.version).resolve(key.file.fileName);
    }

    private static Path dataRoot() {
        Path base;
        try {
            base = WEBuilderRuntime.cacheDirectory();
        } catch (RuntimeException exception) {
            base = Path.of(System.getProperty("java.io.tmpdir"), "wynnextras-webuilder-test-cache");
        }
        return base.resolve("wynnbuilder-data");
    }

    private static Path versionDirectory(String version) {
        Path active = dataRoot().resolve(version);
        Path backup = active.resolveSibling(active.getFileName() + ".backup");
        if (!Files.exists(active) && Files.isDirectory(backup)) {
            synchronized (DATA) {
                if (!Files.exists(active) && Files.isDirectory(backup)) {
                    try {
                        move(backup, active);
                    } catch (IOException exception) {
                        PlannerLog.LOGGER.warn("Could not recover cached WynnBuilder data {}.", backup, exception);
                    }
                }
            }
        }
        return active;
    }

    private static Path metadataPath(Key key) {
        Path data = path(key);
        return data.resolveSibling(data.getFileName() + ".headers.json");
    }

    private static Path createStagingDirectory(String version) throws IOException {
        Path root = dataRoot();
        Files.createDirectories(root);
        return Files.createTempDirectory(root, version + ".pending-");
    }

    private static boolean commitSnapshot(String version, Path staging) {
        Path active = dataRoot().resolve(version);
        Path backup = active.resolveSibling(active.getFileName() + ".backup");
        synchronized (DATA) {
            try {
                if (!Files.exists(active) && Files.isDirectory(backup)) move(backup, active);
                if (Files.exists(active) && Files.exists(backup)) deleteDirectory(backup);
                if (Files.exists(active)) move(active, backup);
                try {
                    move(staging, active);
                } catch (IOException exception) {
                    if (Files.exists(backup) && !Files.exists(active)) {
                        try {
                            move(backup, active);
                        } catch (IOException restoreException) {
                            exception.addSuppressed(restoreException);
                        }
                    }
                    throw exception;
                }
            } catch (IOException exception) {
                PlannerLog.LOGGER.warn("Could not publish refreshed WynnBuilder data for {}.", version, exception);
                return false;
            }
            deleteQuietly(backup);
            return true;
        }
    }

    private static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target);
        }
    }

    private static void deleteQuietly(Path directory) {
        try {
            deleteDirectory(directory);
        } catch (IOException exception) {
            PlannerLog.LOGGER.debug("Could not remove temporary WynnBuilder data {}.", directory, exception);
        }
    }

    private static void deleteDirectory(Path directory) throws IOException {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }

    private static JsonElement readBundled(Key key) {
        String fallbackPath = "/assets/wynnextras/webuilder/fallback/wynnbuilder-data/"
                + key.version + "/" + key.file.fileName;
        try (InputStream input = WynnBuilderDataFiles.class.getResourceAsStream(fallbackPath)) {
            return input == null ? null : JsonParser.parseString(
                    new String(input.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException exception) {
            PlannerLog.LOGGER.warn("Ignoring invalid bundled WynnBuilder data {}.", fallbackPath, exception);
            return null;
        }
    }

    private static String requireVersion(String version) {
        if (version == null || !version.matches("[0-9]+(?:\\.[0-9]+){3}")) {
            throw new IllegalArgumentException("Invalid WynnBuilder data version");
        }
        return version;
    }

    private record Key(String version, File file) {}
    private record FetchResult(JsonElement data, boolean changed, Metadata metadata) {}
    private record RefreshResult(boolean allAvailable, boolean changed) {}
    private record Metadata(String etag, String lastModified) {
        private static final Metadata EMPTY = new Metadata("", "");
    }

    public enum File {
        ITEMS("items.json"),
        ASPECTS("aspects.json"),
        ABILITY_TREE("atree.json"),
        MAJOR_IDS("majid.json"),
        INGREDIENTS("ingreds.json"),
        RECIPES("recipes.json"),
        TOMES("tomes.json"),
        ENCODING_CONSTANTS("encoding_consts.json");

        private final String fileName;

        File(String fileName) {
            this.fileName = fileName;
        }
    }
}
