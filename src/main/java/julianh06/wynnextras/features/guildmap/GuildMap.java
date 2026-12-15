package julianh06.wynnextras.features.guildmap;

import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.lwjgl.glfw.GLFW;

public class GuildMap {
    private static boolean justpressed = false;

    static void suppressUntilReleased() {
        justpressed = true;
    }

    public static void register() {
        // Queued territory changes never outlive the connection they were made on
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> TerritorySession.reset("disconnected")));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            GuildProfile.tick(client);
            TerritorySession.tick(client);
            RouteIndex.tick(client.currentScreen instanceof GuildMapScreen);
            int key = WynnExtrasConfig.INSTANCE.guildMapKey;
            if (key == GLFW.GLFW_KEY_UNKNOWN) {
                justpressed = false;
                return;
            }

            boolean down = GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
            if (down && !justpressed && client.player != null && client.currentScreen == null) {
                client.setScreen(new GuildMapScreen());
            }
            
            justpressed = down;
        });
    }
}
