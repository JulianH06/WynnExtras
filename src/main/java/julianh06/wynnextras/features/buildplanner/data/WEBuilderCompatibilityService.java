package julianh06.wynnextras.features.buildplanner.data;

import com.google.gson.JsonArray;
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
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Keeps WEBuilder's compatibility metadata current without making the WynnExtras server mandatory. */
public final class WEBuilderCompatibilityService {
    private static final String FALLBACK_MANIFEST =
            "/assets/wynnextras/webuilder/fallback/compatibility-manifest.json";
    private static final URI MANIFEST_URI = URI.create(System.getProperty(
            "wynnextras.webuilder.manifest", "https://wynnextras.com/api/webuilder/compatibility"));
    private static final URI WYNNBUILDER_VERSIONS_URI = URI.create(
            "https://wynnbuilder.github.io/js/load_item.js");
    private static final Pattern VERSION_ARRAY = Pattern.compile(
            "wynn_version_names\\s*=\\s*(\\[[^;]+])", Pattern.DOTALL);
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
    private static volatile String dataBaseUrl = "https://wynnbuilder.github.io/data/";

    private WEBuilderCompatibilityService() {}

    public static synchronized void activateCached() {
        Path path = cachePath();
        if (Files.isRegularFile(path)) {
            try {
                install(parse(JsonParser.parseString(
                        Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject()));
                return;
            } catch (IOException | RuntimeException exception) {
                PlannerLog.LOGGER.warn("Ignoring invalid cached WEBuilder compatibility metadata {}.", path, exception);
            }
        }
        try (InputStream input = WEBuilderCompatibilityService.class.getResourceAsStream(FALLBACK_MANIFEST)) {
            if (input == null) throw new IllegalStateException("Bundled WEBuilder manifest is missing");
            install(parse(JsonParser.parseString(new String(
                    input.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject()));
        } catch (IOException | RuntimeException exception) {
            PlannerLog.LOGGER.error("Could not load bundled WEBuilder compatibility metadata.", exception);
        }
    }

    public static synchronized RefreshTarget refreshCache() {
        RefreshTarget active = new RefreshTarget(
                WynnBuilderVersions.latest(), dataBaseUrl, WynnBuilderVersions.all());
        if (WynnExtrasConfig.INSTANCE.doNotFetchWEBuilderData) return active;
        try {
            JsonObject manifest = fetchJson(MANIFEST_URI).getAsJsonObject();
            ParsedManifest parsed = parse(manifest);
            if (!writeCache(pendingCachePath(), manifest)) {
                throw new IllegalStateException("Could not stage WEBuilder compatibility metadata");
            }
            return parsed.target;
        } catch (RuntimeException serverException) {
            PlannerLog.LOGGER.warn("Could not refresh the WEBuilder compatibility manifest.", serverException);
            try {
                JsonObject fallback = fetchWynnBuilderVersions();
                ParsedManifest parsed = parse(fallback);
                if (!writeCache(pendingCachePath(), fallback)) {
                    throw new IllegalStateException("Could not stage WEBuilder compatibility metadata");
                }
                return parsed.target;
            } catch (RuntimeException directException) {
                PlannerLog.LOGGER.warn(
                        "Could not refresh WEBuilder versions directly; using last-known-good data.", directException);
                return active;
            }
        }
    }

    public static synchronized void publishRefresh(RefreshTarget target) {
        Path pending = pendingCachePath();
        if (!Files.isRegularFile(pending)) return;
        try {
            ParsedManifest parsed = parse(JsonParser.parseString(
                    Files.readString(pending, StandardCharsets.UTF_8)).getAsJsonObject());
            if (!parsed.target.equals(target)) return;
            move(pending, cachePath());
        } catch (IOException | RuntimeException exception) {
            PlannerLog.LOGGER.warn("Could not publish refreshed WEBuilder compatibility metadata.", exception);
        }
    }

    public static String dataBaseUrl() {
        return dataBaseUrl;
    }

    private static ParsedManifest parse(JsonObject manifest) {
        JsonObject builder = object(manifest, "wynnBuilder");
        JsonArray rawVersions = array(builder, "versions");
        if (rawVersions == null) rawVersions = array(manifest, "versions");
        if (rawVersions == null) throw new IllegalArgumentException("Manifest has no WynnBuilder versions");
        List<String> versions = new ArrayList<>();
        for (JsonElement element : rawVersions) {
            if (element.isJsonPrimitive()) {
                versions.add(element.getAsString());
            } else if (element.isJsonObject()) {
                JsonObject version = element.getAsJsonObject();
                JsonElement name = version.get("name");
                if (name == null) name = version.get("version");
                if (name != null && name.isJsonPrimitive()) versions.add(name.getAsString());
            }
        }
        if (!WynnBuilderVersions.isValid(versions)) {
            throw new IllegalArgumentException("Manifest changed existing WynnBuilder version indices");
        }
        String configuredBase = string(builder, "dataBaseUrl");
        if (configuredBase.isBlank()) configuredBase = string(manifest, "dataBaseUrl");
        if (!configuredBase.isBlank()) {
            URI parsed = URI.create(configuredBase);
            if (!"https".equalsIgnoreCase(parsed.getScheme())
                    || !"wynnbuilder.github.io".equalsIgnoreCase(parsed.getHost())) {
                throw new IllegalArgumentException("Unexpected WEBuilder data base URL");
            }
            configuredBase = configuredBase.endsWith("/") ? configuredBase : configuredBase + "/";
        }
        if (configuredBase.isBlank()) configuredBase = "https://wynnbuilder.github.io/data/";
        return new ParsedManifest(
                List.copyOf(versions), new RefreshTarget(versions.getLast(), configuredBase, versions));
    }

    private static void install(ParsedManifest manifest) {
        if (!WynnBuilderVersions.install(manifest.versions)) {
            throw new IllegalArgumentException("Manifest changed existing WynnBuilder version indices");
        }
        dataBaseUrl = manifest.target.dataBaseUrl;
    }

    private static JsonObject fetchWynnBuilderVersions() {
        String script = fetchText(WYNNBUILDER_VERSIONS_URI, "text/javascript");
        Matcher matcher = VERSION_ARRAY.matcher(script);
        if (!matcher.find()) throw new IllegalArgumentException("WynnBuilder version list was not found");
        JsonArray versions = JsonParser.parseString(matcher.group(1).replace('\'', '"')).getAsJsonArray();
        JsonObject builder = new JsonObject();
        builder.add("versions", versions);
        builder.addProperty("dataBaseUrl", "https://wynnbuilder.github.io/data/");
        JsonObject result = new JsonObject();
        result.addProperty("schemaVersion", 1);
        result.add("wynnBuilder", builder);
        return result;
    }

    private static JsonElement fetchJson(URI uri) {
        return JsonParser.parseString(fetchText(uri, "application/json"));
    }

    private static String fetchText(URI uri, String accept) {
        if (WynnExtrasConfig.INSTANCE.doNotFetchWEBuilderData) {
            throw new IllegalStateException("WEBuilder data fetching is disabled");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Accept", accept)
                    .header("User-Agent", "WynnExtras-WEBuilder")
                    .timeout(Duration.ofSeconds(30)).GET().build();
            HttpResponse<String> response = CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("HTTP " + response.statusCode() + " from " + uri);
            }
            if (response.body().length() > 2_000_000) throw new IOException("Response is too large");
            return response.body();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not fetch " + uri, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while fetching " + uri, exception);
        }
    }

    private static boolean writeCache(Path target, JsonObject manifest) {
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(temporary, manifest.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            PlannerLog.LOGGER.warn("Could not cache WEBuilder compatibility metadata {}.", target, exception);
            return false;
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ignored) {
            }
        }
    }

    private static Path cachePath() {
        try {
            return WEBuilderRuntime.cacheDirectory().resolve("compatibility-manifest.json");
        } catch (RuntimeException exception) {
            return Path.of(System.getProperty("java.io.tmpdir"), "wynnextras-webuilder-test-cache",
                    "compatibility-manifest.json");
        }
    }

    private static Path pendingCachePath() {
        Path active = cachePath();
        return active.resolveSibling(active.getFileName() + ".pending");
    }

    private static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static JsonObject object(JsonObject source, String key) {
        JsonElement value = source.get(key);
        return value != null && value.isJsonObject() ? value.getAsJsonObject() : source;
    }

    private static JsonArray array(JsonObject source, String key) {
        JsonElement value = source.get(key);
        return value != null && value.isJsonArray() ? value.getAsJsonArray() : null;
    }

    private static String string(JsonObject source, String key) {
        JsonElement value = source.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    public record RefreshTarget(String latestVersion, String dataBaseUrl, List<String> versions) {
        public RefreshTarget {
            versions = List.copyOf(versions);
        }

        public String versionAt(int index) {
            return index >= 0 && index < versions.size() ? versions.get(index) : null;
        }
    }
    private record ParsedManifest(List<String> versions, RefreshTarget target) {}
}
