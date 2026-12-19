package julianh06.wynnextras.features.aspects.pages;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.ResetTimeConfig;
import julianh06.wynnextras.features.aspects.*;
import julianh06.wynnextras.utils.UI.UIUtils;
import julianh06.wynnextras.utils.WynncraftApiHandler;
import julianh06.wynnextras.features.profileviewer.data.ApiAspect;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static julianh06.wynnextras.features.aspects.AspectUtils.*;

public class LootPoolPage extends PageWidget {
    private final static java.util.Map<String, List<julianh06.wynnextras.features.aspects.LootPoolData.AspectEntry>> officialLootPools = new java.util.HashMap<>();
    private static boolean officialLootPoolsFetchStarted = false;
    private static boolean officialLootPoolsLoading = false;

    private final static java.util.Map<String, com.mojang.datafixers.util.Pair<Integer, String>> personalAspectProgress = new java.util.HashMap<>();
    private static boolean fetchedPersonalProgress = false;

    private enum Raid { NOTG, NOL, TCC, TNA, TWP }

    static List<LootPoolWidget> lootPoolWidgets = new ArrayList<>();

    private static List<Component> hoveredTooltip = new ArrayList<>();

    private static String importFeedback = null;
    private static long importFeedbackTime = 0;

    private final ImportFromWynntilsButton importFromWynntilsButton;
    private final HideMaxButton hideMaxButton;
    private final OnlyFavoritesButton onlyFavoritesButton;
    private final RefreshButton refreshButton;

    private static boolean hideMax = false;
    private static boolean onlyFavorites = false;

    private enum lootPoolStatus { Loading, Found, Null }
    private final static List<lootPoolStatus> lootPoolStatuses = new ArrayList<>(List.of(lootPoolStatus.Loading, lootPoolStatus.Loading, lootPoolStatus.Loading, lootPoolStatus.Loading, lootPoolStatus.Loading));

    private final static String[] raidNames = {
            "Nest of the Grootslangs",
            "Orphion's Nexus of Light",
            "The Canyon Colossus",
            "The Nameless Anomaly",
            "The Wartorn Palace"
    };

    private final static Map<Raid, String> raidInternalNames = Map.of(
            Raid.NOTG, "grootslang",
            Raid.NOL, "orphion",
            Raid.TCC, "colossus",
            Raid.TNA, "nameless",
            Raid.TWP, "fruma"
    );

    private static float hScrollOffset = 0f;
    private static float hScrollTarget = 0f;
    private static float hScrollMax = 0f;
    private static final int FIXED_WIDGET_WIDTH = 550;
    private static final int MAX_WIDGET_WIDTH = 650;
    private static final int H_WIDGET_SPACING = 40;
    private static HorizontalScrollBarWidget hScrollBarWidget;

    public LootPoolPage(AspectScreen parent) {
        super(parent);

        if (lootPoolWidgets.isEmpty()) resetLootPoolWidgetsToDefaults();

        importFromWynntilsButton = new ImportFromWynntilsButton();
        hideMaxButton = new HideMaxButton();
        onlyFavoritesButton = new OnlyFavoritesButton();
        refreshButton = new RefreshButton();

        hScrollBarWidget = new HorizontalScrollBarWidget(
                () -> hScrollTarget,
                v -> hScrollTarget = v,
                () -> hScrollOffset,
                v -> hScrollOffset = v,
                () -> hScrollMax
        );
    }

    private static void resetLootPoolWidgetsToDefaults() {
        lootPoolWidgets.clear();
        for(Raid raid : Raid.values()) {
            lootPoolWidgets.add(new LootPoolWidget(raid));
        }
    }

    private static List<LootPoolWidget> getLootPoolWidgetsSnapshot() {
        return new ArrayList<>(lootPoolWidgets);
    }

