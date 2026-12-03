package julianh06.wynnextras.features.buildplanner;

import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class WEBuilderRuntime {
    private WEBuilderRuntime() {}

    public static Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir()
                .resolve("wynnextras").resolve("buildplanner-merged");
    }

    public static Path cacheDirectory() {
        return FabricLoader.getInstance().getConfigDir()
                .resolve("wynnextras").resolve("webuilder-cache");
    }
}
