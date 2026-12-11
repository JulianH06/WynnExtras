package julianh06.wynnextras.features.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.core.command.Command;
import julianh06.wynnextras.event.DisconnectEvent;
import julianh06.wynnextras.event.TickEvent;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.WynncraftAuthManager;
import julianh06.wynnextras.wynncraft.state.CharacterState;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.CommandExecutionC2SPacket;
import net.minecraft.text.Text;
import net.neoforged.bus.api.SubscribeEvent;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
  * A /we sw command module enabling a quick world switch by player name instead of server name
 */
@WEModule
public class WorldSwitch {
    private static final String API_PLAYER_URL = "https://api.wynncraft.com/v3/player";

    private static final long FIND_TIMEOUT_MS = 5_000;

    private static final Pattern CLEAN_CODES = Pattern.compile("§(?:#[0-9a-fA-F]{8}|[0-9a-fk-orA-FK-OR])|[\\p{Co}\\x{F0000}-\\x{10FFFF}]");
    // "<name> is currently on server NAX"
    private static final Pattern FIND_ONLINE = Pattern.compile("^\\W*(\\w{1,16}) is currently on server ([A-Z]{2,3}\\d{1,3})\\b");
    // "<name> is not currently online any Wynncraft servers...."
    private static final Pattern FIND_OFFLINE = Pattern.compile("^\\W*(\\w{1,16}) is not currently online\\b");
    private static final Pattern FIND_OFFLINE_WRAP = Pattern.compile("^\\W*(?:any\\s+)?(?:Wynncraft\\s+)?servers\\.*$");
    private static final long FIND_WRAP_WINDOW_MS = 1_000;
    // "You can't use this command right now!"
    private static final Pattern COMMAND_BLOCKED = Pattern.compile("(?i)^\\W*You can['\u2019]t use this command right now!?$");

    private static String findTarget;
    private static long findUntil;
    private static long findWrapUntil;

    private static final Command SWITCH_COMMAND = new Command(
            "switch", "", ctx -> {
                try {
                    switchTo(StringArgumentType.getString(ctx, "player"));
                } catch (IllegalArgumentException ignored) {
                    send("§7Usage: §f/we switch <player>");
                }
                return 1;
            }, null,
            List.of(ClientCommandManager.argument("player", StringArgumentType.word())),
            List.of("sw")
    );

