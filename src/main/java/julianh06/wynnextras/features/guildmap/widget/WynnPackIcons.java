package julianh06.wynnextras.features.guildmap.widget;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;


public final class WynnPackIcons {
    /** A yellow "!" in two 16 x 16 animation frames stacked vertically; the top one is used */
    public static final Identifier ALERT = Identifier.ofVanilla("textures/wynn/gui/layer/state/alert.png");
    public static final int ALERT_TEXTURE_HEIGHT = 32;

    public static final Identifier EXCLAIM = Identifier.ofVanilla("textures/wynn/gui/button/exclaim.png");

    /** Two circling arrows, 16 x 16 */
    public static final Identifier REFRESH = Identifier.ofVanilla("textures/wynn/gui/button/refresh.png");

    private WynnPackIcons() {}

    public static boolean available(Identifier texture) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client == null || client.getResourceManager() == null) {
            return false;
        }

        return client.getResourceManager().getResource(texture).isPresent();
    }
}
