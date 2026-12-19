package julianh06.wynnextras.features.profileviewer;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.core.WynnExtras;
import com.mojang.brigadier.arguments.StringArgumentType;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.core.command.Command;
import julianh06.wynnextras.event.ClickEvent;
import julianh06.wynnextras.event.KeyInputEvent;
import julianh06.wynnextras.event.TickEvent;
import julianh06.wynnextras.features.profileviewer.data.PlayerData;
import julianh06.wynnextras.features.profileviewer.tabs.AspectsTabWidget;
import julianh06.wynnextras.utils.WynncraftApiHandler;
import julianh06.wynnextras.utils.WynncraftAuthManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.List;

@WEModule
public class PV {
    public static boolean inPV = false;
    static boolean commandsInitialized = false;

    private static Command pvCmd;
    private static Command pvCmdNoArgs;

    public static String currentPlayer = "";
    public static PlayerData currentPlayerData;
    private static int lookupGeneration;

    public static Boolean openedAspectPage;

    public static List<String> getApiKeyInfo() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || WynncraftAuthManager.hasApiKey()) return List.of();

        boolean ownProfile = currentPlayer.equalsIgnoreCase(client.player.getName().getString());
        if (WynncraftAuthManager.hasOAuthToken()) {
            if (ownProfile) return List.of();

            return List.of(
                    "A classic API key may unlock more of this player's stats.",
                    "Use \"/we apikey\" for more information."
            );
        }

        if (ownProfile) {
            return List.of(
                    "To access your private stats, authorize WynnExtras.",
                    "Use \"/we oauth\" or \"/we apikey\" for more information."
            );
        }

        return List.of(
                "Authorization may allow access if this player permits it.",
                "Use \"/we oauth\" or \"/we apikey\" for more information."
        );
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register((client) -> {
            if(commandsInitialized) return;

            pvCmd = new Command(
                    "pv",
                    "",
                    context -> {
                        String arg = StringArgumentType.getString(context, "player");
                        open(arg);
                        return 1;
                    },
                    null,
                    List.of(ClientCommands.argument("player", StringArgumentType.word()))
            );

            pvCmdNoArgs = new Command(
                    "pv",
                    "",
                    context -> {
                        open(MinecraftUtils.player().getName().getString());
                        return 1;
                    },
                    null,
                    null
            );
            commandsInitialized = true;
        });
    }

    @SubscribeEvent
    void onTick(TickEvent event) {
        if(PVScreen.dummy != null) {
            PVScreen.dummy.tickCount++;
        }
        if(inPV) {
            Minecraft.getInstance().schedule(() -> Minecraft.getInstance().gui.setScreen(new PVScreen(currentPlayer)));
            inPV = false;
        }
    }

    @SubscribeEvent
    void onInput(KeyInputEvent event) {
        if(event.getKey() != InputConstants.KEY_RETURN || event.getAction() != InputConstants.PRESS) return;
        // Only process Enter when the PV screen is actually open
        if (!(Minecraft.getInstance().gui.screen() instanceof PVScreen)) return;
        if(PVScreen.searchBar != null && PVScreen.searchBar.isFocused()) {
            open(PVScreen.searchBar.getInput());
        }
    }

    public static void open(String player) {
        currentPlayerData = null;
        currentPlayer = player;
        WynncraftApiHandler.fetchOfficialQuestCount();
        WynncraftApiHandler.fetchContentCompletionMax();

        Minecraft client = Minecraft.getInstance();
        int generation = ++lookupGeneration;
        WynncraftApiHandler.fetchPlayerData(player, true).whenCompleteAsync((playerData, error) -> {
            if (generation != lookupGeneration || currentPlayer.isEmpty()) return;
            if (error != null) {
                WynnExtras.LOGGER.error("Failed to load player profile for " + player, error);
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                        Component.nullToEmpty("§cCould not load the player profile. Please try again later.")));
                return;
            }
            currentPlayerData = playerData;
        }, client);

        client.schedule(() -> client.gui.setScreen(null));
        openedAspectPage = false;
        AspectsTabWidget.currentPlayerAspectData = null;
        AspectsTabWidget.fetchStatus = null;
        PVScreen.dummy = null;
        inPV = true;
    }

    @SubscribeEvent
    void onClick(ClickEvent event) {
        PVScreen.onClick();
    }
}