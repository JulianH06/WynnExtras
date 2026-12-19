package julianh06.wynnextras.features.profileviewer.tabs;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.leaderboardviewer.LV;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.Identifier;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class RankingsTabWidget extends PVScreen.TabWidget {
    static Identifier miningTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/mining.png");
    static Identifier woodcuttingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/woodcutting.png");
    static Identifier farmingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/farming.png");
    static Identifier fishingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/fishing.png");
    static Identifier armouringTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/armouring.png");
    static Identifier tailoringTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/tailoring.png");
    static Identifier weaponsmithingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/weaponsmithing.png");
    static Identifier woodworkingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/woodworking.png");
    static Identifier jewelingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/jeweling.png");
    static Identifier alchemismTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/alchemism.png");
    static Identifier scribingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/scribing.png");
    static Identifier cookingTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/cooking.png");
    static Identifier warsCompletionTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/warscompletion.png");
    static Identifier playerContentTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/playercontent.png");
    static Identifier globalPlayerContent = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/globalplayercontent.png");
    static Identifier combatLevelTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/combatlevel.png");
    static Identifier totalLevelTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/totallevel.png");
    static Identifier professionLevelTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/professionlevel.png");
    static Identifier rankingBackgroundTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackground.png");
    static Identifier rankingBackgroundWideTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackgroundwide.png");
    static Identifier rankingBackgroundTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackground_dark.png");
    static Identifier rankingBackgroundWideTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/rankingbackgroundwide_dark.png");
    private final List<RankingLinkWidget> rankingLinks = new ArrayList<>();

    public RankingsTabWidget() {
        super(0, 0, 0, 0);
        for (int i = 0; i <= 18; i++) {
            if (i == 15) continue;
            String globalId = getGlobalLeaderboardId(i);
            if (globalId == null) continue;
            RankingLinkWidget globalLink = new RankingLinkWidget(i, globalId, false);
            rankingLinks.add(globalLink);
            addChild(globalLink);
            if (i >= 16) {
                RankingLinkWidget soloLink = new RankingLinkWidget(i, getSoloLeaderboardId(i), true);
                rankingLinks.add(soloLink);
                addChild(soloLink);
            }
        }
    }

    @Override
    protected void updateValues() {
        boolean rankingsVisible = PV.currentPlayerData != null
                && PV.currentPlayerData.getRanking() != null
                && !PV.currentPlayerData.getRanking().isEmpty();
        for (RankingLinkWidget link : rankingLinks) {
            link.setVisible(rankingsVisible);
            int cardX = getCardX(link.index);
            int cardY = y + 30 + 138 * Math.floorDiv(link.index, 4);
            int cardWidth = link.index < 12 ? 420 : 567;
            if (link.index >= 16) {
                link.setBounds(cardX, cardY + (link.solo ? 68 : 8), cardWidth, link.solo ? 50 : 60);
            } else {
                link.setBounds(cardX, cardY, cardWidth, 126);
            }
        }
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(PV.currentPlayerData == null) return;
        Map<String, Long> rankings = PV.currentPlayerData.getRanking();
        if(rankings == null || rankings.isEmpty()) {
            ui.drawCenteredText("This player has their rankings private.", x + 900, y + 345, CustomColor.fromHexString("FF0000"), 5f);

            int apiKeyInfoY = y + 385;
            for(String line : PV.getApiKeyInfo()) {
                ui.drawCenteredText(line, x + 900, apiKeyInfoY, CustomColor.fromHexString("FF0000"));
                apiKeyInfoY += 30;
            }
            return;
        }

        for(int i = 0; i < 20; i++) {
            if(i == 15) continue;
            if(i > 18) continue;
            int xPos = x + 30 + (435 * (i % 4));
            int yPos = y + 30 + (138 * Math.floorDiv(i, 4));

            Identifier texture = switch (i) {
                case 0 -> fishingTexture;
                case 1 -> woodcuttingTexture;
                case 2 -> miningTexture;
                case 3 -> farmingTexture;
                case 4 -> scribingTexture;
                case 5 -> jewelingTexture;
                case 6 -> alchemismTexture;
                case 7 -> cookingTexture;
                case 8 -> weaponsmithingTexture;
                case 9 -> tailoringTexture;
                case 10 -> woodworkingTexture;
                case 11 -> armouringTexture;
                case 12 -> warsCompletionTexture;
                case 13 -> playerContentTexture;
                case 14 -> globalPlayerContent;
                case 16 -> combatLevelTexture;
                case 17 -> totalLevelTexture;
                case 18 -> professionLevelTexture;
                default -> null;
            };

            String text = switch (i) {
                case 0 -> "Fishing";
                case 1 -> "Woodcutting";
                case 2 -> "Mining";
                case 3 -> "Farming";
                case 4 -> "Scribing";
                case 5 -> "Jeweling";
                case 6 -> "Alchemism";
                case 7 -> "Cooking";
                case 8 -> "Weaponsmithing";
                case 9 -> "Tailoring";
                case 10 -> "Woodworking";
                case 11 -> "Armouring";
                case 12 -> "Wars completed";
                case 13 -> "Player content completion";
                case 14 -> "Global content completion";
                case 16 -> "Combat level";
                case 17 -> "Total level";
                case 18 -> "Profession level";
                default -> null;
            };

            Long globalPlacement = switch (i) {
                case 0 -> rankings.get("fishingLevel");
                case 1 -> rankings.get("woodcuttingLevel");
                case 2 -> rankings.get("miningLevel");
                case 3 -> rankings.get("farmingLevel");
                case 4 -> rankings.get("scribingLevel");
                case 5 -> rankings.get("jewelingLevel");
                case 6 -> rankings.get("alchemismLevel");
                case 7 -> rankings.get("cookingLevel");
                case 8 -> rankings.get("weaponsmithingLevel");
                case 9 -> rankings.get("tailoringLevel");
                case 10 -> rankings.get("woodworkingLevel");
                case 11 -> rankings.get("armouringLevel");
                case 12 -> rankings.get("warsCompletion");
                case 13 -> rankings.get("playerContent");
                case 14 -> rankings.get("globalPlayerContent");
                case 16 -> rankings.get("combatGlobalLevel");
                case 17 -> rankings.get("totalGlobalLevel");
                case 18 -> rankings.get("professionsGlobalLevel");
                default -> null;
            };

            Long soloPlacement = switch (i) {
                case 16 -> rankings.get("combatSoloLevel");
                case 17 -> rankings.get("totalSoloLevel");
                case 18 -> rankings.get("professionsSoloLevel");
                default -> null;
            };

            DecimalFormat formatter = new DecimalFormat("#,###");

            String globalPlacementString;
            String soloPlacementString;

            if(globalPlacement == null) {
                globalPlacement = -1L;
                globalPlacementString = "???";
            } else {
                globalPlacementString = formatter.format(globalPlacement);
            }

            if(soloPlacement == null) {
                soloPlacement = -1L;
                soloPlacementString = "???";
            } else {
                soloPlacementString = formatter.format(soloPlacement);
            }


            CustomColor textColor = CustomColor.fromHexString("FFFFFF");
            if(!WynnExtrasConfig.INSTANCE.removeChroma && ((globalPlacement <= 100 && globalPlacement > 0) || (soloPlacement <= 100 && soloPlacement > 0))) {
                textColor = CustomColor.RAINBOW;
            }

            if(i < 12) {
                PVScreen.DarkModeToggleWidget.drawImageWithFade(rankingBackgroundTextureDark, rankingBackgroundTexture, xPos, yPos, 420, 126, ui);

                ui.drawImage(texture, xPos + 12, yPos + 18, 90, 90);
                ui.drawText(text, xPos + 111, yPos + 36, textColor);
                ui.drawText("#" + globalPlacementString, xPos + 111, yPos + 66, textColor);
            } else if(i < 16){
                xPos += (144 * (i % 3));
                PVScreen.DarkModeToggleWidget.drawImageWithFade(rankingBackgroundWideTextureDark, rankingBackgroundWideTexture, xPos, yPos, 567, 126, ui);

                ui.drawImage(texture, xPos + 12, yPos + 18, 90, 90);
                ui.drawText(text, xPos + 111f, yPos + 36f, textColor);
                ui.drawText("#" + globalPlacementString, xPos + 111f, yPos + 66f, textColor);
            } else {
                xPos += (144 * ((i - 1) % 3));
                PVScreen.DarkModeToggleWidget.drawImageWithFade(rankingBackgroundWideTextureDark, rankingBackgroundWideTexture, xPos, yPos, 567, 126, ui);

                ui.drawImage(texture, xPos + 12, yPos + 18, 90, 90);
                ui.drawText(text, xPos + 111f, yPos + 21f, textColor);
                ui.drawText("#" + globalPlacementString, xPos + 111f, yPos + 51f, textColor);
                ui.drawText("Solo #" + soloPlacementString, xPos + 111f, yPos + 81f, textColor);
            }
        }
    }

    private int getCardX(int index) {
        int cardX = x + 30 + 435 * (index % 4);
        if (index < 12) return cardX;
        if (index < 16) return cardX + 144 * (index % 3);
        return cardX + 144 * ((index - 1) % 3);
    }

    private static String getGlobalLeaderboardId(int index) {
        return switch (index) {
            case 0 -> "fishingLevel";
            case 1 -> "woodcuttingLevel";
            case 2 -> "miningLevel";
            case 3 -> "farmingLevel";
            case 4 -> "scribingLevel";
            case 5 -> "jewelingLevel";
            case 6 -> "alchemismLevel";
            case 7 -> "cookingLevel";
            case 8 -> "weaponsmithingLevel";
            case 9 -> "tailoringLevel";
            case 10 -> "woodworkingLevel";
            case 11 -> "armouringLevel";
            case 12 -> "warsCompletion";
            case 13 -> "playerContent";
            case 14 -> "globalPlayerContent";
            case 16 -> "combatGlobalLevel";
            case 17 -> "totalGlobalLevel";
            case 18 -> "professionsGlobalLevel";
            default -> null;
        };
    }

    private static String getSoloLeaderboardId(int index) {
        return switch (index) {
            case 16 -> "combatSoloLevel";
            case 17 -> "totalSoloLevel";
            case 18 -> "professionsSoloLevel";
            default -> null;
        };
    }

    private static class RankingLinkWidget extends Widget {
        private final int index;
        private final String leaderboardId;
        private final boolean solo;

        private RankingLinkWidget(int index, String leaderboardId, boolean solo) {
            this.index = index;
            this.leaderboardId = leaderboardId;
            this.solo = solo;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        }

        @Override
        protected boolean onClick(int button) {
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            LV.open(leaderboardId);
            return true;
        }
    }
}
