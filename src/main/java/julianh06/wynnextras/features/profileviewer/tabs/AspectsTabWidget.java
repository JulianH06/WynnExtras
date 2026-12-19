package julianh06.wynnextras.features.profileviewer.tabs;

import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.compat.wynntils.WynntilsCompat;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.features.aspects.AspectUtils;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.utils.WynncraftApiHandler;
import julianh06.wynnextras.utils.ItemHighlightRenderer;
import julianh06.wynnextras.features.profileviewer.data.ApiAspect;
import julianh06.wynnextras.features.profileviewer.data.Aspect;
import julianh06.wynnextras.features.profileviewer.data.User;
import julianh06.wynnextras.utils.UI.UIUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import static julianh06.wynnextras.features.profileviewer.PV.openedAspectPage;

public class AspectsTabWidget extends PVScreen.TabWidget{
    static Identifier xpbarborder = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/guildviewer/xpbarborder.png");
    static Identifier xpbarborder_dark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/guildviewer/xpbarborder_dark.png");
    static Identifier xpbarbackground = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/guildviewer/xpbarbackground.png");
    static Identifier xpbarbackground_dark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/guildviewer/xpbarbackground_dark.png");
    static Identifier xpbarprogress = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/guildviewer/xpbarprogress.png");

    static Identifier rankingBackgroundWideTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackgroundwide_dark.png");
    static Identifier rankingBackgroundWideTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackgroundwide.png");

    static Identifier dungeonBackgroundTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/aspecttabbackground.png");
    static Identifier dungeonBackgroundTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/aspecttabbackground_dark.png");

    private static ItemStack currentHovered;
    private static final float WYNNTILS_ITEM_BACKGROUND_SIZE = 180f;
    private static final float STANDALONE_ITEM_BACKGROUND_SIZE = 110f;
    private static final CustomColor LOCKED_ASPECT_TINT = new CustomColor(0, 0, 0, 96);

    public static User currentPlayerAspectData;
    public static WynncraftApiHandler.FetchStatus fetchStatus;
    private static Page currentPage;

    private boolean createdPageWidgets = false;
    private List<AspectsTabPageButton> pageWidgets = new ArrayList<>();
    private List<AspectWidget> aspectWidgets = new ArrayList<>();

    private InfoWidget infoWidget = null;


    public enum Page {Overview, Warrior, Shaman, Mage, Archer, Assassin}

