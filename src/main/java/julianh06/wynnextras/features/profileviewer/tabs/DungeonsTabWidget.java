package julianh06.wynnextras.features.profileviewer.tabs;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.features.profileviewer.data.Dungeons;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.text.DecimalFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static julianh06.wynnextras.features.profileviewer.PVScreen.*;

public class DungeonsTabWidget extends PVScreen.TabWidget {
    static Identifier dungeonKeyTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/dungeonkey.png");
    static Identifier corruptedDungeonKeyTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/corrupteddungeonkey.png");
    static Identifier dungeonBackgroundTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/dungeonpagebackground.png");
    static Identifier dungeonBackgroundTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/dungeonpagebackground_dark.png");
    static Identifier decrepitSewersTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/decrepitsewers.png");
    static Identifier infestedPitTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/infestedpit.png");
    static Identifier underworldCryptTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/underworldcrypt.png");
    static Identifier timelostSanctumTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/timelostsanctum.png");
    static Identifier sandSweptTombTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/sandswepttomb.png");
    static Identifier iceBarrowsTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/icebarrows.png");
    static Identifier undergrowthRuinsTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/undergrowthruins.png");
    static Identifier galleonsGraveyardTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/galleonsgraveyard.png");
    static Identifier fallenFactoryTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/fallenfactory.png");
    static Identifier eldritchOutlookTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/dungeons/eldritchoutlook.png");
    static List<Identifier> dungeonTextures = List.of(decrepitSewersTexture, infestedPitTexture, underworldCryptTexture, timelostSanctumTexture, sandSweptTombTexture, iceBarrowsTexture, undergrowthRuinsTexture, galleonsGraveyardTexture, fallenFactoryTexture, eldritchOutlookTexture);

    private InfoWidget infoWidget = null;

