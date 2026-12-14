package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.compat.wynntils.WynntilsCompat;
import julianh06.wynnextras.core.WynnExtras;
import net.minecraft.util.Identifier;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

// Avoid copyright issues by not including the actual icon texture, but use the one from Wynntils if available
final class WynntilsHeadquartersIcon {
    record Icon(Identifier texture, int width, int height) {}

    private static final String TEXTURE_CLASS = "com.wynntils.utils.render.Texture";
    private static Optional<Icon> cached;

    private WynntilsHeadquartersIcon() {}

    static synchronized Optional<Icon> get() {
        if (cached == null) cached = resolve();

        return cached;
    }

    private static Optional<Icon> resolve() {
        if (!WynntilsCompat.isLoaded()) {
            return Optional.empty();
        }

        try {
            Class<?> texture = WynntilsCompat.requireClass(TEXTURE_CLASS);
            Field field = WynntilsCompat.requireField(texture, "GUILD_HEADQUARTERS", texture);
            Object hq = field.get(null);
            Method atlas = WynntilsCompat.requireMethod(texture, "atlas", Identifier.class);

            if (atlas.invoke(hq) != null) {
                throw new IllegalStateException("headquarters icon is an atlas sprite");
            }

            Identifier id = (Identifier) WynntilsCompat.requireMethod(texture, "identifier", Identifier.class).invoke(hq);
            int width = (int) WynntilsCompat.requireMethod(texture, "width", int.class).invoke(hq);
            int height = (int) WynntilsCompat.requireMethod(texture, "height", int.class).invoke(hq);

            if (id == null || width <= 0 || height <= 0) {
                return Optional.empty();
            }

            return Optional.of(new Icon(id, width, height));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            WynnExtras.LOGGER.warn("Wynntils not found or texture is not available");

            return Optional.empty();
        }
    }
}
