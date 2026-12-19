package julianh06.wynnextras.features.guildviewer;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.core.command.Command;
import julianh06.wynnextras.event.ClickEvent;
import julianh06.wynnextras.event.KeyInputEvent;
import julianh06.wynnextras.event.TickEvent;
import julianh06.wynnextras.features.guildviewer.data.GuildData;
import julianh06.wynnextras.features.profileviewer.data.Guild;
import julianh06.wynnextras.utils.WynncraftApiHandler;
import julianh06.wynnextras.mixin.Accessor.BannerBlockEntityAccessor;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.SubscribeEvent;

import java.util.List;

@WEModule
public class GV {
    public static boolean inGV = false;
    static boolean commandsInitialized = false;
    private static Command gvCmd;
    private static Command gvCmdNoArgs;

    public static String currentGuild = "";
    public static GuildData currentGuildData;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register((client) -> {
            if(commandsInitialized) return;

            gvCmd = new Command(
                    "gv",
                    "",
                    context -> {
                        String arg = StringArgumentType.getString(context, "guild");
                        open(arg);
                        return 1;
                    },
                    null,
                    List.of(ClientCommands.argument("guild", StringArgumentType.word()))
            );

            gvCmdNoArgs = new Command(
                    "gv",
                    "",
                    context -> {
                        openOwnGuild();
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
        if(inGV) {
            Minecraft.getInstance().schedule(() -> Minecraft.getInstance().gui.setScreen(new GVScreen()));
            inGV = false;
        }
    }

    @SubscribeEvent
    void onInput(KeyInputEvent event) {
        if(event.getKey() != InputConstants.KEY_RETURN || event.getAction() != InputConstants.PRESS) return;
        if(GVScreen.searchBar != null) {
            open(GVScreen.searchBar.getInput());
        }
    }

    public static void open(String guild) {
        WynncraftApiHandler.searchGuildsByPrefix(guild).thenAccept(matches -> {
            GuildData exactMatch = matches.stream()
                    .filter(match -> guild.equals(match.prefix))
                    .findFirst()
                    .orElse(null);
            if (exactMatch != null) {
                openResolved(exactMatch.prefix);
            } else if (matches.size() == 1) {
                openResolved(matches.getFirst().prefix);
            } else if (matches.size() > 1) {
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                        "Multiple guilds use this prefix. Please use the exact capitalization:"));
                for (GuildData match : matches) {
                    MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix(
                            "§f" + match.prefix + " §7(" + match.name + ")"));
                }
            } else {
                openResolved(guild);
            }
        }).exceptionally(ex -> {
            WynnExtras.LOGGER.warn("Could not resolve guild prefix capitalization for " + guild + ": " + ex.getMessage());
            openResolved(guild);
            return null;
        });
    }

    private static void openResolved(String guild) {
        currentGuildData = null;
        GVScreen.bannerBlockEntity = null;
        GVScreen.bannerGuiState = null;
        WynncraftApiHandler.fetchGuildData(guild).thenAccept(guildData -> {
            if (guildData == null) {
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("Could not find guild data for " + guild + "."));
                return;
            }
            currentGuildData = guildData;

            if (guildData.summaryOnly || guildData.banner == null) return;

            BlockState state = Blocks.BANNER.white().defaultBlockState();

            GVScreen.bannerBlockEntity = new BannerBlockEntity(
                    Minecraft.getInstance().player.blockPosition().offset(-1,0,0),
                    state,
                    GVScreen.dyeColorFromName(currentGuildData.banner.base)
            );

            GVScreen.bannerBlockEntity.setLevel(Minecraft.getInstance().level);

            BannerPatternLayers.Builder builder = new BannerPatternLayers.Builder();

            if (GV.currentGuildData.banner.layers != null) {
                for (GuildData.BannerLayer layer : GV.currentGuildData.banner.layers) {
                    Holder<BannerPattern> entry =
                            GVScreen.resolvePatternEntry(layer.pattern.toUpperCase());
                    if (entry != null) {
                        builder.add(entry, GVScreen.dyeColorFromName(layer.colour));
                    }
                }
            }

            ((BannerBlockEntityAccessor) GVScreen.bannerBlockEntity)
                    .setPatterns(builder.build());
        }).exceptionally(ex -> {
            WynnExtras.LOGGER.error("Error while getting the data: " + ex.getMessage());
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("Could not load guild data. Please try again later."));
            return null;
        });

        Minecraft client = Minecraft.getInstance();
        client.schedule(() -> client.gui.setScreen(null));
        currentGuild = guild;
        inGV = true;
    }

    public static void openOwnGuild() {
        WynncraftApiHandler.fetchPlayerData(MinecraftUtils.playerName()).thenAccept(playerData -> {
            if (playerData == null) {
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("Could not load your player data. Try again or use /gv [guild prefix]."));
                return;
            }

            Guild guild = playerData.getGuild();
            if (guild == null || guild.getPrefix() == null || guild.getPrefix().isBlank()) {
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("You are not in a guild. Usage: /gv [guild prefix]"));
                return;
            }

            open(guild.getPrefix());
        }).exceptionally(ex -> {
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("Could not determine your guild. Usage: /gv [guild prefix]"));
            WynnExtras.LOGGER.error("Error while getting own guild data: " + ex.getMessage());
            return null;
        });
    }

    @SubscribeEvent
    void onClick(ClickEvent event) {
        //GVScreen.onClick();
    }
}