    public AspectsTabWidget() {
        super(0, 0, 0, 0);
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        currentHovered = null;
        if (PV.currentPlayerData == null) return;

        if (!openedAspectPage) {
            openedAspectPage = true;
            ItemHighlightRenderer.refreshWynntilsHighlightTexture();
            currentPlayerAspectData = null;
            fetchStatus = null;
            currentPage = Page.Overview;

            if(PV.currentPlayerData.getUuid() == null) return;

            WynncraftApiHandler.fetchPlayerAspectData(PV.currentPlayerData.getUuid().toString())
                    .thenAccept(result -> {
                        if (result == null) return;

                        if (result.status() != null) {
                            if (result.status() == WynncraftApiHandler.FetchStatus.OK)
                                currentPlayerAspectData = result.user();
                            fetchStatus = result.status();
                        }
                    })
                    .exceptionally(ex -> {
                        WynnExtras.LOGGER.error("Unexpected error: " + ex.getMessage());
                        return null;
                    });
        }

        if (fetchStatus == null) {
            ui.drawCenteredText("Loading aspects...", x + 900, y + 365, CustomColor.fromHexString("FFFF00"), 4f);
            return;
        }

        switch (fetchStatus) {
            case DISABLED -> {
                ui.drawCenteredText("Fetching aspects is disabled in settings.", x + 900, y + 365, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case NOKEYSET -> {
                ui.drawCenteredText("You need to set your api-key to use this feature.", x + 900, y + 350, CustomColor.fromHexString("FF0000"), 4f);
                ui.drawCenteredText("Run \"/we apikey\" for more information.", x + 900, y + 390, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case FORBIDDEN -> {
                ui.drawCenteredText("You need to upload your own aspects first to view other peoples aspects.", x + 900, y + 350, CustomColor.fromHexString("FF0000"), 4f);
                ui.drawCenteredText("Run \"/we ScanAspects\" to upload your Aspects.", x + 900, y + 390, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case UNAUTHORIZED -> {
                ui.drawCenteredText("The api-key you have set is not connected to your minecraft account.", x + 900, y + 350, CustomColor.fromHexString("FF0000"), 4f);
                ui.drawCenteredText("Run \"/we apikey\" for more information.", x + 900, y + 390, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case NOT_FOUND -> {
                ui.drawCenteredText("No data found for this player!", x + 900, y + 365, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case SERVER_UNREACHABLE -> {
                ui.drawCenteredText("Server unreachable. Try again later.", x + 900, y + 365, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
            case SERVER_ERROR -> {
                ui.drawCenteredText("Server error occurred!", x + 900, y + 365, CustomColor.fromHexString("FF0000"), 4f);
                return;
            }
        }

        if (currentPlayerAspectData == null) {
            ui.drawCenteredText("No data found for this player!", x + 900, y + 365, CustomColor.fromHexString("FF0000"), 4f);
            return;
        }

        List<ApiAspect> aspects = new ArrayList<>(WynncraftApiHandler.fetchAllAspects());
        if(aspects.isEmpty()) {
            ui.drawCenteredText("Loading aspects...", x + 900, y + 365, CustomColor.fromHexString("FFFF00"), 4f);
            return;
        }

        List<ApiAspect> mythicAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRarity().equals("mythic")) {
                mythicAspects.add(aspect);
            }
        }

        List<ApiAspect> fabledAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRarity().equals("fabled")) {
                fabledAspects.add(aspect);
            }
        }

        List<ApiAspect> legendaryAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRarity().equals("legendary")) {
                legendaryAspects.add(aspect);
            }
        }

        List<ApiAspect> warriorAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRequiredClass().equals("warrior")) {
                warriorAspects.add(aspect);
            }
        }

        List<ApiAspect> shamanAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRequiredClass().equals("shaman")) {
                shamanAspects.add(aspect);
            }
        }

        List<ApiAspect> mageAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRequiredClass().equals("mage")) {
                mageAspects.add(aspect);
            }
        }

        List<ApiAspect> archerAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRequiredClass().equals("archer")) {
                archerAspects.add(aspect);
            }
        }

        List<ApiAspect> assassinAspects = new ArrayList<>();
        for(ApiAspect aspect : aspects) {
            if(aspect.getRequiredClass().equals("assassin")) {
                assassinAspects.add(aspect);
            }
        }

        if(!createdPageWidgets) {
            pageWidgets.clear();
            clearChildren();

            for (Page entry : Page.values()) {
                pageWidgets.add(new AspectsTabPageButton(entry));
            }

            children.addAll(pageWidgets);

            createdPageWidgets = true;
        }

        for (AspectsTabPageButton pageWidget : pageWidgets) {
            int entryX = x + 10 + 300 * pageWidget.page.ordinal();
            int entryY = y + 15;
            pageWidget.setBounds(entryX, entryY,280, 100);
        }

        switch (currentPage) {
            case Overview -> {
                int i = 0;
                int maxMythic = 0;
                int maxFabled = 0;
                int maxLegendary = 0;
                int maxTotal = 0;

                for(ApiAspect aspect : aspects) {
                    for(Aspect playerAspect : currentPlayerAspectData.getAspects()) {
                        if(!playerAspect.getName().equals(aspect.getName())) continue;
                        if(aspect.getRarity().equals("mythic")) {
                            if(playerAspect.getAmount() >= 15) {
                                maxMythic++;
                                maxTotal++;
                                break;
                            }
                        }
                        if(aspect.getRarity().equals("fabled")) {
                            if(playerAspect.getAmount() >= 75) {
                                maxFabled++;
                                maxTotal++;
                                break;
                            }
                        }
                        if(aspect.getRarity().equals("legendary")) {
                            if(playerAspect.getAmount() >= 150) {
                                maxLegendary++;
                                maxTotal++;
                                break;
                            }
                        }
                    }
                }

                ui.drawCenteredText("Unlocked: " + currentPlayerAspectData.getAspects().size() + "/" + aspects.size(), x + 420, y + 160, CustomColor.fromHexString("FFFFFF"), 5f);
                drawProgressBar(x + 40, y + 190, 800,80, 5f, (float) currentPlayerAspectData.getAspects().size() / aspects.size(), ctx, ui);

                ui.drawCenteredText("Total Maxed: " + maxTotal + "/" + aspects.size(), x + 420, y + 340, CustomColor.fromHexString("FFFFFF"), 5f);
                drawProgressBar(x + 40, y + 380, 800,80, 5f, (float) maxTotal / aspects.size(), ctx, ui);

                if(PV.currentPlayerData.getGlobalData() != null) {
                    PVScreen.DarkModeToggleWidget.drawImageWithFade(rankingBackgroundWideTextureDark, rankingBackgroundWideTexture,  x + 40, y + 510, 800, 160, ui);

                    ui.drawCenteredText("Total Raid Completions: " + PV.currentPlayerData.getGlobalData().getRaids().getTotal(), x + 440, y + 590, CustomColor.fromHexString("FFFFFF"), 5f);
                }

                ui.drawCenteredText("Maxed Mythic Aspects: " + maxMythic + "/" + mythicAspects.size(), x + 960 + 400, y + 160, CustomColor.fromHexString("FFFFFF"), 5f);
                drawProgressBar(x + 60 + width / 2, y + 190, 800,80, 5f, (float) maxMythic / mythicAspects.size(), ctx, ui);

                ui.drawCenteredText("Maxed Fabled Aspects: " + maxFabled + "/" + fabledAspects.size(), x + 960 + 400, y + 340, CustomColor.fromHexString("FFFFFF"), 5f);
                drawProgressBar(x + 60 + width / 2, y + 380, 800,80, 5f, (float) maxFabled / fabledAspects.size(), ctx, ui);

                ui.drawCenteredText("Maxed Legendary Aspects: " + maxLegendary + "/" + legendaryAspects.size(), x + 960 + 400, y + 530, CustomColor.fromHexString("FFFFFF"), 4.5f);
                drawProgressBar(x + 60 + width / 2, y + 570, 800,80, 5f, (float) maxLegendary / legendaryAspects.size(), ctx, ui);

                if(infoWidget == null) {
                    infoWidget = new InfoWidget(currentPlayerAspectData.getUpdatedAt());
                }

                infoWidget.setBounds(x + width - 80, y + height - 80, 50, 50);
                infoWidget.draw(ctx, mouseX, mouseY, tickDelta, ui);
            }
            default -> {
                PVScreen.DarkModeToggleWidget.drawImageWithFade(dungeonBackgroundTextureDark, dungeonBackgroundTexture,  x + 30, y + 87, 1740, 633, ui);

                List<ApiAspect> sorted = new ArrayList<>(List.copyOf(aspects));

                Map<String, Integer> rarityOrder = Map.of(
                        "mythic", 0,
                        "fabled", 1,
                        "legendary", 2
                );

                AtomicReference<ApiAspect> stellar = new AtomicReference<>();

                sorted.sort(
                        Comparator.comparing((ApiAspect a) -> {
                            String rarity = a.getRarity() == null ? "" : a.getRarity().trim().toLowerCase();
                            if(a.getName().equals("Aspect of the Stellar Flurry"))
                                stellar.set(a);

                            return rarityOrder.getOrDefault(rarity, Integer.MAX_VALUE);
                        }).thenComparing(ApiAspect::getName, String.CASE_INSENSITIVE_ORDER)
                );

                if(stellar.get() != null) {
                    sorted.remove(stellar.get());
                    sorted.add(stellar.get());
                    //the assassin stellar aspect is not sorted correctly, i dont know why so i just move it to the end
                }

                if(aspectWidgets.isEmpty()) {
                    int i = 0;
                    for(ApiAspect aspect : sorted) {
                        Aspect playerAspect = null;
                        for(Aspect a : currentPlayerAspectData.getAspects()) {
                            if(aspect.getName().equals(a.getName())) {
                                playerAspect = a;
                                break;
                            }
                        }
                        AspectWidget aspectWidget = new AspectWidget(aspect, playerAspect, warriorAspects, shamanAspects, mageAspects, archerAspects, assassinAspects);
                        aspectWidgets.add(aspectWidget);
                        i++;
                    }
                }

                int i = 0;
                int widgetIndex = 0;
                for(ApiAspect aspect : sorted) {
                    if(!aspect.getRequiredClass().equals(currentPage.toString().toLowerCase())) {
                        widgetIndex++;
                        continue;
                    }
                    int amount = getAspectAmountForClass(currentPage, warriorAspects, shamanAspects, mageAspects, archerAspects, assassinAspects);

                    int xPos;
                    if(amount % 2 == 0) {
                        xPos = 120 * (i % (amount / 2));
                    } else {
                        if(i < amount / 2f) {
                            xPos = 120 * (i % ((amount + 1) / 2)) - 60;
                        } else {
                            xPos = 120 * (i % (amount / 2));
                        }
                    }
                    int yPos = 315 * Math.floorDiv(i, (amount + 1) / 2);

                    aspectWidgets.get(widgetIndex).setBounds(
                            x + width / 2 - 59 * (amount / 2) + xPos,
                            y + yPos + 240,
                            100,
                            100
                    );

                    aspectWidgets.get(widgetIndex).draw(ctx, mouseX, mouseY, tickDelta, ui);

                    i++;
                    widgetIndex++;
                }
            }
        }

        if(currentHovered == null) return;

        ctx.pose().pushMatrix();
        ctx.pose().scale((float)(1.0 / PVScreen.currentMatrixScale), (float)(1.0 / PVScreen.currentMatrixScale));
        ctx.setComponentTooltipForNextFrame(Minecraft.getInstance().font, currentHovered.getTooltipLines(Item.TooltipContext.EMPTY, MinecraftUtils.player(), TooltipFlag.NORMAL),
                (int)(mouseX * PVScreen.currentMatrixScale), (int)(mouseY * PVScreen.currentMatrixScale));
        ctx.pose().popMatrix();
    }

    private static int getAspectAmountForClass(Page page, List<ApiAspect> warriorAspects, List<ApiAspect> shamanAspects, List<ApiAspect> mageAspects, List<ApiAspect> archerAspects, List<ApiAspect> assassinAspects) {
        return switch (page) {
            case Warrior -> warriorAspects.size();
            case Shaman -> shamanAspects.size();
            case Mage -> mageAspects.size();
            case Archer -> archerAspects.size();
            case Assassin -> assassinAspects.size();
            default -> 0;
        };
    }

    private static void drawProgressBar(int x, int y, int width, int height, float textScale, float progress, GuiGraphicsExtractor ctx, UIUtils ui) {
        PVScreen.DarkModeToggleWidget.drawImageWithFade(xpbarbackground_dark, xpbarbackground,  x, y, width, height, ui);

        ctx.enableScissor((int) ui.sx(x), (int) ui.sy(y), (int) ui.sx(x + width * (progress)), (int) ui.sy(y + height));
        ui.drawImage(xpbarprogress, x, y, width, height);
        ctx.disableScissor();

        PVScreen.DarkModeToggleWidget.drawImageWithFade(xpbarborder_dark, xpbarborder,  x, y, width, height, ui);
        ui.drawCenteredText(String.format("%.2f%%", progress * 100), x + width / 2f, y + height / 2f + 2, CustomColor.fromHexString("FFFFFF"), textScale);
    }


    public static boolean isMaxed(Aspect aspect) {
        switch (aspect.getRarity()) {
            case "Mythic" -> {
                return aspect.getAmount() >= 15;
            }
            case "Fabled" -> {
                return aspect.getAmount() >= 75;
            }
            case "Legendary" -> {
                return aspect.getAmount() >= 150;
            }
            default -> {
                return false;
            }
        }
    }

    private static class AspectsTabPageButton extends Widget {
        static Identifier classBackgroundTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/classbackgroundinactive.png");
        static Identifier classBackgroundTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/classbackgroundinactive_dark.png");
        static Identifier classBackgroundTextureHovered = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/classbackgroundhovered.png");
        static Identifier classBackgroundTextureHoveredDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/classbackgroundhovered_dark.png");
        Page page;
        private final Runnable action;

        public AspectsTabPageButton(Page page) {
            super(0, 0, 0, 0);
            this.page = page;
            this.action = () -> {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                currentPage = page;
            };
        }

        @Override
        protected boolean onClick(int button) {
            if (!isEnabled()) return false;
            if (action != null) action.run();
            return true;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            float fade = PVScreen.DarkModeToggleWidget.fade;
            if(hovered) {
                ui.drawImage(classBackgroundTextureHovered, x, y, width, height, 0, 10, 130, 44, 130, 54, 1f - fade);
                ui.drawImage(classBackgroundTextureHoveredDark, x, y, width, height, 0, 10, 130, 44, 130, 54, fade);
            } else {
                ui.drawImage(classBackgroundTexture, x, y, width, height, 0, 10, 130, 44, 130, 54, 1f - fade);
                ui.drawImage(classBackgroundTextureDark, x, y, width, height, 0, 10, 130, 44, 130, 54, fade);
            }

            CustomColor textColor = currentPage == page ? CustomColor.fromHexString("FFFF00") : CustomColor.fromHexString("FFFFFF");
            ui.drawCenteredText(page.name(), x + width / 2f, y + height / 2f, textColor, 4f);
        }
    }

    private static class AspectWidget extends Widget {
        ApiAspect aspect;
        int i;
        List<ApiAspect> warriorAspects;
        List<ApiAspect> shamanAspects;
        List<ApiAspect> mageAspects;
        List<ApiAspect> archerAspects;
        List<ApiAspect> assassinAspects;
        Aspect playerAspect;

        public AspectWidget(ApiAspect aspect, Aspect playerAspect, List<ApiAspect> warriorAspects, List<ApiAspect> shamanAspects, List<ApiAspect> mageAspects, List<ApiAspect> archerAspects, List<ApiAspect> assassinAspects) {
            super(0, 0, 0, 0);
            this.aspect = aspect;
            this.playerAspect = playerAspect;
            this.warriorAspects = warriorAspects;
            this.shamanAspects = shamanAspects;
            this.mageAspects = mageAspects;
            this.archerAspects = archerAspects;
            this.assassinAspects = assassinAspects;
        }

        public void setI(int i) {
            this.i = i;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            if(aspect == null) return;
            if(!aspect.getRequiredClass().equals(currentPage.toString().toLowerCase())) {
                return;
            }

            CustomColor color = CustomColor.NONE;

            int neededForNextLevel = 0;
            int amount = 0;
            int tierInt = 1;
            String progress = "Not unlocked";
            String tier = "";
            if(playerAspect != null) {
                amount = playerAspect.getAmount();
                progress = String.valueOf(playerAspect.getAmount());

                if (aspect.getRarity().equals("mythic")) {
                    if (playerAspect.getAmount() >= 15) {
                        progress = "MAX";
                        tierInt = 3;
                    } else if (playerAspect.getAmount() >= 5) {
                        tierInt = 2;
                        tier = "Tier II";
                        amount -= 5;
                        neededForNextLevel = 10;
                    } else if (playerAspect.getAmount() >= 1) {
                        tierInt = 1;
                        tier = "Tier I";
                        amount -= 1;
                        neededForNextLevel = 4;
                    }
                }
                if (aspect.getRarity().equals("fabled")) {
                    if (playerAspect.getAmount() >= 75) {
                        tierInt = 3;
                        progress = "MAX";
                    } else if (playerAspect.getAmount() >= 15) {
                        tierInt = 2;
                        tier = "Tier II";
                        amount -= 15;
                        neededForNextLevel = 60;
                    } else if (playerAspect.getAmount() >= 1) {
                        tierInt = 1;
                        tier = "Tier I";
                        amount -= 1;
                        neededForNextLevel = 14;
                    }
                }
                if (aspect.getRarity().equals("legendary")) {
                    if (playerAspect.getAmount() >= 150) {
                        tierInt = 4;
                        progress = "MAX";
                    } else if (playerAspect.getAmount() >= 30) {
                        tierInt = 3;
                        tier = "Tier III";
                        amount -= 30;
                        neededForNextLevel = 120;
                    } else if (playerAspect.getAmount() >= 5) {
                        tierInt = 2;
                        tier = "Tier II";
                        amount -= 5;
                        neededForNextLevel = 25;
                    } else if (playerAspect.getAmount() >= 1) {
                        tierInt = 1;
                        tier = "Tier I";
                        amount -= 1;
                        neededForNextLevel = 4;
                    }
                }
            }
            if (aspect.getRarity().equals("mythic")) {
                color = CustomColor.fromHexString("AA00AA");
            }
            if (aspect.getRarity().equals("fabled")) {
                color = CustomColor.fromHexString("FF5555");
            }
            if (aspect.getRarity().equals("legendary")) {
                color = CustomColor.fromHexString("55FFFF");
            }

            if (!Objects.equals(color, CustomColor.NONE)) {
                drawItemBackground(ctx, color);
            }
            ItemStack stack;

            if(playerAspect == null) stack = AspectUtils.toItemStack(aspect, false, 1);
            else {
                stack = AspectUtils.toItemStack(aspect, isMaxed(playerAspect), tierInt);
                try {
                    stack.set(DataComponents.CUSTOM_NAME, Component.nullToEmpty(stack.getCustomName().getString() + " [Tier " + tierInt + "]"));
                } catch (Exception ignored) {}
            }

            ctx.pose().pushMatrix();
            ctx.pose().scale(5 / ui.getScaleFactorF(), 5 / ui.getScaleFactorF());
            ctx.item(stack, x / 5 + 3, y / 5 + 2);
            ctx.pose().popMatrix();

            if(playerAspect == null || playerAspect.getAmount() <= 1) {
                drawItemBackground(ctx, LOCKED_ASPECT_TINT);
                ui.drawCenteredText("Not", x + 50, y, CustomColor.fromHexString("808080"));
                ui.drawCenteredText("Unlocked", x + 50, y + 100, CustomColor.fromHexString("808080"), 2.5f);
            } else {
                ui.drawCenteredText(tier, x + 50, y - 25);
                ui.drawCenteredText((!progress.equals("MAX") ? String.valueOf(amount) : progress) + (!progress.equals("MAX") ? "/" + neededForNextLevel : ""), x + 50, y + 120);
            }

            if(hovered) {
                currentHovered = stack;
            }
        }

        private void drawItemBackground(GuiGraphicsExtractor ctx, CustomColor color) {
            float scale = ui.getScaleFactorF();

            if (WynntilsCompat.isLoaded()) {
                float backgroundX = (x + (width - WYNNTILS_ITEM_BACKGROUND_SIZE) / 2f) / scale;
                float backgroundY = (y + (height - WYNNTILS_ITEM_BACKGROUND_SIZE) / 2f) / scale;
                float backgroundSize = WYNNTILS_ITEM_BACKGROUND_SIZE / scale;
                ItemHighlightRenderer.drawWynntilsHighlightTexture(
                        ctx, color,
                        backgroundX, backgroundY, backgroundSize, backgroundSize);
                return;
            }

            float backgroundX = (x + (width - STANDALONE_ITEM_BACKGROUND_SIZE) / 2f) / scale;
            float backgroundY = (y + (height - STANDALONE_ITEM_BACKGROUND_SIZE) / 2f) / scale;
            float backgroundSize = STANDALONE_ITEM_BACKGROUND_SIZE / scale;
            ItemHighlightRenderer.drawStandaloneHighlight(
                    ctx, color,
                    backgroundX, backgroundY, backgroundSize, backgroundSize);
        }
    }

    private static class InfoWidget extends Widget {
        static Identifier infoIcon = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/infoicon.png");
        static Identifier infoIconDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/infoicon_dark.png");

        Long lastUpdatedTimestamp;
        DateTimeFormatter formatter;

        public InfoWidget(Long lastUpdatedTimestamp) {
            super(0, 0, 0, 0);
            this.lastUpdatedTimestamp = lastUpdatedTimestamp;
            formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(Locale.getDefault()).withZone(ZoneId.systemDefault());
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(infoIconDark, infoIcon, x, y, width, height, ui);

            if(hovered) {
                String formatted = formatter.format(Instant.ofEpochMilli(lastUpdatedTimestamp));
                ctx.pose().pushMatrix();
                ctx.pose().scale((float)(1.0 / PVScreen.currentMatrixScale), (float)(1.0 / PVScreen.currentMatrixScale));
                ctx.setComponentTooltipForNextFrame(Minecraft.getInstance().font, List.of(Component.nullToEmpty("Last updated at"), Component.nullToEmpty(formatted)),
                        (int)(mouseX * PVScreen.currentMatrixScale), (int)(mouseY * PVScreen.currentMatrixScale));
                ctx.pose().popMatrix();
            }
        }
    }
}
