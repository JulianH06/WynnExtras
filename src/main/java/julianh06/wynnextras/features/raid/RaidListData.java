package julianh06.wynnextras.features.raid;

import julianh06.wynnextras.core.WynnExtras;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import julianh06.wynnextras.utils.text.StyledText;
import julianh06.wynnextras.features.misc.StyledTextAdapter;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class RaidListData {
    public static RaidListData INSTANCE = new RaidListData();

    List<RaidData> raids = new ArrayList<>();

    public List<RaidData> getRaids() {
        return raids;
    }

    static GsonBuilder builder = new GsonBuilder()
            .registerTypeAdapter(StyledText.class, new StyledTextAdapter());

    static Gson gson = builder
            .registerTypeAdapter(RaidSnapshot.class, new RaidSnapshotAdapter())
            .setPrettyPrinting()
            .create();


    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("wynnextras/raidlist.json");

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                RaidListData loaded = gson.fromJson(reader, RaidListData.class);
                if (loaded != null) {
                    if (loaded.raids == null) loaded.raids = new ArrayList<>();
                    loaded.raids.removeIf(raid -> raid == null || raid.raidInfo == null
                            || raid.raidInfo.raidKind() == WERaidKind.UNKNOWN);
                    INSTANCE = loaded;
                } else {
                    WynnExtras.LOGGER.error("[WynnExtras] Deserialized data was null, keeping default INSTANCE.");
                }
            } catch (Exception e) {
                WynnExtras.LOGGER.error("[WynnExtras] Couldn't load raid list from {}, keeping default data.",
                        CONFIG_PATH, e);
            }
        }
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
            gson.toJson(INSTANCE, writer);
        } catch (IOException e) {
            WynnExtras.LOGGER.error("[WynnExtras] Couldn't write the raidlist file:");
            e.printStackTrace();
        }
    }
}