    public WorldSwitch() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> overlay || !onGameMessage(message));
    }

    public static void switchTo(String player) {
        if (!MinecraftUtils.isOnWynncraft()) {
            send("§cNot a Wynncraft server.");
            return;
        }
        if (player.equalsIgnoreCase(selfName())) {
            send("§cThat's you!");
            return;
        }
        if (WynnExtrasConfig.INSTANCE.worldSwitchSource == WynnExtrasConfig.WorldSwitchSource.API) {
            findAPI(player);
        } else {
            findTarget = player;
            findUntil = System.currentTimeMillis() + FIND_TIMEOUT_MS;
            sendCommand("find " + player);
        }
    }

    private static void switchToWorld(String player, String world) {
        String current = CharacterState.world().orElse("");
        if (world.equalsIgnoreCase(current)) {
            send("§7You're already on §f" + world + " §7with §f" + player + "§7.");
            return;
        }
        send("§7Switching to §f" + world + " §7(" + player + ")...");
        MinecraftClient.getInstance().execute(() -> sendCommand("switch " + world));
    }

    private static void findAPI(String player) {
        HttpRequest request = WynncraftAuthManager.applyWynncraftAuth(HttpRequest.newBuilder()
                        .uri(URI.create(API_PLAYER_URL + "/" + URLEncoder.encode(player, StandardCharsets.UTF_8)))
                        .timeout(Duration.ofSeconds(8))
                        .GET())
                .build();

        WynncraftAuthManager.sendWynncraftRequest(request).whenComplete((response, error) -> {
            String world = null;
            String failure = null;
            String name = player;
            if (error != null || response == null) {
                failure = "§cWynncraft API unavailable.";
            } else if (response.statusCode() == 404) {
                failure = "§cPlayer doesn't exist";
            } else if (response.statusCode() == 300) {
                failure = "§cMore than one player matches §f" + player + "§c.";
            } else if (response.statusCode() != 200) {
                failure = "§cAPI Error: " + response.statusCode() + ".";
            } else {
                try {
                    JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                    name = stringOr(json.get("username"), player);
                    boolean online = json.has("online") && json.get("online").getAsBoolean();
                    world = stringOr(json.get("server"), null);
                    if (!online || world == null) {
                        failure = "§f" + name + " §cis offline.";
                        world = null;
                    }
                } catch (Exception e) {
                    failure = "§cAPI failure: " + e.toString();
                }
            }

            final String finalWorld = world;
            final String finalFailure = failure;
            final String finalName = name;

            MinecraftClient.getInstance().execute(() -> {

                if (finalWorld != null) {
                    switchToWorld(finalName, finalWorld);
                } else {
                    send(finalFailure);
                }
            });
        });
    }

    // Timeout
    @SubscribeEvent
    public void onTick(TickEvent event) {
        long now = System.currentTimeMillis();

        if (findTarget != null && now > findUntil) {
            send("§c/find command did not reply, try again or switch to API data source.");
            findTarget = null;
        }
    }

    @SubscribeEvent
    public void onDisconnect(DisconnectEvent event) {
        findTarget = null;
    }

    private static boolean onGameMessage(Text message) {
        if (message == null) {
            return false;
        }

        String text = CLEAN_CODES.matcher(message.getString()).replaceAll("");
        boolean anyConsumed = false;
        boolean allConsumed = true;

        for (String rawLine : text.split("\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }

            boolean consumed = commandFailureHandler(line) || findLineHandler(line);

            if (consumed) {
                anyConsumed = true;
            } else {
                allConsumed = false;
            }
        }
        return anyConsumed && allConsumed;
    }

    private static boolean commandFailureHandler(String line) {
        if (findTarget == null || !COMMAND_BLOCKED.matcher(line).matches()) {
            return false;
        }

        findTarget = null;
        send("§cCannot use command right now!");
        return true;
    }

    private static boolean findLineHandler(String line) {
        if (findWrapUntil != 0) {
            boolean wrap = System.currentTimeMillis() < findWrapUntil && !line.contains(" is ") && FIND_OFFLINE_WRAP.matcher(line).matches();
            findWrapUntil = 0;

            if (wrap) {
                return true;
            }
        }

        String target = findTarget;
        if (target == null) return false;

        Matcher online = FIND_ONLINE.matcher(line);
        if (online.find() && online.group(1).equalsIgnoreCase(target)) {
            findTarget = null;
            switchToWorld(online.group(1), online.group(2));
            return true;
        }

        Matcher offline = FIND_OFFLINE.matcher(line);
        if (offline.find() && offline.group(1).equalsIgnoreCase(target)) {
            findTarget = null;
            
            if (!line.toLowerCase(Locale.ROOT).contains("servers")) {
                findWrapUntil = System.currentTimeMillis() + FIND_WRAP_WINDOW_MS;
            }
            send("§f" + target + " §cis not online.");
            return true;
        }
        return false;
    }

    private static String stringOr(JsonElement element, String fallback) {
        if (element == null || element.isJsonNull()) {
            return fallback;
        } else {
            return element.getAsString();
        }
    }

    private static String selfName() {
        MinecraftClient client = MinecraftClient.getInstance();
        String name = client.player.getGameProfile().name();

        if (name == null) {
            return "";
        }

        return client.player.getGameProfile().name();
    }

    private static void sendCommand(String cmd) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayNetworkHandler net = client.getNetworkHandler();

        if (net == null) {
            return;
        } else {
            net.sendPacket(new CommandExecutionC2SPacket(cmd));
        }
    }

    private static void send(String message) {
        MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(message));
    }
}