    private static void clearLootPoolWidgetAspects() {
        for(LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            lootPoolWidget.aspectWidgets.clear();
        }
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        hoveredTooltip.clear();

        ZonedDateTime now = ZonedDateTime.now(ZoneId.of("CET"));
        fetchOfficialLootPools(false);

        if (!fetchedPersonalProgress && MinecraftUtils.player() != null) {
            fetchedPersonalProgress = true;
            String playerUUID = MinecraftUtils.player().getStringUUID();
            WynncraftApiHandler.fetchPlayerAspectData(playerUUID).thenAccept(result -> {
                Map<String, com.mojang.datafixers.util.Pair<Integer, String>> newPersonalAspectProgress = new HashMap<>();
                if (result != null && result.status() == WynncraftApiHandler.FetchStatus.OK && result.user() != null) {
                    julianh06.wynnextras.features.profileviewer.data.User userData = result.user();
                    // Convert aspect data to progress map (name -> (amount, rarity))
                    java.util.List<julianh06.wynnextras.features.profileviewer.data.Aspect> aspects = userData.getAspects();
                    if (aspects != null) {
                        for (julianh06.wynnextras.features.profileviewer.data.Aspect aspect : aspects) {
                            newPersonalAspectProgress.put(aspect.getName(),
                                    new com.mojang.datafixers.util.Pair<>(aspect.getAmount(), aspect.getRarity()));
                        }
                    }
                }
                Minecraft.getInstance().execute(() -> {
                    personalAspectProgress.clear();
                    personalAspectProgress.putAll(newPersonalAspectProgress);
                    clearLootPoolWidgetAspects();
                });
            });
        }

        float centerX = (x + width / 2f) * ui.getScaleFactorF();

        ui.drawCenteredText("§6§lWeekly Aspect Lootpools", centerX, 60);

        ZonedDateTime nextReset = ResetTimeConfig.INSTANCE.getNextLootpoolReset();
        if (nextReset.isBefore(now) || nextReset.isEqual(now)) {
            nextReset = nextReset.plusWeeks(1);
        }

        Duration duration = Duration.between(now, nextReset);
        long days = duration.toDays();
        long hours = duration.toHours() % 24;
        long minutes = duration.toMinutes() % 60;

        String dayString = days == 1 ? "day" : "days";
        String hourString = hours == 1 ? "hour" : "hours";
        String minuteString = minutes == 1 ? "minute" : "minutes";

        String countdown = "§7Resets in";
        if(days > 0) countdown += " §e" + days + " §7" + dayString;
        if(hours > 0) countdown += " §e" + hours + " §7" + hourString;
        if(minutes > 0) countdown += " §e" + minutes + " §7" + minuteString;

        ui.drawCenteredText(countdown, centerX, 100);

        float scaledWidth = width * ui.getScaleFactorF();
        int widgetCount = lootPoolWidgets.size();
        int minContentWidth = getTotalContentWidth(FIXED_WIDGET_WIDTH, widgetCount);
        boolean showHorizontalScrollBar = widgetCount > 0 && minContentWidth > scaledWidth;
        int widgetWidth = FIXED_WIDGET_WIDTH;
        if (!showHorizontalScrollBar && widgetCount > 0) {
            widgetWidth = Math.min(MAX_WIDGET_WIDTH, Math.max(FIXED_WIDGET_WIDTH, (int) ((scaledWidth - (widgetCount + 1) * H_WIDGET_SPACING) / widgetCount)));
        }

        hScrollMax = showHorizontalScrollBar ? Math.max(0, minContentWidth - scaledWidth) : 0;

        if (hScrollTarget > hScrollMax) hScrollTarget = hScrollMax;
        if (hScrollMax == 0) {
            hScrollTarget = 0;
            hScrollOffset = 0;
        }

        float snapValue = 0.5f;
        float speed = 0.3f;
        float hDiff = hScrollTarget - hScrollOffset;
        if (Math.abs(hDiff) < snapValue) hScrollOffset = hScrollTarget;
        else hScrollOffset += hDiff * speed * tickDelta;

        int widgetY = 175;
        int scrollBarHeight = 30;
        int widgetHeight = (int) (height * ui.getScaleFactorF() * 0.9f - widgetY - (showHorizontalScrollBar ? scrollBarHeight + 5 : 0));

        ctx.enableScissor(
                0,
                0,
                (int) (scaledWidth / ui.getScaleFactor()),
                (int) ((widgetY + widgetHeight) / ui.getScaleFactor())
        );

        int widgetsWidth = widgetCount * widgetWidth + Math.max(0, widgetCount - 1) * H_WIDGET_SPACING;
        int widgetX = showHorizontalScrollBar ? H_WIDGET_SPACING - (int) hScrollOffset : (int) ((scaledWidth - widgetsWidth) / 2f);
        for (LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            lootPoolWidget.setBounds(widgetX, widgetY, widgetWidth, widgetHeight);
            lootPoolWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);
            widgetX += widgetWidth + H_WIDGET_SPACING;
        }
        ctx.disableScissor();

