package julianh06.wynnextras.features.profileviewer.tabs;

import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.profileviewer.PV;
import julianh06.wynnextras.features.profileviewer.PVScreen;
import julianh06.wynnextras.features.profileviewer.data.GuildRaids;
import julianh06.wynnextras.features.profileviewer.data.Raids;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.text.DecimalFormat;
import java.util.Map;

import static julianh06.wynnextras.features.profileviewer.PVScreen.getClassName;
import static julianh06.wynnextras.features.profileviewer.PVScreen.selectedCharacter;

public class RaidsTabWidget extends PVScreen.TabWidget {
    static Identifier raidBackgroundTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/raid/background.png");
    static Identifier raidBackgroundTextureDark = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/raid/background_dark.png");

    static Identifier raidBackgroundTextureLong = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/raid/background_long.png");
    static Identifier raidBackgroundTextureDarkLong = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/raid/background_long_dark.png");


    static Identifier NOTGTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/notg.png");
    static Identifier NOLTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/nol.png");
    static Identifier TCCTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/tcc.png");
    static Identifier TNATexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/tna.png");
    static Identifier TWPTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/profileviewer/rankingicons/twp.png");

    public RaidsTabWidget() {
        super(0, 0, 0, 0);

        typeSwitcher = new TypeSwitcher();
        addChild(typeSwitcher);
    }

    private enum Status { ALL, GRAIDS, NONGRAIDS }

    private static Status currentStatus = Status.ALL;

    private static long twpComps(Map<String, Integer> list) {
        if (list == null) return 0;
        Integer val = list.get("The Wartorn Palace");
        if (val != null) return val;
        val = list.get("unknown");
        return val != null ? val : 0;
    }

    private TypeSwitcher typeSwitcher;

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
        if(PV.currentPlayerData == null) return;
        DecimalFormat formatter = new DecimalFormat("#,###");
        if(PV.currentPlayerData.getGlobalData() == null) {
            int apiKeyInfoY = y + 385;
            for(String line : PV.getApiKeyInfo()) {
                ui.drawCenteredText(line, x + 900, apiKeyInfoY, CustomColor.fromHexString("FF0000"));
                apiKeyInfoY += 30;
            }

            ui.drawCenteredText("This player has their raid stats private.", x + 900, y + 345, CustomColor.fromHexString("FF0000"), 5f);
            typeSwitcher.setBounds(-100, -100, 0, 0);
            return;
        }

        PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDark, raidBackgroundTexture, x + 30, y + 90, 825, 195, ui);
        PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDark, raidBackgroundTexture, x + 945, y + 90, 825, 195, ui);
        PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDark, raidBackgroundTexture, x + 30, y + 307, 825, 195, ui);
        PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDark, raidBackgroundTexture, x + 945, y + 307, 825, 195, ui);

        PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDarkLong, raidBackgroundTextureLong, x + 325, y + 525, 1125, 195, ui);

        //PVScreen.DarkModeToggleWidget.drawImageWithFade(raidBackgroundTextureDark, raidBackgroundTexture, x + 945, y + 420, 825, 300, ui);

        ui.drawImage(NOTGTexture, x + 30, y + 90, 195, 195);
        ui.drawImage(TCCTexture, x + 1575, y + 90, 195, 195);
        ui.drawImage(NOLTexture, x + 30, y + 315, 195, 195);
        ui.drawImage(TNATexture, x + 1575, y + 315, 195, 195);
        ui.drawImage(TWPTexture, x + 803, y + 532, 195, 195);

        Map<String, Long> ranking = null;

        if(selectedCharacter == null) {
            ranking = PV.currentPlayerData.getRanking();
        }

        long NOTGRank;
        long NOLRank;
        long TCCRank;
        long TNARank;
        long TWPRank;

        long NOTGGRaidRank;
        long NOLGRaidRank;
        long TCCGRaidRank;
        long TNAGRaidRank;
        long TWPGRaidRank;

        long NOTGSRRank;
        long NOLSRRank;
        long TCCSRRank;
        long TNASRRank;
        long TWPSRRank;

        CustomColor notgColor = CustomColor.fromHexString("FFFFFF");
        CustomColor nolColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tccColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tnaColor = CustomColor.fromHexString("FFFFFF");
        CustomColor twpColor = CustomColor.fromHexString("FFFFFF");

        CustomColor notgGRaidColor = CustomColor.fromHexString("FFFFFF");
        CustomColor nolGRaidColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tccGRaidColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tnaGRaidColor = CustomColor.fromHexString("FFFFFF");
        CustomColor twpGRaidColor = CustomColor.fromHexString("FFFFFF");

        CustomColor notgSRColor = CustomColor.fromHexString("FFFFFF");
        CustomColor nolSRColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tccSRColor = CustomColor.fromHexString("FFFFFF");
        CustomColor tnaSRColor = CustomColor.fromHexString("FFFFFF");
        CustomColor twpSRColor = CustomColor.fromHexString("FFFFFF");

        if(ranking != null && currentStatus == Status.ALL) {
            NOTGRank = ranking.getOrDefault("grootslangCompletion", -1L);
            if(NOTGRank <= 100 && NOTGRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) notgColor = CustomColor.RAINBOW;

            NOLRank = ranking.getOrDefault("orphionCompletion", -1L);
            if(NOLRank <= 100 && NOLRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) nolColor = CustomColor.RAINBOW;

            TCCRank = ranking.getOrDefault("colossusCompletion", -1L);
            if(TCCRank <= 100 && TCCRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tccColor = CustomColor.RAINBOW;

            TNARank = ranking.getOrDefault("namelessCompletion", -1L);
            if(TNARank <= 100 && TNARank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tnaColor = CustomColor.RAINBOW;

            TWPRank = ranking.getOrDefault("frumaCompletion", -1L);
            if(TWPRank <= 100 && TWPRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) twpColor = CustomColor.RAINBOW;

            NOTGGRaidRank = ranking.getOrDefault("grootslangSrGPlayers", -1L);
            if(NOTGGRaidRank <= 100 && NOTGGRaidRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) notgGRaidColor = CustomColor.RAINBOW;

            NOLGRaidRank = ranking.getOrDefault("orphionSrGPlayers", -1L);
            if(NOLGRaidRank <= 100 && NOLGRaidRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) nolGRaidColor = CustomColor.RAINBOW;

            TCCGRaidRank = ranking.getOrDefault("colossusSrGPlayers", -1L);
            if(TCCGRaidRank <= 100 && TCCGRaidRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tccGRaidColor = CustomColor.RAINBOW;

            TNAGRaidRank = ranking.getOrDefault("namelessSrGPlayers", -1L);
            if(TNAGRaidRank <= 100 && TNAGRaidRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tnaGRaidColor = CustomColor.RAINBOW;

            TWPGRaidRank = ranking.getOrDefault("frumaSrGPlayers", -1L);
            if(TWPGRaidRank <= 100 && TWPGRaidRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) twpGRaidColor = CustomColor.RAINBOW;

            NOTGSRRank = ranking.getOrDefault("grootslangSrPlayers", -1L);
            if(NOTGSRRank <= 100 && NOTGSRRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) notgSRColor = CustomColor.RAINBOW;

            NOLSRRank = ranking.getOrDefault("orphionSrPlayers", -1L);
            if(NOLSRRank <= 100 && NOLSRRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) nolSRColor = CustomColor.RAINBOW;

            TCCSRRank = ranking.getOrDefault("colossusSrPlayers", -1L);
            if(TCCSRRank <= 100 && TCCSRRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tccSRColor = CustomColor.RAINBOW;

            TNASRRank = ranking.getOrDefault("namelessSrPlayers", -1L);
            if(TNASRRank <= 100 && TNASRRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) tnaSRColor = CustomColor.RAINBOW;

            TWPSRRank = ranking.getOrDefault("frumaSrPlayers", -1L);
            if(TWPSRRank <= 100 && TWPSRRank > 0 && !WynnExtrasConfig.INSTANCE.removeChroma) twpSRColor = CustomColor.RAINBOW;

            if(NOTGRank != -1) {
                ui.drawText("Completion Rank #" + formatter.format(NOTGRank), x + 240f, y + 177f, notgColor, 2.7f);
            }
            if(NOLRank != -1) {
                ui.drawText("Completion Rank #" + formatter.format(NOLRank), x + 240f, y + 397f, nolColor, 2.7f);
            }
            if(TCCRank != -1) {
                ui.drawText("Completion Rank #" + formatter.format(TCCRank), x + 1565f, y + 177f, tccColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TNARank != -1) {
                ui.drawText("Completion Rank #" + formatter.format(TNARank), x + 1565f, y + 397f, tnaColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TWPRank != -1) {
                ui.drawText("Completion Rank #" + formatter.format(TWPRank), x + 1010f, y + 590f, twpColor, HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE, 2.7f);
            }

            if(NOTGGRaidRank != -1) {
                ui.drawText("GRaid Rank #" + formatter.format(NOTGGRaidRank), x + 240f, y + 207f, notgGRaidColor, 2.7f);
            }
            if(NOLGRaidRank != -1) {
                ui.drawText("GRaid Rank #" + formatter.format(NOLGRaidRank), x + 240f, y + 427f, nolGRaidColor, 2.7f);
            }
            if(TCCGRaidRank != -1) {
                ui.drawText("GRaid Rank #" + formatter.format(TCCGRaidRank), x + 1565f, y + 207f, tccGRaidColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TNAGRaidRank != -1) {
                ui.drawText("GRaid Rank #" + formatter.format(TNAGRaidRank), x + 1565f, y + 427f, tnaGRaidColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TWPGRaidRank != -1) {
                ui.drawText("GRaid Rank #" + formatter.format(TWPGRaidRank), x + 1010f, y + 620f, twpGRaidColor, HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE, 2.7f);
            }

            if(NOTGSRRank != -1) {
                ui.drawText("SR Rank #" + formatter.format(NOTGSRRank), x + 240f, y + 237f, notgSRColor, 2.7f);
            }
            if(NOLSRRank != -1) {
                ui.drawText("SR Rank #" + formatter.format(NOLSRRank), x + 240f, y + 457f, nolSRColor, 2.7f);
            }
            if(TCCSRRank != -1) {
                ui.drawText("SR Rank #" + formatter.format(TCCSRRank), x + 1565f, y + 237f, tccSRColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TNASRRank != -1) {
                ui.drawText("SR Rank #" + formatter.format(TNASRRank), x + 1565f, y + 457f, tnaSRColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
            }
            if(TWPSRRank != -1) {
                ui.drawText("SR Rank #" + formatter.format(TWPSRRank), x + 1010f, y + 650f, twpSRColor, HorizontalAlignment.LEFT, VerticalAlignment.MIDDLE, 2.7f);
            }
        }

        Raids raids;
        GuildRaids guildRaids = null;
        String characterNameString;
        if(selectedCharacter != null && selectedCharacter.getRaids() != null) {
            characterNameString = " on " + getClassName(selectedCharacter) + ": ";
            raids = selectedCharacter.getRaids();
        } else {
            characterNameString = ": ";
            raids = PV.currentPlayerData.getGlobalData().getRaids();
            guildRaids = PV.currentPlayerData.getGlobalData().getGuildRaids();
        }

        ui.drawText("Nest of the Grootslangs", x + 240f, y + 117f, notgColor, 2.7f);
        ui.drawText("Orphion's Nexus of Light", x + 240f, y + 337f, nolColor, 2.7f);
        ui.drawText("The Canyon Colossus", x + 1565f, y + 117f, tccColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
        ui.drawText("The Nameless Anomaly", x + 1565f, y + 337f, tnaColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
        ui.drawText("The Wartorn Palace", x + 800, y + 590f, twpColor, HorizontalAlignment.RIGHT, VerticalAlignment.MIDDLE, 2.7f);

        if(selectedCharacter != null) {
            currentStatus = Status.ALL;
            typeSwitcher.setBounds(-100, -100, 0, 0);
        }

        if(currentStatus == null) return;

        switch (currentStatus) {
            case ALL -> { if(raids != null) {
                long NOTGComps = raids.getList().getOrDefault("Nest of the Grootslangs", 0);
                long NOLComps = raids.getList().getOrDefault("Orphion's Nexus of Light", 0);
                long TCCComps = raids.getList().getOrDefault("The Canyon Colossus", 0);
                long TNAComps = raids.getList().getOrDefault("The Nameless Anomaly", 0);
                long TWPComps = twpComps(raids.getList());
                long TotalComps = raids.getTotal();

                ui.drawText(formatter.format(NOTGComps) + " Completions", x + 240f, y + 147f, notgColor, 2.7f);
                ui.drawText(formatter.format(NOLComps) + " Completions", x + 240f, y + 367f, nolColor, 2.7f);
                ui.drawText(formatter.format(TCCComps) + " Completions", x + 1565f, y + 147f, tccColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TNAComps) + " Completions", x + 1565f, y + 367f, tnaColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TWPComps) + " Completions", x + 800f, y + 620f, twpColor, HorizontalAlignment.RIGHT, VerticalAlignment.MIDDLE, 2.7f);

                ui.drawCenteredText("Total Completions" + characterNameString + formatter.format(TotalComps), x + 900f, y + 48f, CustomColor.fromHexString("FFFFFF"), 3.9f);
            }}
            case GRAIDS -> { if(guildRaids != null) {
                long NOTGComps = guildRaids.getList().getOrDefault("Nest of the Grootslangs", 0);
                long NOLComps = guildRaids.getList().getOrDefault("Orphion's Nexus of Light", 0);
                long TCCComps = guildRaids.getList().getOrDefault("The Canyon Colossus", 0);
                long TNAComps = guildRaids.getList().getOrDefault("The Nameless Anomaly", 0);
                long TWPComps = guildRaids.getList().getOrDefault("The Wartorn Palace", 0);
                long TotalComps = guildRaids.getTotal();

                ui.drawText(formatter.format(NOTGComps) + " Completions", x + 240f, y + 147f, notgColor, 2.7f);
                ui.drawText(formatter.format(NOLComps) + " Completions", x + 240f, y + 367f, nolColor, 2.7f);
                ui.drawText(formatter.format(TCCComps) + " Completions", x + 1565f, y + 147f, tccColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TNAComps) + " Completions", x + 1565f, y + 367f, tnaColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TWPComps) + " Completions", x + 800f, y + 620f, twpColor, HorizontalAlignment.RIGHT, VerticalAlignment.MIDDLE, 2.7f);

                ui.drawCenteredText("Total Guild Raid Completions" + characterNameString + formatter.format(TotalComps), x + 900f, y + 48f, CustomColor.fromHexString("FFFFFF"), 3.9f);
            }}
            case NONGRAIDS -> { if(guildRaids != null && raids != null) {
                long NOTGComps = raids.getList().getOrDefault("Nest of the Grootslangs", 0);
                long NOLComps = raids.getList().getOrDefault("Orphion's Nexus of Light", 0);
                long TCCComps = raids.getList().getOrDefault("The Canyon Colossus", 0);
                long TNAComps = raids.getList().getOrDefault("The Nameless Anomaly", 0);
                long TWPComps = twpComps(raids.getList());
                long TotalComps = raids.getTotal();

                long NOTGGraidComps = guildRaids.getList().getOrDefault("Nest of the Grootslangs", 0);
                long NOLGraidComps = guildRaids.getList().getOrDefault("Orphion's Nexus of Light", 0);
                long TCCGraidComps = guildRaids.getList().getOrDefault("The Canyon Colossus", 0);
                long TNAGraidComps = guildRaids.getList().getOrDefault("The Nameless Anomaly", 0);
                long TWPGraidComps = twpComps(guildRaids.getList());
                long TotalGraidComps = guildRaids.getTotal();

                ui.drawText(formatter.format(NOTGComps - NOTGGraidComps) + " Completions", x + 240f, y + 147f, notgColor, 2.7f);
                ui.drawText(formatter.format(NOLComps - NOLGraidComps) + " Completions", x + 240f, y + 367f, nolColor, 2.7f);
                ui.drawText(formatter.format(TCCComps - TCCGraidComps) + " Completions", x + 1565f, y + 147f, tccColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TNAComps - TNAGraidComps) + " Completions", x + 1565f, y + 367f, tnaColor, HorizontalAlignment.RIGHT, VerticalAlignment.TOP, 2.7f);
                ui.drawText(formatter.format(TWPComps - TWPGraidComps) + " Completions", x + 800f, y + 620f, twpColor, HorizontalAlignment.RIGHT, VerticalAlignment.MIDDLE, 2.7f);

                ui.drawCenteredText("Total Non Guild Raid Completions" + characterNameString + formatter.format(TotalComps - TotalGraidComps), x + 900f, y + 48f, CustomColor.fromHexString("FFFFFF"), 3.9f);
            }}
        }

        int typeSwitcherWidth = switch (currentStatus) {
            case ALL -> 100;
            case GRAIDS -> 200;
            case NONGRAIDS -> 270;
        };

        if(selectedCharacter == null) typeSwitcher.setBounds(x + width - typeSwitcherWidth - 30, y + 20, typeSwitcherWidth, 50);
    }

    public static class TypeSwitcher extends Widget {
        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButtonCustom(x, y, width, height, 13, hovered, WynnExtrasConfig.INSTANCE.pvDarkmodeToggle);

            String text = "";
            switch (currentStatus) {
                case ALL -> text = "All";
                case GRAIDS -> text = "Guild Raids";
                case NONGRAIDS -> text = "Non Guild Raids";
            }

            ui.drawCenteredText(text, x + width / 2f, y + height / 2f);
        }

        @Override
        protected boolean onClick(int button) {
            currentStatus = Status.values()[(currentStatus.ordinal() + (button == 0 ? 1 : -1) + Status.values().length) % Status.values().length];
            return true;
        }
    }
}