    public DungeonsTabWidget() {
        super(0, 0, 0, 0);
    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(PV.currentPlayerData == null) return;

        if(PV.currentPlayerData.getGlobalData() == null || PV.currentPlayerData.getGlobalData().getDungeons() == null) {
            int apiKeyInfoY = y + 385;
            for(String line : PV.getApiKeyInfo()) {
                ui.drawCenteredText(line, x + 900, apiKeyInfoY, CustomColor.fromHexString("FF0000"));
                apiKeyInfoY += 30;
            }

            ui.drawCenteredText("This player has their dungeon stats private.", x + 900, y + 345, CustomColor.fromHexString("FF0000"), 5f);
            return;
        }

        Map<String, Integer> normalComps = new HashMap<>();
        Map<String, Integer> corruptedComps = new HashMap<>();

        Dungeons dungeons;
        if(selectedCharacter == null) {
            dungeons = PV.currentPlayerData.getGlobalData().getDungeons();
        } else {
            dungeons = selectedCharacter.getDungeons();

            if(selectedCharacter.getDungeons() == null) {
                dungeons = PV.currentPlayerData.getGlobalData().getDungeons();
            }
        }

        for (Map.Entry<String, Integer> entry : dungeons.getList().entrySet()) {
            if (entry.getKey().contains("Corrupted")) {
                corruptedComps.put(entry.getKey(), entry.getValue());
            } else {
                normalComps.put(entry.getKey(), entry.getValue());
            }
        }

        PVScreen.DarkModeToggleWidget.drawImageWithFade(dungeonBackgroundTextureDark, dungeonBackgroundTexture, x + 30, y + 87, 1740, 633, ui);

        int i = 0;

        DecimalFormat formatter = new DecimalFormat("#,###");
        for(Identifier dungeon : dungeonTextures) {
            int comps = getDungeonComps(i, normalComps);
            int cComps = getCorruptedComps(i, corruptedComps);
            int dungeonX = x + 90 + 345 * (i % 5);
            int dungeonY = y + 90 + Math.floorDiv(i, 5) * 350;
            if(Math.floorDiv(i, 5) > 0) {
                ui.drawImage(dungeon, dungeonX + 30, dungeonY + 45, 180, 180);
                ui.drawCenteredText(getDungeonName(i), dungeonX + 120, dungeonY + 250, CustomColor.fromHexString("FFFFFF"), 3f);

                if(i < 8) {
                    ui.drawImage(dungeonKeyTexture, dungeonX + 60, dungeonY - 15, 60, 60);
                    ui.drawText(formatter.format(comps), dungeonX + 55, dungeonY, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 3f);

                    ui.drawImage(corruptedDungeonKeyTexture, dungeonX + 120, dungeonY - 15, 60, 60);
                    ui.drawText(formatter.format(cComps), dungeonX + 190, dungeonY, CustomColor.fromHexString("FFFFFF"));
                } else {
                    ui.drawImage(dungeonKeyTexture, dungeonX + 90, dungeonY - 15, 60, 60);
                    ui.drawText(formatter.format(comps), dungeonX + 90, dungeonY, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 3f);
                }
            } else {
                ui.drawImage(dungeon, dungeonX + 30, dungeonY + 45, 180, 180);
                ui.drawCenteredText(getDungeonName(i), dungeonX + 120, dungeonY + 30, CustomColor.fromHexString("FFFFFF"), 3f);


                if(i != 3) {
                    ui.drawImage(dungeonKeyTexture, dungeonX + 60, dungeonY + 230, 60, 60);
                    ui.drawText(formatter.format(comps), dungeonX + 55, dungeonY + 250, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 3f);

                    ui.drawImage(corruptedDungeonKeyTexture, dungeonX + 120, dungeonY + 230, 60, 60);
                    ui.drawText(formatter.format(cComps), dungeonX + 190, dungeonY + 250, CustomColor.fromHexString("FFFFFF"));
                } else {
                    ui.drawImage(dungeonKeyTexture, dungeonX + 90, dungeonY + 230, 60, 60);
                    ui.drawText(formatter.format(comps), dungeonX + 90, dungeonY+ 250, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 3f);
                }
            }
            i++;

            long TotalComps = dungeons.getTotal();
            String characterNameString;
            if(selectedCharacter != null && selectedCharacter.getRaids() != null) {
                characterNameString = " on " + getClassName(selectedCharacter) + ": ";
            } else {
                characterNameString = ": ";
            }

            ui.drawCenteredText("Total Completions" + characterNameString + formatter.format(TotalComps), x + 900, y + 45, CustomColor.fromHexString("FFFFFF"), 3.9f);
        }

        if(infoWidget == null) {
            infoWidget = new InfoWidget(getDungeonComps(10, normalComps), getCorruptedComps(8, corruptedComps));
            addChild(infoWidget);
        }

        infoWidget.setBounds(x + width - 80, y + 20, 50, 50);
    }

    private static class InfoWidget extends Widget {
        static Identifier infoIcon = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/infoicon.png");
        static Identifier infoIconDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/infoicon_dark.png");

        int comps;
        int corruptedComps;

        public InfoWidget(int comps, int corruptedComps) {
            super(0, 0, 0, 0);
            this.comps = comps;
            this.corruptedComps = corruptedComps;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            PVScreen.DarkModeToggleWidget.drawImageWithFade(infoIconDark, infoIcon, x, y, width, height, ui);

            if(hovered) {
                ctx.setComponentTooltipForNextFrame(Minecraft.getInstance().font,
                    List.of(Component.nullToEmpty("Lost Sanctuary"),
                        Component.nullToEmpty(""),
                        Component.nullToEmpty("Normal Completions: " + comps),
                        Component.nullToEmpty("Corrupted Completions: " + corruptedComps),
                        Component.nullToEmpty(""),
                        Component.nullToEmpty("§4The normal version of the Lost Sanctuary"),
                        Component.nullToEmpty("§4has been replaced with the Timelost Sanctum"),
                        Component.nullToEmpty("§4in 2023. The corrupted version has not been"),
                        Component.nullToEmpty("§4updated yet and is still playable in the forgery.")
                    ),
                    (int)(mouseX * PVScreen.currentMatrixScale), (int)(mouseY * PVScreen.currentMatrixScale));
            }
        }
    }
}