        if (showHorizontalScrollBar) {
            int scrollBarY = widgetY + widgetHeight + 5;
            hScrollBarWidget.setBounds(40, scrollBarY, (int) scaledWidth - 80, scrollBarHeight);
            hScrollBarWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);
        } else {
            hScrollBarWidget.setBounds(0, 0, 0, 0);
        }

        refreshButton.setBounds(0, 0, 525, 60);
        refreshButton.draw(ctx, mouseX, mouseY, tickDelta, ui);

        importFromWynntilsButton.setBounds(0, 65, 500, 60);
        importFromWynntilsButton.draw(ctx, mouseX, mouseY, tickDelta, ui);

        onlyFavoritesButton.setBounds((int) (width * ui.getScaleFactorF()) - 400, 0, 400, 60);
        onlyFavoritesButton.draw(ctx, mouseX, mouseY, tickDelta, ui);

        hideMaxButton.setBounds((int) (width * ui.getScaleFactorF()) - 300, 65, 300, 60);
        hideMaxButton.draw(ctx, mouseX, mouseY, tickDelta, ui);

        if (importFeedback != null && System.currentTimeMillis() - importFeedbackTime < 5000) {
            ui.drawCenteredText(importFeedback, 240, 74);
        } else {
            importFeedback = null;
        }
    }

    private static int getTotalContentWidth(int widgetWidth, int widgetCount) {
        if (widgetCount <= 0) return 0;
        return widgetCount * widgetWidth + (widgetCount + 1) * H_WIDGET_SPACING;
    }

    private static void fetchOfficialLootPools(boolean forceRefresh) {
        if (officialLootPoolsFetchStarted && !forceRefresh) return;

        officialLootPoolsFetchStarted = true;
        officialLootPoolsLoading = true;

        WynncraftApiHandler.fetchOfficialLootPools(forceRefresh).thenAccept(result -> {
            Map<String, List<LootPoolData.AspectEntry>> newOfficialLootPools = new HashMap<>();

            if (result != null) {
                for (WynncraftApiHandler.ApiLootPool pool : result) {
                    if (!"RAID".equalsIgnoreCase(pool.type)) continue;

                    Raid raid = getRaidByInternalName(pool.internalName);
                    if (raid == null) continue;

                    List<LootPoolData.AspectEntry> aspects = pool.rewards.stream()
                            .filter(reward -> "ASPECT".equalsIgnoreCase(reward.type))
                            .map(reward -> new LootPoolData.AspectEntry(reward.name, capitalize(reward.tier), "", ""))
                            .toList();
                    newOfficialLootPools.put(raid.name(), aspects);
                }
            }

            Minecraft.getInstance().execute(() -> {
                officialLootPools.clear();
                officialLootPools.putAll(newOfficialLootPools);
                clearLootPoolWidgetAspects();
                officialLootPoolsLoading = false;
            });
        });
    }

    private static Raid getRaidByInternalName(String internalName) {
        for (Map.Entry<Raid, String> entry : raidInternalNames.entrySet()) {
            if (entry.getValue().equalsIgnoreCase(internalName)) return entry.getKey();
        }
        return null;
    }

    private static String capitalize(String text) {
        return LootrunLootPoolPage.capitalize(text);
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(hoveredTooltip.isEmpty()) return;
        int absX = (int)(mouseX * parent.getMatrixScale());
        int absY = (int)(mouseY * parent.getMatrixScale());
        ctx.setTooltipForNextFrame(Minecraft.getInstance().font, hoveredTooltip, Optional.empty(), absX, absY + 20);
    }

    @Override
    protected boolean onClick(int button) {
        for(LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            if(lootPoolWidget.onClick(button)) return true;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for(LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            if(lootPoolWidget.mouseClicked(mx, my, button)) return true;
        }

        if(importFromWynntilsButton.isHovered()) {
            importFromWynntilsButton.onClick(button);
            return true;
        }

        if(hideMaxButton.isHovered()) {
            hideMaxButton.onClick(button);
            return true;
        }

        if(onlyFavoritesButton.isHovered()) {
            onlyFavoritesButton.onClick(button);
            return true;
        }

        if(refreshButton.isHovered()) {
            refreshButton.onClick(button);
            return true;
        }

        if (hScrollMax > 0 && hScrollBarWidget.isHovered()) {
            hScrollBarWidget.onClick(button);
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        for(LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            lootPoolWidget.mouseReleased(mx, my, button);
        }

        hScrollBarWidget.scrollBarButtonWidget.isHold = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        boolean shiftHeld = InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
                || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);

        if (shiftHeld && hScrollMax > 0) {
            if (delta > 0) hScrollTarget -= 60f;
            else hScrollTarget += 60f;
            if (hScrollTarget < 0) hScrollTarget = 0;
            if (hScrollTarget > hScrollMax) hScrollTarget = hScrollMax;
            return true;
        }

        for (LootPoolWidget lootPoolWidget : getLootPoolWidgetsSnapshot()) {
            if (lootPoolWidget.mouseScrolled(mx, my, delta)) return true;
        }
        return false;
    }

    private static class LootPoolWidget extends Widget {
        static Identifier NOTGTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/notg.png");
        static Identifier NOLTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/nol.png");
        static Identifier TCCTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/tcc.png");
        static Identifier TNATexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/tna.png");
        static Identifier TWPTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/twp.png");

        Identifier ltop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/ltop.png");
        Identifier rtop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/rtop.png");
        Identifier ttop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/ttop.png");
        Identifier btop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/btop.png");
        Identifier tltop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/tltop.png");
        Identifier trtop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/trtop.png");
        Identifier bltop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/bltop.png");
        Identifier brtop = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/brtop.png");

        Identifier l = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/l.png");
        Identifier r = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/r.png");
        Identifier t = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/t.png");
        Identifier b = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/b.png");
        Identifier tl = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/tl.png");
        Identifier tr = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/tr.png");
        Identifier bl = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/bl.png");
        Identifier br = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/light/br.png");

        Identifier ltopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/ltop.png");
        Identifier rtopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/rtop.png");
        Identifier ttopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/ttop.png");
        Identifier btopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/btop.png");
        Identifier tltopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/tltop.png");
        Identifier trtopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/trtop.png");
        Identifier bltopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/bltop.png");
        Identifier brtopd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/brtop.png");

        Identifier ld = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/l.png");
        Identifier rd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/r.png");
        Identifier td = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/t.png");
        Identifier bd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/b.png");
        Identifier tld = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/tl.png");
        Identifier trd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/tr.png");
        Identifier bld = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/bl.png");
        Identifier brd = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/lootpoolscreen/dark/br.png");

        final Raid raid;
        PersonalScoreWidget scoreWidget;
        ScrollBarWidget scrollBarWidget;
        List<AspectWidget> aspectWidgets = new ArrayList<>();

        float targetOffset = 0;
        float actualOffset = 0;
        float maxOffset = 999;
        int textureWidth = 150;

        public LootPoolWidget(Raid raid) {
            super(0, 0, 0, 0);
            this.raid = raid;
            scoreWidget = new PersonalScoreWidget(raid);
            scrollBarWidget = new ScrollBarWidget(this);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawVanillaPanel(x, y, width, height, 12, 17, 17, 192, 20);

            Identifier raidIcon = getTextureForRaid(raid);
            if(raidIcon != null) ui.drawImage(raidIcon, x + (width - textureWidth) / 2f, y - textureWidth / 4f, textureWidth, textureWidth);

            // Calculate and show score
            DecimalFormat df = new DecimalFormat("#.00");

            List<LootPoolData.AspectEntry> lootPool = getLootPoolForRaid(raid.name());

            if(!lootPool.isEmpty()) {
                lootPoolStatuses.set(raid.ordinal(), lootPoolStatus.Found);
            } else if (officialLootPoolsLoading) {
                lootPoolStatuses.set(raid.ordinal(), lootPoolStatus.Loading);
            } else {
                lootPoolStatuses.set(raid.ordinal(), lootPoolStatus.Null);
            }

            List<LootPoolData.AspectEntry> mythicAspects = lootPool.stream().filter(a -> a.rarity.equalsIgnoreCase("mythic")).toList();
            List<LootPoolData.AspectEntry> fabledAspects = lootPool.stream().filter(a -> a.rarity.equalsIgnoreCase("fabled")).toList();
            List<LootPoolData.AspectEntry> legendaryAspects = lootPool.stream().filter(a -> a.rarity.equalsIgnoreCase("legendary")).toList();

            //aspectWidgets.clear();
            if(aspectWidgets.isEmpty()) {
                for (LootPoolData.AspectEntry entry : mythicAspects) {
                    if(hideMax && entry.tierInfo != null && entry.tierInfo.contains("MAX")) continue;
                    if(onlyFavorites && !FavoriteAspectsData.INSTANCE.isFavorite(entry.name)) continue;
                    aspectWidgets.add(new AspectWidget(entry, this));
                }
                for (LootPoolData.AspectEntry entry : fabledAspects) {
                    if(hideMax && entry.tierInfo != null && entry.tierInfo.contains("MAX")) continue;
                    if(onlyFavorites && !FavoriteAspectsData.INSTANCE.isFavorite(entry.name)) continue;
                    aspectWidgets.add(new AspectWidget(entry, this));
                }
                for (LootPoolData.AspectEntry entry : legendaryAspects) {
                    if(hideMax && entry.tierInfo != null && entry.tierInfo.contains("MAX")) continue;
                    if(onlyFavorites && !FavoriteAspectsData.INSTANCE.isFavorite(entry.name)) continue;
                    aspectWidgets.add(new AspectWidget(entry, this));
                }
            }

            for(LootPoolData.AspectEntry aspectEntry : lootPool) {
                if(aspectEntry.tierInfo == null || aspectEntry.tierInfo.isEmpty()) continue;

                for(AspectWidget aspectWidget : aspectWidgets) {
                    if(!aspectWidget.aspect.tierInfo.isEmpty()) continue;
                    if(aspectWidget.aspect.name.equals(aspectEntry.name)) aspectWidget.aspect.tierInfo = aspectEntry.tierInfo;
                }
            }

            double score = calculateRaidScore(aspectWidgets);
            String scoreString = "Personal Score: " + df.format(score);

            boolean max = score == 0;
            if(max) {
                scoreString = "MAXED";
            }

            ui.drawCenteredText(raidNames[raid.ordinal()], x + width / 2f, y + textureWidth - 20, (max && !WynnExtrasConfig.INSTANCE.removeChroma) ? CustomColor.RAINBOW : CustomColor.fromHexString("FFFFFF"));

            scoreWidget.scoreString = scoreString;
            int scoreWidth = Minecraft.getInstance().font.width(scoreString);
            if(lootPoolStatuses.get(raid.ordinal()) == lootPoolStatus.Loading || lootPoolStatuses.get(raid.ordinal()) == lootPoolStatus.Null) {
                scoreWidget.setBounds(0, 0, 0, 0);
                if(lootPoolStatuses.get(raid.ordinal()) == lootPoolStatus.Loading) {
                    ui.drawCenteredText("Loading lootpool data...", x + width / 2f, y + textureWidth + 14, CustomColor.fromHexString("FF0000"));
                } else {
                    ui.drawCenteredText("There is no data for this raid yet!", x + width / 2f, y + textureWidth + 14, CustomColor.fromHexString("FF0000"));
                }
            } else {
                scoreWidget.setBounds((int) (x + (width - scoreWidth * 3) / 2f), y + textureWidth, scoreWidth * 3, 30);
                scoreWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);
            }

            ctx.enableScissor(
                    (int) (x / ui.getScaleFactor()),
                    (int) ((y + 195) / ui.getScaleFactor()),
                    (int) ((x + width - 7) / ui.getScaleFactor()),
                    (int) ((y + height - 24) / ui.getScaleFactor()));

            float snapValue = 0.5f;
            float speed = 0.3f;
            float diff = (targetOffset - actualOffset);
            if(Math.abs(diff) < snapValue) actualOffset = targetOffset;
            else actualOffset += diff * speed * tickDelta;

            int aspectY = y + textureWidth + 60 - (int) actualOffset;
            int aspectHeight = 50;
            int spacing = 5;

            float contentHeight = 0;

            for (int i = 0; i < aspectWidgets.size(); i++) {
                contentHeight += aspectHeight + spacing;

                AspectWidget aspectWidget = aspectWidgets.get(i);

                aspectWidget.setBounds(x, aspectY, width, aspectHeight);
                aspectWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);

                aspectY += aspectHeight + spacing;

                boolean isLastOfRarity =
                        i + 1 < aspectWidgets.size() &&
                                !aspectWidgets.get(i + 1).aspect.rarity
                                        .equalsIgnoreCase(aspectWidget.aspect.rarity);

                if (isLastOfRarity) {
                    contentHeight += spacing * 4;
                    aspectY += spacing * 4;
                    ui.drawLine(
                        x + 20,
                        aspectY - spacing * 2,
                        x + width - 20,
                        aspectY - spacing * 2,
                        3,
                        UIUtils.getVanillaDarkSeparatorColor(false)
                    );
                }
            }

            int listTop = y + 195;
            int listBottom = y + height - 40;
            float visibleHeight = listBottom - listTop;

            maxOffset = Math.max(contentHeight - visibleHeight, 0);

            if(targetOffset > maxOffset) {
                targetOffset = maxOffset;
            }

            ctx.disableScissor();

            scrollBarWidget.setBounds(x + width - 20, y + 195, 15, height - 215);
            scrollBarWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if(scrollBarWidget.isHovered()) {
                scrollBarWidget.onClick(button);
                return true;
            }

            return super.mouseClicked(mx, my, button);
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            scrollBarWidget.scrollBarButtonWidget.isHold = false;
            return super.mouseReleased(mx, my, button);
        }

        @Override
        protected boolean onClick(int button) {
            for(AspectWidget aspectWidget : aspectWidgets) {
                if(aspectWidget.isHovered()) {
                    aspectWidget.onClick(button);
                    return true;
                }
            }

            if(scoreWidget.isHovered()) {
                scoreWidget.onClick(button);
                return true;
            }

            return false;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double delta) {
            if(!hovered) return false;
            if(delta > 0) targetOffset -= 33f;
            else targetOffset += 33f;
            if(targetOffset < 0) targetOffset = 0;
            if(targetOffset > maxOffset) targetOffset = maxOffset;
            return true;
        }

        private static Identifier getTextureForRaid(Raid raid) {
            return switch (raid) {
                case NOTG -> NOTGTexture;
                case NOL -> NOLTexture;
                case TCC -> TCCTexture;
                case TNA -> TNATexture;
                case TWP -> TWPTexture;
                case null, default -> null;
            };
        }

        private double calculateRaidScore(List<AspectWidget> aspects) {
            if(aspects.isEmpty()) return -1;

            double score = 0.0;

            for (AspectWidget aspectWidget : aspects) {
                LootPoolData.AspectEntry aspect = aspectWidget.aspect;
                String tierInfo = aspect.tierInfo;

                if (tierInfo != null && tierInfo.contains("[MAX]")) {
                    aspect.score = 0;
                    continue; // Already maxed, no score contribution
                }

                // Not unlocked / no progress yet: treat as start of Tier I
                if (tierInfo == null || tierInfo.isEmpty()) {
                    String rarityCapitalized = aspect.rarity == null || aspect.rarity.isEmpty() ? "" :
                            Character.toUpperCase(aspect.rarity.charAt(0)) + aspect.rarity.substring(1).toLowerCase();
                    tierInfo = AspectUtils.convertAmountToTierInfo(1, rarityCapitalized);
                    if (tierInfo == null || tierInfo.isEmpty()) continue; // Unknown rarity
                }

                // Parse tierInfo: "Tier I >>>>>> Tier II [10/14]"
                String currentTierStr;

                // Extract remaining count [X/Y]
                java.util.regex.Pattern progressPattern = java.util.regex.Pattern.compile("\\[(\\d+)/(\\d+)\\]");
                java.util.regex.Matcher progressMatcher = progressPattern.matcher(tierInfo);
                if (!progressMatcher.find()) {
                    continue; // Can't parse progress, skip this aspect
                }

                int current = Integer.parseInt(progressMatcher.group(1));
                int max = Integer.parseInt(progressMatcher.group(2));
                int remainingToNext = max - current;

                // Extract tiers (match I, II, III, IV properly)
                java.util.regex.Pattern tierPattern = java.util.regex.Pattern.compile("Tier\\s+(IV|III|II|I)");
                java.util.regex.Matcher tierMatcher = tierPattern.matcher(tierInfo);
                if (tierMatcher.find()) {
                    currentTierStr = tierMatcher.group(1);
                } else {
                    continue; // Can't parse tiers, skip this aspect
                }

                int currentTier = romanToInt(currentTierStr);

                if (currentTier == 0) {
                    continue; // Invalid tier, skip
                }

                // Apply tier-based weights
                double remainingToMax = getRemainingToMax(remainingToNext, aspect.rarity, currentTier);
                double quantity = switch (WynnExtrasConfig.INSTANCE.aspectScoringMode) {
                    case MAX -> remainingToMax;
                };
                double contribution = quantity * getRarityMultiplier(aspect.rarity);

                // Favorite aspects count 3x more
                if (FavoriteAspectsData.INSTANCE.isFavorite(aspect.name)) {
                    contribution *= WynnExtrasConfig.INSTANCE.favoriteMultiplier;
                }

                score += contribution;
                aspect.score = contribution;
            }

            return score;
        }

        private List<LootPoolData.AspectEntry> getLootPoolForRaid(String raidCode) {
            if (officialLootPools.containsKey(raidCode)) {
                List<LootPoolData.AspectEntry> official = officialLootPools.get(raidCode);
                if (official != null && !official.isEmpty()) {
                    List<LootPoolData.AspectEntry> withProgress = new java.util.ArrayList<>();
                    for (LootPoolData.AspectEntry aspect : official) {
                        // Check if we have personal progress for this aspect
                        if (personalAspectProgress.containsKey(aspect.name)) {
                            com.mojang.datafixers.util.Pair<Integer, String> progress = personalAspectProgress.get(aspect.name);
                            int amount = progress.getFirst();
                            String rarity = progress.getSecond();

                            // Convert amount to tier info string
                            String tierInfo = amount < 1 ? null : convertAmountToTierInfo(amount, rarity);

                            // Create new entry with personal tier info
                            withProgress.add(new LootPoolData.AspectEntry(aspect.name, rarity, tierInfo, aspect.description));
                        } else {
                            // No personal data, use official rarity without tier progress.
                            withProgress.add(new LootPoolData.AspectEntry(aspect.name, aspect.rarity, null, aspect.description));
                        }
                    }
                    return withProgress;
                }
            }
            return new ArrayList<>();
        }


        private class ScrollBarWidget extends Widget {
            ScrollBarButtonWidget scrollBarButtonWidget;
            int currentMouseY = 0;
            LootPoolWidget parent;

            public ScrollBarWidget(LootPoolWidget parent) {
                super(0, 0, 0, 0);
                this.scrollBarButtonWidget = new ScrollBarButtonWidget();
                this.parent = parent;
                addChild(scrollBarButtonWidget);
            }

            private void setOffset(int mouseY, int maxOffset, int scrollAreaHeight) {
                float relativeY = mouseY - y - scrollBarButtonWidget.getHeight() / 2f;
                relativeY = Math.max(0, Math.min(relativeY, scrollAreaHeight));

                float scrollPercent = relativeY / scrollAreaHeight;

                parent.targetOffset = scrollPercent * maxOffset;
            }

            @Override
            protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
                currentMouseY = mouseY;

                int scrollAreaHeight = height;

                int buttonHeight;
                if (maxOffset == 0) {
                    buttonHeight = scrollAreaHeight;
                } else {
                    float ratio = scrollAreaHeight / (float) (scrollAreaHeight + maxOffset);
                    buttonHeight = Math.max(20, (int) (scrollAreaHeight * ratio));
                }

                if (scrollBarButtonWidget.isHold) {
                    setOffset((int) (mouseY * ui.getScaleFactor()), (int) maxOffset, scrollAreaHeight - buttonHeight);
                    parent.actualOffset = parent.targetOffset;
                }

                int yPos = maxOffset == 0 ? y : y + (int) ((scrollAreaHeight - buttonHeight) * (parent.actualOffset / (float) maxOffset));

                scrollBarButtonWidget.setBounds((int) (x + width / 2f - 2), yPos, 8, buttonHeight);
            }

            @Override
            protected boolean onClick(int button) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                int buttonHeight = 30;
                int scrollAreaHeight = height - buttonHeight;

                if(scrollBarButtonWidget.isHovered()) scrollBarButtonWidget.isHold = true;
                setOffset((int) ((currentMouseY) * ui.getScaleFactor() + buttonHeight / 2f), (int) maxOffset, scrollAreaHeight);

                return false;
            }

            @Override
            public boolean mouseReleased(double mx, double my, int button) {
                scrollBarButtonWidget.mouseReleased(mx, my, button);
                return true;
            }

            private static class ScrollBarButtonWidget extends Widget {
                public boolean isHold;

                public ScrollBarButtonWidget() {
                    super(0, 0, 0, 0);
                    isHold = false;
                }

                @Override
                protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
                    ui.drawRect(x, y, width, height, UIUtils.getVanillaSeparatorColor(hovered || isHold));
                }

                @Override
                protected boolean onClick(int button) {
                    MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                    isHold = true;
                    return true;
                }

                @Override
                public boolean mouseReleased(double mx, double my, int button) {
                    isHold = false;
                    return true;
                }
            }
        }

        private static class PersonalScoreWidget extends Widget {
            String scoreString = "";
            final Raid raid;

            public PersonalScoreWidget(Raid raid) {
                super(0, 0, 0, 0);
                this.raid = raid;
            }

            @Override
            protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
                if(scoreString.isEmpty()) return;

                if(scoreString.equals("MAXED") && !WynnExtrasConfig.INSTANCE.removeChroma) ui.drawText(scoreString, x, y, CustomColor.RAINBOW);
                else ui.drawText((hovered ? "§n" : "") + scoreString, x, y, CustomColor.fromHexString("c0c0c0"));

                if(hovered) {
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(Component.literal("§6§l" + raid.name()));
                    tooltip.add(Component.literal("§7" + raidNames[raid.ordinal()]));
                    tooltip.add(Component.literal(""));
                    tooltip.add(Component.literal(scoreString));
                    tooltip.add(Component.literal("§8(Favorites count 3x)"));
                    tooltip.add(Component.literal(""));
                    tooltip.add(Component.literal("§aClick to join party finder"));
                    hoveredTooltip = tooltip;
                }
            }

            @Override
            protected boolean onClick(int button) {
                joinRaidPartyFinder(raid.name());
                return true;
            }
        }

        private static class AspectWidget extends Widget {
            final LootPoolData.AspectEntry aspect;
            final LootPoolWidget parent;

            public AspectWidget(LootPoolData.AspectEntry aspect, LootPoolWidget parent) {
                super(0, 0, 0, 0);
                this.aspect = aspect;
                this.parent = parent;
            }

            @Override
            protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
                //ui.drawRect(x, y, width, height);

                boolean isFavorite = FavoriteAspectsData.INSTANCE.isFavorite(aspect.name);
                int extra = (hovered || isFavorite) ? 10 : 0;
                int maxWidth = (int) ((width) / 3) - 40 - extra;
                String displayName = aspect.name;
                Font tr = Minecraft.getInstance().font;

                int availableWidth = (int) (maxWidth) - extra;

                if (tr.width(displayName) > availableWidth) {
                    displayName = tr.plainSubstrByWidth(displayName, availableWidth - tr.width("...")) + "...";
                }


                boolean isNotOwned = aspect.tierInfo == null || aspect.tierInfo.isEmpty();
                boolean isMax = !isNotOwned && aspect.tierInfo.contains("MAX");
                CustomColor textColor = isNotOwned ? CustomColor.fromHexString("808080") : CustomColor.fromHexString("FFFFFF");
                String rarityColorCode = "";
                if (isMax && !WynnExtrasConfig.INSTANCE.removeChroma) {
                    textColor = CustomColor.RAINBOW;
                } else if (!isNotOwned) {
                    rarityColorCode = getAspectColorCode(aspect);
                }

                String namePrefix = isNotOwned ? "§8" : rarityColorCode;
                ui.drawText(namePrefix + displayName + (isFavorite ? " §e⭐" : ((hovered && parent.isHovered()) ? " §7☆" : "")), x + 87, y + 3 + height / 2f, textColor, HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE, 3f);

                ApiAspect apiAspect = findApiAspectByName(aspect.name);
                ItemStack flameItem = createAspectFlameIcon(apiAspect, isMax);
                if (!flameItem.isEmpty() && ui != null) {
                    int screenX = (int) ui.sx(x + 40);
                    int screenY = (int) ui.sy(y + 13); // Move flame up
                    float flameScale = 2.1f;
                    ctx.pose().pushMatrix();
                    ctx.pose().scale(flameScale / ui.getScaleFactorF(), flameScale / ui.getScaleFactorF());
                    ctx.item(flameItem, (int) (screenX / (flameScale / ui.getScaleFactorF())), (int) (screenY / (flameScale / ui.getScaleFactorF())));
                    ctx.pose().popMatrix();
                }

                if (ui != null && WynnExtrasConfig.INSTANCE.showIndividualAspectScore) {
                    ui.drawText(Component.literal(new DecimalFormat("0.##").format(aspect.score)), x + 56, y + 26 + height / 2f, CustomColor.fromHexString("c0c0c0"), HorizontalAlignment.CENTER, VerticalAlignment.BOTTOM, 1.9f);
                }

                if (hovered && parent.isHovered() && mouseY * ui.getScaleFactorF() > parent.y + 190) {
                    List<Component> tooltip = new ArrayList<>();
                    if (apiAspect == null) return;
                    int tier = 1;
                    if (isMax) {
                        if (aspect.rarity.equalsIgnoreCase("Legendary")) tier = 4;
                        else tier = 3;
                    }

                    Pattern pattern = Pattern.compile("Tier ([IVXLCDM]+)");
                    if (aspect.tierInfo != null) {
                        Matcher matcher = pattern.matcher(aspect.tierInfo);

                        if (matcher.find()) {
                            String roman = matcher.group(1);
                            tier = romanToInt(roman);
                        }
                    }

                    ItemStack aspectItemStack = toItemStack(apiAspect, isMax, tier);
                    tooltip = aspectItemStack.getTooltipLines(Item.TooltipContext.EMPTY, Minecraft.getInstance().player, TooltipFlag.NORMAL);

                    int longestTextWidth = 0;
                    for (Component text : tooltip) {
                        if (Minecraft.getInstance().font.width(text) > longestTextWidth)
                            longestTextWidth = Minecraft.getInstance().font.width(text);
                    }

                    String name = tooltip.getFirst().getString();
                    String tierSuffix = isNotOwned ? "Not unlocked" : aspect.tierInfo;
                    tooltip.set(0, Component.nullToEmpty(name + " §7" + tierSuffix));

                    hoveredTooltip = tooltip;
                }
            }

            @Override
            protected boolean onClick(int button) {
                if(!parent.isHovered()) return false;
                MinecraftUtils.playSoundUI(SoundEvents.AMETHYST_BLOCK.breakSound().orElseThrow().value());
                FavoriteAspectsData.INSTANCE.toggleFavorite(aspect.name);
                return true;
            }
        }
    }

    private static class ImportFromWynntilsButton extends Widget {
        public ImportFromWynntilsButton() {
            super(0, 0, 0, 0);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText("Import favorites from Wynntils", x + width / 2f, y + height / 2f);
        }

        @Override
        protected boolean onClick(int button) {
            int imported = FavoriteAspectsData.INSTANCE.importFromWynntils();
            if (imported > 0) {
                importFeedback = "§aImported " + imported + " favorites!";
            } else {
                importFeedback = "§7No new favorites to import";
            }
            importFeedbackTime = System.currentTimeMillis();
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
    }

    private static class HideMaxButton extends Widget {
        public HideMaxButton() {
            super(0, 0, 0, 0);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText("Hide max aspects", x + width / 2f, y + height / 2f);
        }

        @Override
        protected boolean onClick(int button) {
            hideMax = !hideMax;
            clearLootPoolWidgetAspects();

            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
    }

    private static class OnlyFavoritesButton extends Widget {
        public OnlyFavoritesButton() {
            super(0, 0, 0, 0);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText("Only favorite aspects", x + width / 2f, y + height / 2f);
        }

        @Override
        protected boolean onClick(int button) {
            onlyFavorites = !onlyFavorites;
            clearLootPoolWidgetAspects();

            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
    }

    private static class RefreshButton extends Widget {
        public RefreshButton() {
            super(0, 0, 0, 0);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText("Reload your aspects & lootpools", x + width / 2f, y + height / 2f);
        }

        @Override
        protected boolean onClick(int button) {
            resetLootPoolWidgetsToDefaults();

            officialLootPools.clear();
            officialLootPoolsFetchStarted = false;
            officialLootPoolsLoading = false;
            personalAspectProgress.clear();
            fetchedPersonalProgress = false;
            WynncraftApiHandler.clearOfficialLootPoolsCache();

            ResetTimeConfig.INSTANCE.refetch();

            clearLootPoolWidgetAspects();

            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
    }

    private static class HorizontalScrollBarWidget extends Widget {
        private HorizontalScrollBarButtonWidget scrollBarButtonWidget;
        int currentMouseX = 0;

        private final java.util.function.Supplier<Float> getTarget;
        private final java.util.function.Consumer<Float> setTarget;
        private final java.util.function.Supplier<Float> getActual;
        private final java.util.function.Consumer<Float> setActual;
        private final java.util.function.Supplier<Float> getMax;

        public HorizontalScrollBarWidget(
                java.util.function.Supplier<Float> getTarget,
                java.util.function.Consumer<Float> setTarget,
                java.util.function.Supplier<Float> getActual,
                java.util.function.Consumer<Float> setActual,
                java.util.function.Supplier<Float> getMax) {
            super(0, 0, 0, 0);
            this.getTarget = getTarget;
            this.setTarget = setTarget;
            this.getActual = getActual;
            this.setActual = setActual;
            this.getMax = getMax;
            this.scrollBarButtonWidget = new HorizontalScrollBarButtonWidget();
            addChild(scrollBarButtonWidget);
        }

        private void setOffset(int mouseX, float maxOffset, int scrollAreaWidth) {
            if (maxOffset <= 0 || scrollAreaWidth <= 0) {
                setTarget.accept(0f);
                return;
            }
            float relativeX = mouseX - x - scrollBarButtonWidget.getWidth() / 2f;
            relativeX = Math.max(0, Math.min(relativeX, scrollAreaWidth));

            float scrollPercent = relativeX / scrollAreaWidth;
            setTarget.accept(scrollPercent * maxOffset);
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            currentMouseX = mouseX;
            ui.drawSliderBackground(x, y, width, height);

            float maxOffset = getMax.get();
            int buttonWidth = maxOffset == 0 ? width : Math.max(40, (int) (width * (width / (width + maxOffset))));
            int scrollAreaWidth = width - buttonWidth;

            if (scrollBarButtonWidget.isHold) {
                setOffset((int) (mouseX * ui.getScaleFactor()), maxOffset, scrollAreaWidth);
                setActual.accept(getTarget.get());
            }

            int xPos = maxOffset == 0 ? x : (int) (x + scrollAreaWidth * Math.min((getActual.get() / maxOffset), 1));
            scrollBarButtonWidget.setBounds(xPos, y, buttonWidth, height);
        }

        @Override
        protected boolean onClick(int button) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            float maxOffset = getMax.get();
            int buttonWidth = Math.max(40, (int) (width * (width / (width + maxOffset))));
            int scrollAreaWidth = width - buttonWidth;

            if (scrollBarButtonWidget.isHovered()) scrollBarButtonWidget.isHold = true;
            setOffset((int) (currentMouseX * ui.getScaleFactor()), maxOffset, scrollAreaWidth);
            return false;
        }

        @Override
        public boolean mouseReleased(double mx, double my, int button) {
            scrollBarButtonWidget.mouseReleased(mx, my, button);
            return true;
        }

        private static class HorizontalScrollBarButtonWidget extends Widget {
            public boolean isHold;

            public HorizontalScrollBarButtonWidget() {
                super(0, 0, 0, 0);
                isHold = false;
            }

            @Override
            protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
                ui.drawButton(x, y, width, height, hovered || isHold);
            }

            @Override
            protected boolean onClick(int button) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                isHold = true;
                return true;
            }

            @Override
            public boolean mouseReleased(double mx, double my, int button) {
                isHold = false;
                return true;
            }
        }
    }
}