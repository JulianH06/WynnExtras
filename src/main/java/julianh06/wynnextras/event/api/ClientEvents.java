package julianh06.wynnextras.event.api;


import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.event.DisconnectEvent;
import julianh06.wynnextras.event.TickEvent;
import julianh06.wynnextras.event.WorldChangeEvent;
import julianh06.wynnextras.config.StringListEditorScreen;
import julianh06.wynnextras.config.WynnExtrasConfigScreen;
import julianh06.wynnextras.features.raid.RaidListScreen;
import julianh06.wynnextras.utils.UI.WEScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import julianh06.wynnextras.utils.MinecraftUtils;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;


@WEModule
public class ClientEvents {
    private static int totalTicks = 0;

    public ClientEvents() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof WEScreen || screen instanceof WynnExtrasConfigScreen
                    || screen instanceof StringListEditorScreen || screen instanceof RaidListScreen) {
                client.textInputManager().startTextInput(screen);
            }
        });

        ClientTickEvents.START_LEVEL_TICK.register(world -> {
            if (!MinecraftUtils.localPlayerExists()) return;
            if (!MinecraftUtils.localWorldExists()) return;

            new TickEvent(nextTick()).post();
        });

        ClientPlayConnectionEvents.DISCONNECT.register(((handler, client) -> {
            new DisconnectEvent().post();
        }));

        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            new WorldChangeEvent().post();
        });
    }

    private static int nextTick() {
        totalTicks++;
        return totalTicks;
    }
}
