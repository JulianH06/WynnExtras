package julianh06.wynnextras.features.guildmap.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Port of SlateEco's MapTiles: downloads Wynntils' map imagery once (cached on disk), derives the
 * edge-detected variant on demand, and registers the results as textures on the client thread
 */
public final class MapTiles {
    public static final MapTiles INSTANCE = new MapTiles();

    public enum Style {
        NORMAL, EDGE;

        public static Style of(String setting) {
            if ("Edge detection".equalsIgnoreCase(setting)) {
                return EDGE;
            }

            return NORMAL;
        }
    }

    public record Tile(String name, Identifier texture, int x, int z, int width, int height) {}

    private record Raw(String md5, String name, int x1, int z1, byte[] png) {}

    private record Ready(Raw source, Style style, NativeImage image) {}

    private static final Logger LOGGER = LoggerFactory.getLogger("WynnExtras/GuildMap");
    private static final String INDEX_URL = "https://cdn.wynntils.com/static/Reference/maps.json";
    private static final String TILE_BASE = "https://cdn.wynntils.com/static/";
    private static final String EDGE_CACHE_TAG = "edge3";

    private final ExecutorService workers = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "WynnExtras guild map tiles");
        t.setDaemon(true);

        return t;
    });
    private final Object gate = new Object();
    private final List<Raw> raw = new ArrayList<>();
    private final Set<String> requested = new HashSet<>();
    private final Set<Style> wanted = EnumSet.noneOf(Style.class);
    private final ConcurrentLinkedQueue<Ready> ready = new ConcurrentLinkedQueue<>();
    private final Map<String, Map<Style, Tile>> tiles = new LinkedHashMap<>();
    private final AtomicBoolean started = new AtomicBoolean();
    private volatile String status = "";
    private int version;

    private MapTiles() {}

    public int version() {
        return version;
    }

    public String status() {
        return status;
    }

    private static Path cacheDirectory() {
        return FabricLoader.getInstance().getConfigDir().resolve("wynnextras").resolve("guildmap").resolve("maps");
    }

    public void begin() {
        if (started.compareAndSet(false, true)) {
            workers.execute(this::download);
        }
    }

    /** Asks for the given variant; tiles of the other variant keep showing until it is ready */
    public void want(Style style) {
        synchronized (gate) {
            wanted.add(style);
        }

        schedule();
    }

    private void schedule() {
        List<Map.Entry<Raw, Style>> work = new ArrayList<>();

        synchronized (gate) {
            for (Raw r : raw) {
                for (Style s : wanted) {
                    if (requested.add(r.md5 + "/" + s)) {
                        work.add(Map.entry(r, s));
                    }
                }
            }
        }

        for (var entry : work) {
            workers.execute(() -> produce(entry.getKey(), entry.getValue()));
        }
    }

    private void produce(Raw source, Style style) {
        try {
            if (style == Style.NORMAL) {
                ready.add(new Ready(source, style, NativeImage.read(source.png)));

                return;
            }

            Path file = cacheDirectory().resolve(source.md5 + "." + EDGE_CACHE_TAG + ".png");

            if (Files.exists(file)) {
                ready.add(new Ready(source, style, NativeImage.read(Files.readAllBytes(file))));

                return;
            }

            NativeImage image = NativeImage.read(source.png);
            EdgeFilter.apply(image);

            try {
                image.writeTo(file);
            } catch (IOException e) {
                LOGGER.warn("Could not cache edge map tile {}", source.name, e);
            }

            ready.add(new Ready(source, style, image));
        } catch (IOException | RuntimeException e) {
            status = "Could not process " + source.name + ": " + e.getMessage();
        }
    }

    private void download() {
        try {
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build();
            Path dir = cacheDirectory();
            Files.createDirectories(dir);
            Path index = dir.resolve("maps.json");
            String json;

            try {
                json = get(http, INDEX_URL, HttpResponse.BodyHandlers.ofString());
                Files.writeString(index, json);
            } catch (IOException e) {
                if (!Files.exists(index)) {
                    throw e;
                }

                json = Files.readString(index);
            }

            JsonArray parts = JsonParser.parseString(json).getAsJsonArray();

            for (JsonElement element : parts) {
                JsonObject part = element.getAsJsonObject();
                String md5 = part.get("md5").getAsString();
                Path file = dir.resolve(md5 + ".png");
                byte[] png;

                if (Files.exists(file)) {
                    png = Files.readAllBytes(file);
                } else {
                    png = get(http, TILE_BASE + part.get("path").getAsString(), HttpResponse.BodyHandlers.ofByteArray());
                    Files.write(file, png);
                }

                String name = md5;

                if (part.has("name")) {
                    name = part.get("name").getAsString();
                }

                synchronized (gate) {
                    raw.add(new Raw(md5, name, part.get("x1").getAsInt(), part.get("z1").getAsInt(), png));
                }

                schedule();
            }

            status = "";
        } catch (IOException | RuntimeException e) {
            status = "Map imagery unavailable: " + e.getMessage();
            started.set(false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            started.set(false);
        }
    }

    private static <T> T get(HttpClient http, String url, HttpResponse.BodyHandler<T> handler)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build();
        HttpResponse<T> response = http.send(request, handler);

        if (response.statusCode() / 100 != 2) {
            throw new IOException("HTTP " + response.statusCode() + " for " + url);
        }

        return response.body();
    }

    /** Client thread only: uploads at most {@code budget} prepared images. Returns true if tiles were added */
    public boolean register(MinecraftClient client, int budget) {
        boolean added = false;
        Ready next;

        while (budget-- > 0 && (next = ready.poll()) != null) {
            try {
                String path = "guildmap/" + next.source.md5;

                if (next.style == Style.EDGE) {
                    path += "_edge";
                }

                Identifier id = Identifier.of("wynnextras", path);
                String label = "wynnextras " + next.source.name;
                client.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> label, next.image));
                tiles.computeIfAbsent(next.source.md5, k -> new EnumMap<>(Style.class)).put(next.style,
                        new Tile(next.source.name, id, next.source.x1, next.source.z1,
                                next.image.getWidth(), next.image.getHeight()));
                added = true;
            } catch (RuntimeException e) {
                status = "Could not load " + next.source.name + ": " + e.getMessage();
            }
        }

        if (added) {
            version++;
        }

        return added;
    }

    /** One tile per map part: the requested variant when ready, otherwise the normal one */
    public List<Tile> tiles(Style style) {
        List<Tile> result = new ArrayList<>();

        for (Map<Style, Tile> variants : tiles.values()) {
            Tile tile = variants.getOrDefault(style, variants.get(Style.NORMAL));

            if (tile != null) {
                result.add(tile);
            }
        }

        return result;
    }
}
