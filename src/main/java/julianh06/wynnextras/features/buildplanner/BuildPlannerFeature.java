package julianh06.wynnextras.features.buildplanner;

import com.mojang.brigadier.arguments.StringArgumentType;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.command.Command;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.event.ChatEvent;
import julianh06.wynnextras.features.buildplanner.config.ToolWorkspaceManager;
import julianh06.wynnextras.features.buildplanner.data.CraftedItemCodec;
import julianh06.wynnextras.features.buildplanner.data.ItemDatabase;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderLinkImporter;
import julianh06.wynnextras.features.buildplanner.data.WEBuilderCompatibilityService;
import julianh06.wynnextras.wynncraft.state.CharacterClass;
import julianh06.wynnextras.features.buildplanner.data.AbilityTreeDatabase;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderItemIndex;
import julianh06.wynnextras.features.buildplanner.data.WynnBuilderDataFiles;
import julianh06.wynnextras.features.buildplanner.gui.WorkspaceTabs;
import julianh06.wynnextras.utils.MinecraftUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;

@WEModule
public final class BuildPlannerFeature {
    private static final String CHAT_LINK_TOKEN_PREFIX = "chatlink-";
    private static final int CHAT_LINK_LIMIT = 100;
    private static final Pattern WYNNBUILDER_LINK_PREFIX = Pattern.compile(
            "https?://(?:www\\.)?wynnbuilder\\.github\\.io/builder/(?:\\?[^\\s#]*)?#");
    private static final Map<String, String> CHAT_LINKS = new LinkedHashMap<>();
    private static long nextChatLinkToken;
    private static final AtomicBoolean FETCH_PENDING = new AtomicBoolean();
    private static volatile CompletableFuture<Void> initialItemLoad = CompletableFuture.completedFuture(null);
    private static volatile CompletableFuture<Void> databaseLoad = CompletableFuture.completedFuture(null);
    private static volatile CompletableFuture<Void> workspaceLoad;
    private static final ExecutorService DATABASE_EXECUTOR = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "WynnExtras-PlannerItems");
        thread.setDaemon(true);
        return thread;
    });
    private static final ScheduledExecutorService REFRESH_EXECUTOR = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "WynnExtras-WEBuilderRefresh");
        thread.setDaemon(true);
        return thread;
    });

    private static final Command BUILDER_COMMAND = new Command(
            "builder", "", context -> {
                String argument;
                try {
                    argument = StringArgumentType.getString(context, "link");
                } catch (IllegalArgumentException ignored) {
                    return openAfterChat(() -> open(null, ToolWorkspaceManager.Type.BUILDER));
                }
                if (argument.equals("toggle")) {
                    WynnExtrasConfig.INSTANCE.wynnBuilderChatSuggestion = false;
                    WynnExtrasConfig.save();
                    MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                            "§cWEBuilder link suggestions disabled. You can re-enable them in the WynnExtras config."));
                    return 1;
                }
                String hash = argument.startsWith(CHAT_LINK_TOKEN_PREFIX)
                        ? getChatLink(argument) : argument;
                if (hash == null) return 0;
                return openAfterChat(() -> openWynnBuilderLink(hash));
            },
            null,
            List.of(ClientCommands.argument("link", StringArgumentType.string())));
    private static final Command CRAFTER_COMMAND = command("crafter", ToolWorkspaceManager.Type.CRAFTER);
    private static final Command ATLAS_COMMAND = command("atlas", ToolWorkspaceManager.Type.ATLAS);

    public BuildPlannerFeature() {
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            WEBuilderCompatibilityService.activateCached();
            initialItemLoad = CompletableFuture.runAsync(ItemDatabase.getInstance()::fetchAll, DATABASE_EXECUTOR);
            prepareWorkspaceData();
            loadPlannerData(false);
            REFRESH_EXECUTOR.scheduleWithFixedDelay(
                    () -> loadPlannerData(false), 60, 60, TimeUnit.MINUTES);
        });
    }

    @SubscribeEvent
    public void suggestWynnBuilderImport(ChatEvent event) {
        if (!WynnExtrasConfig.INSTANCE.wynnBuilderChatSuggestion) return;

        String hash = findWynnBuilderHash(event.message.getString());
        if (hash == null) return;

        String token = rememberChatLink(hash);
        Minecraft.getInstance().schedule(() -> MinecraftUtils.sendMessageToClient(
                WynnExtras.addWynnExtrasPrefix(Component.literal(""))
                        .append(Component.literal("§e§n[Open build in WEBuilder]").setStyle(Style.EMPTY
                                .withClickEvent(new ClickEvent.RunCommand("/we builder " + token))))
                        .append(Component.literal("  "))
                        .append(Component.literal("§c§n[Disable]").setStyle(Style.EMPTY
                                .withClickEvent(new ClickEvent.RunCommand("/we builder toggle"))))));
    }

    static String findWynnBuilderHash(String message) {
        Matcher matcher = WYNNBUILDER_LINK_PREFIX.matcher(message);
        if (!matcher.find()) return null;

        StringBuilder hash = new StringBuilder();
        boolean continuation = false;
        for (int offset = matcher.end(); offset < message.length();) {
            int codePoint = message.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (isWynnBuilderHashCharacter(codePoint)) {
                hash.appendCodePoint(codePoint);
                continuation = false;
            } else if (codePoint == '\\' && offset < message.length()
                    && message.charAt(offset) == 'n') {
                offset++;
                continuation = true;
            } else if (codePoint == '\n' || codePoint == '\r') {
                continuation = true;
            } else if (continuation && (Character.isWhitespace(codePoint)
                    || codePoint > Character.MAX_VALUE
                    || Character.getType(codePoint) == Character.PRIVATE_USE
                    || Character.getType(codePoint) == Character.FORMAT)) {
                continue;
            } else {
                break;
            }
        }
        if (hash.isEmpty()) return null;
        return matcher.group().indexOf('?') >= 0 ? matcher.group() + hash : hash.toString();
    }

    private static boolean isWynnBuilderHashCharacter(int codePoint) {
        return codePoint >= '0' && codePoint <= '9'
                || codePoint >= 'A' && codePoint <= 'Z'
                || codePoint >= 'a' && codePoint <= 'z'
                || codePoint == '+' || codePoint == '-';
    }

    private static synchronized String rememberChatLink(String hash) {
        String token = CHAT_LINK_TOKEN_PREFIX + ++nextChatLinkToken;
        CHAT_LINKS.put(token, hash);
        if (CHAT_LINKS.size() > CHAT_LINK_LIMIT) {
            CHAT_LINKS.remove(CHAT_LINKS.keySet().iterator().next());
        }
        return token;
    }

    private static synchronized String getChatLink(String token) {
        return CHAT_LINKS.get(token);
    }

    private static int openAfterChat(Runnable action) {
        Minecraft.getInstance().schedule(action);
        return 1;
    }

    private static Command command(String name, ToolWorkspaceManager.Type type) {
        return new Command(name, context -> openAfterChat(() -> open(null, type)));
    }

    public static void open(Screen parent) {
        loadPlannerData(true);
        openWhenWorkspaceReady(() -> Minecraft.getInstance().gui.setScreen(WorkspaceTabs.open(parent)));
    }

    public static void open(Screen parent, ToolWorkspaceManager.Type type) {
        loadPlannerData(true);
        openWhenWorkspaceReady(() -> Minecraft.getInstance().gui.setScreen(WorkspaceTabs.open(parent, type)));
    }

    private static void openWynnBuilderLink(String link) {
        CompletableFuture.allOf(loadPlannerData(true), prepareWorkspaceData())
                .thenApplyAsync(ignored -> WynnBuilderLinkImporter.importLink(link), DATABASE_EXECUTOR)
                .whenComplete((imported, error) -> Minecraft.getInstance().schedule(() -> {
                    if (error != null) {
                        Throwable cause = error.getCause() == null ? error : error.getCause();
                        MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                                "§cCould not import WynnBuilder link: " + cause.getMessage()));
                        return;
                    }
                    WorkspaceTabs.openImported(null, imported);
                }));
    }

    private static void openWhenWorkspaceReady(Runnable action) {
        prepareWorkspaceData().whenComplete((ignored, error) -> Minecraft.getInstance().schedule(() -> {
            if (error != null) {
                Throwable cause = error.getCause() == null ? error : error.getCause();
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                        "§cCould not open WEBuilder: " + cause.getMessage()));
                return;
            }
            try {
                action.run();
            } catch (RuntimeException exception) {
                PlannerLog.LOGGER.error("Could not construct the requested WEBuilder screen.", exception);
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                        "§cCould not open WEBuilder: " + exception.getMessage()));
            }
        }));
    }

    private static synchronized CompletableFuture<Void> prepareWorkspaceData() {
        if (workspaceLoad != null && !workspaceLoad.isDone()) return workspaceLoad;
        if (workspaceLoad != null && !workspaceLoad.isCompletedExceptionally()
                && CraftedItemCodec.isPreloaded()) {
            return workspaceLoad;
        }
        CompletableFuture<Void> created = CompletableFuture.runAsync(() -> {
            try {
                CraftedItemCodec.preload();
            } catch (RuntimeException exception) {
                PlannerLog.LOGGER.warn("Could not preload WynnBuilder crafting data.", exception);
            }
            ToolWorkspaceManager.getInstance();
        }, DATABASE_EXECUTOR);
        workspaceLoad = created;
        created.whenComplete((ignored, error) -> {
            if (error == null) return;
            synchronized (BuildPlannerFeature.class) {
                if (workspaceLoad == created) workspaceLoad = null;
            }
        });
        return created;
    }

    private static synchronized CompletableFuture<Void> loadPlannerData(boolean activateCachedUpdates) {
        ItemDatabase database = ItemDatabase.getInstance();
        if (activateCachedUpdates) {
            WEBuilderCompatibilityService.activateCached();
            WynnBuilderDataFiles.activateCachedUpdates();
            database.activateCurrentSnapshot();
        }
        WynnBuilderItemIndex index = WynnBuilderItemIndex.getInstance();
        for (CharacterClass abilityClass : CharacterClass.playableValues()) {
            AbilityTreeDatabase.getInstance().loadAsync(abilityClass);
        }
        if (!FETCH_PENDING.compareAndSet(false, true)) {
            return databaseLoad;
        }
        CompletableFuture<Void> items = !initialItemLoad.isDone()
                ? initialItemLoad
                : database.isReady()
                ? CompletableFuture.runAsync(database::refreshIfStale, DATABASE_EXECUTOR)
                : CompletableFuture.runAsync(database::fetchAll, DATABASE_EXECUTOR);
        CompletableFuture<Boolean> builderData = CompletableFuture.supplyAsync(() -> {
            boolean updated = WynnBuilderDataFiles.refreshAll();
            if (!index.isReady()) index.fetchAll();
            return updated;
        }, DATABASE_EXECUTOR);
        builderData.thenAccept(updated -> {
            if (updated) Minecraft.getInstance().schedule(WorkspaceTabs::showDataUpdateNotice);
        });
        databaseLoad = CompletableFuture.allOf(items, builderData).whenComplete((ignored, error) -> {
            FETCH_PENDING.set(false);
            if (error != null) {
                PlannerLog.LOGGER.error("Failed to initialize WEBuilder data.", error);
            } else if (!database.isReady()) {
                PlannerLog.LOGGER.error("WEBuilder item database unavailable: {}", database.getLastError());
            }
        });
        return databaseLoad;
    }
}
