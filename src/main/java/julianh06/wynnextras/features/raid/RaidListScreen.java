package julianh06.wynnextras.features.raid;

import julianh06.wynnextras.utils.text.StyledText;
import julianh06.wynnextras.utils.colors.CustomColor;
import julianh06.wynnextras.utils.render.FontRenderer;
import julianh06.wynnextras.utils.render.RenderUtils;
import julianh06.wynnextras.utils.render.HorizontalAlignment;
import julianh06.wynnextras.utils.render.TextShadow;
import julianh06.wynnextras.utils.render.VerticalAlignment;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.event.CharInputEvent;
import julianh06.wynnextras.event.KeyInputEvent;
import julianh06.wynnextras.utils.Pair;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@WEModule
public class RaidListScreen extends Screen {
    public static int scrollOffset = 0;
    private static long lastScrollTime = 0;
    private static final long scrollCooldown = 0; // in ms
    public static List<Boolean> currentCollapsed = new ArrayList<>();
    private static List<Float> currentCollapsedProgress = new ArrayList<>();

    public static List<RaidListElement> listElements = new ArrayList<>();
    public static List<String> currentPlayers = new ArrayList<>();

    RaidFilterButton NOTGFilterButton = new RaidFilterButton(-1, -1, 40, 40);
    RaidFilterButton NOLFilterButton = new RaidFilterButton(-1, -1, 40, 40);
    RaidFilterButton TCCFilterButton = new RaidFilterButton(-1, -1, 40, 40);
    RaidFilterButton TNAFilterButton = new RaidFilterButton(-1, -1, 40, 40);
    RaidFilterButton TWPFilterButton = new RaidFilterButton(-1, -1, 40, 40);
    RaidFilterButton PBFilterButton = new RaidFilterButton(-1, -1, 40, 40);

    RaidListFilter Filter = new RaidListFilter(-1, -1, -1, -1);

    Identifier InputFieldTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/bankoverlay/button.png");
    Identifier ButtonBackgroundLeftTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/buttonbackgroundleft.png");
    Identifier ButtonBackgroundMidTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/buttonbackgroundmid.png");
    Identifier ButtonBackgroundRightTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/buttonbackgroundright.png");
    Identifier NOTGTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/nestofthegrootslangs-small.png");
    Identifier NOLTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/orphionsnexusoflight-small.png");
    Identifier TCCTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thecanyoncolossus-small.png");
    Identifier TNATexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thenamelessanomaly-small.png");
    Identifier TWPTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thewartornpalace-small.png");
    Identifier NOTGTextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/nestofthegrootslangs-small-bw.png");
    Identifier NOLTextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/orphionsnexusoflight-small-bw.png");
    Identifier TCCTextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thecanyoncolossus-small-bw.png");
    Identifier TNATextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thenamelessanomaly-small-bw.png");
    Identifier TWPTextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/thewartornpalace-small-bw.png");
    Identifier ScrollTextureTopLeft = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrolltop/scrollleft.png");
    Identifier ScrollTextureTopMid = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrolltop/scrollmid.png");
    Identifier ScrollTextureTopRight = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrolltop/scrollright.png");
    Identifier ScrollTextureBottomLeft = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollbot/scrollleft.png");
    Identifier ScrollTextureBottomMid = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollbot/scrollmid.png");
    Identifier ScrollTextureBottomRight = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollbot/scrollright.png");
    Identifier ScrollTextureMiddleLeft = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollmid/scrollmidleft.png");
    Identifier ScrollTextureMiddleMid = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollmid/scrollmidmid.png");
    Identifier ScrollTextureMiddleRight = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/scrollmid/scrollmidright.png");
    Identifier PBTexture = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/trophy-small.png");
    Identifier PBTextureBW = Identifier.fromNamespaceAndPath("wynnextras", "textures/gui/raid/raidicons/trophy-small-bw.png");

    public RaidListScreen() {
        super(Component.nullToEmpty("Raid List"));
        scrollOffset = 0;
        PBFilterButton.isActive = false;
    }

    @Override
    protected void init() {
        listElements.clear();
        //currentCollapsed = -1;
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int width = (int) (screenWidth * 0.5);
        int xStart = screenWidth / 2 - width / 2;
        for (int i = 0; i < RaidListData.INSTANCE.raids.size(); i++) {
            int yPos = 10 + 50 * i;
            listElements.add(new RaidListElement(xStart, yPos, 40, width));
        }
        ScreenMouseEvents.afterMouseScroll(this).register((
                screen,
                mX,
                mY,
                horizontalAmount,
                verticalAmount,
                consumed
        ) -> {
            long now = System.currentTimeMillis();
            if (now - lastScrollTime < scrollCooldown) {
                return true;
            }
            lastScrollTime = now;

            if (verticalAmount > 0) {
                scrollOffset -= 30 / (int) Minecraft.getInstance().getWindow().getGuiScale(); //Scroll up
            } else {
                scrollOffset += 30 / (int) Minecraft.getInstance().getWindow().getGuiScale(); //Scroll down
            }
            if (scrollOffset < 0) {
                scrollOffset = 0;
            }
            return true;
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        int mouseX = context.mouseX();
        int mouseY = context.mouseY();
        float delta = context.partialTicks();
        //context.enableScissor(100, 100, this.height - 100, this.width / 2);
        int screenWidth = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        int width = (int) Math.max(screenWidth * 0.5, 400);
        int xStart = screenWidth / 2 - width / 2;

        RenderUtils.drawRect(context, CustomColor.fromInt(-804253680), 0,0, Minecraft.getInstance().gui.screen().width, Minecraft.getInstance().gui.screen().height);

        List<RaidData> filteredList = filterList(RaidListData.INSTANCE.raids.reversed());
        List<RaidData> sortedList = sort(filteredList);
        int i = 0;
        for(RaidData raid : sortedList) {
            while (i >= currentCollapsedProgress.size()) currentCollapsedProgress.add(0f);
            while (i >= currentCollapsed.size()) currentCollapsed.add(false);

            float yPos = getElementY(i);
            yPos += 10 - scrollOffset;
            yPos += 50 * i;


            if (yPos + 80 + currentCollapsedProgress.get(i) >= 0 && yPos <= screenHeight) {
                Identifier raidTexture = getTexture(raid.raidInfo.raidKind());
                RenderUtils.drawTexturedRect(context, ScrollTextureTopLeft, CustomColor.NONE, xStart, yPos, 12, 20, 12, 20);
                RenderUtils.drawTexturedRect(context, ScrollTextureTopMid, CustomColor.NONE, xStart + 12, yPos, width - 24, 20, width - 24, 20);
                RenderUtils.drawTexturedRect(context, ScrollTextureTopRight, CustomColor.NONE, xStart - 12 + width, yPos, 12, 20, 12, 20);
                if(currentCollapsedProgress.get(i) >= 0) {
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleLeft, CustomColor.NONE, xStart, yPos + 20, 16, 20, 16, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleMid, CustomColor.NONE, xStart + 16, yPos + 20, width - 32, 20, width - 32, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleRight, CustomColor.NONE, xStart + width - 16, yPos + 20, 16, 20, 16, 20);
                }

                if(currentCollapsedProgress.get(i) >= 20) {
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleLeft, CustomColor.NONE, xStart, yPos + 40, 16, 20, 16, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleMid, CustomColor.NONE, xStart + 16, yPos + 40, width - 32, 20, width - 32, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleRight, CustomColor.NONE, xStart + width - 16, yPos + 40, 16, 20, 16, 20);
                }

                if(currentCollapsedProgress.get(i) >= 40) {
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleLeft, CustomColor.NONE, xStart, yPos + 60, 16, 20, 16, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleMid, CustomColor.NONE, xStart + 16, yPos + 60, width - 32, 20, width - 32, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleRight, CustomColor.NONE, xStart + width - 16, yPos + 60, 16, 20, 16, 20);
                }

                if(currentCollapsedProgress.get(i) >= 60) {
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleLeft, CustomColor.NONE, xStart, yPos + 80, 16, 20, 16, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleMid, CustomColor.NONE, xStart + 16, yPos + 80, width - 32, 20, width - 32, 20);
                    RenderUtils.drawTexturedRect(context, ScrollTextureMiddleRight, CustomColor.NONE, xStart + width - 16, yPos + 80, 16, 20, 16, 20);
                }

                for (int j = 0; j < 4; j++) {
                    String name;
                    if(j >= raid.players.size()) {
                        name = "Player " + j;
                    } else {
                        name = raid.players.get(j);
                    }

                     if(currentCollapsedProgress.get(i) >= 20 * j) {

                         FontRenderer.getInstance().renderText(context, StyledText.fromString(name), xStart + 20, yPos + 26 + j * 20, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                    }
                }
                Map<Integer, RaidRoomData> challenges = raid.raidInfo.challenges();
                if(challenges != null) {
                    for(int j = 0; j < challenges.size(); j++) {
                        if(currentCollapsedProgress.get(i) >= 20 * j) {
                            RaidRoomData room = challenges.get(j + 1);
                            if (room == null) continue;
                            long roomDuration = room.totalTime();
                            if(room.endTime() == -1) roomDuration = -1;
                            String roomString = room.name() + ": " + formatDuration(roomDuration);
//                                16 for nol because parasite
                            if(raid.raidInfo.raidKind() == WERaidKind.NOL) {
                                FontRenderer.getInstance().renderText(context, StyledText.fromString(roomString), xStart + width - font.width(roomString) - 20, yPos + 24 + j * 16, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                            } else {
                                FontRenderer.getInstance().renderText(context, StyledText.fromString(roomString), xStart + width - font.width(roomString) - 20, yPos + 26 + j * 20, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                            }
                        }
                    }
                }

                RenderUtils.drawTexturedRect(context, ScrollTextureBottomLeft, CustomColor.NONE, xStart, yPos + 20 + currentCollapsedProgress.get(i), 12, 20, 12, 20);
                RenderUtils.drawTexturedRect(context, ScrollTextureBottomMid, CustomColor.NONE, xStart + 12, yPos + 20 + currentCollapsedProgress.get(i), width - 24, 20, width - 24, 20);
                RenderUtils.drawTexturedRect(context, ScrollTextureBottomRight, CustomColor.NONE, xStart - 12 + width, yPos + 20 + currentCollapsedProgress.get(i), 12, 20, 12, 20);
                if (raidTexture != null) RenderUtils.drawTexturedRect(context, raidTexture, CustomColor.NONE, xStart + width / 2 - 15, yPos - 5, 30, 30, 30, 30);
                FontRenderer.getInstance().renderText(context, StyledText.fromString(raid.raidInfo.raidKind().displayName()), xStart + 10, (int) (yPos + 6), CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                FontRenderer.getInstance().renderText(context, StyledText.fromString(convertTime(raid.raidEndTime)), xStart + width - font.width(convertTime(raid.raidEndTime)) - 8, (int) (yPos + 6), CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                FontRenderer.getInstance().renderText(context, StyledText.fromString(formatDuration(raid.duration)), xStart + width - font.width(formatDuration(raid.duration)) - 8, (int) (yPos + 26 + currentCollapsedProgress.get(i)), CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                if(raid.completed) {
                    FontRenderer.getInstance().renderText(context, StyledText.fromString("Completed"), xStart + 10, (int) (yPos + 26 + currentCollapsedProgress.get(i)), CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                } else {
                    FontRenderer.getInstance().renderText(context, StyledText.fromString("FAILED"), xStart + 10, (int) (yPos + 26 + currentCollapsedProgress.get(i)), CustomColor.fromHexString("FF0000"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);
                }
                //listElements.get(i).draw(context);
            }
            i++;
        }

        int MidButtonBackgroundWidth = width - 80;

        RenderUtils.drawTexturedRect(context, ButtonBackgroundLeftTexture, CustomColor.NONE,  xStart - 70, 0, 120, 80, 120, 80);
        RenderUtils.drawTexturedRect(context, ButtonBackgroundMidTexture, CustomColor.NONE, xStart + 40, 0, MidButtonBackgroundWidth, 80, MidButtonBackgroundWidth, 80);
        RenderUtils.drawTexturedRect(context, ButtonBackgroundRightTexture, CustomColor.NONE, xStart + width - 50, 0, 120, 80, 120, 80);

        NOTGFilterButton.setX(xStart + width / 2 - 200);
        NOTGFilterButton.setY(16);
        NOLFilterButton.setX(xStart + width / 2 - 130);
        NOLFilterButton.setY(16);
        PBFilterButton.setX(xStart + width / 2 - 60);
        PBFilterButton.setY(16);
        TCCFilterButton.setX(xStart + width / 2 + 10);
        TCCFilterButton.setY(16);
        TNAFilterButton.setX(xStart + width / 2 + 80);
        TNAFilterButton.setY(16);
        TWPFilterButton.setX(xStart + width / 2 + 150);
        TWPFilterButton.setY(16);

        Filter.setHeight(14);
        Filter.setWidth(width);
        Filter.setX(xStart);
        Filter.setY(2);
        Filter.setSearchText("Example: from:-7d4h until:2025-01-31/23:59 players:player1,player2,player3");
        Filter.drawWithTexture(context, InputFieldTexture);

        if(NOTGFilterButton.isActive) NOTGFilterButton.drawWithTexture(context, NOTGTexture);
        else NOTGFilterButton.drawWithTexture(context, NOTGTextureBW);
        if(NOLFilterButton.isActive) NOLFilterButton.drawWithTexture(context, NOLTexture);
        else NOLFilterButton.drawWithTexture(context, NOLTextureBW);
        if(TCCFilterButton.isActive) TCCFilterButton.drawWithTexture(context, TCCTexture);
        else TCCFilterButton.drawWithTexture(context, TCCTextureBW);
        if(TNAFilterButton.isActive) TNAFilterButton.drawWithTexture(context, TNATexture);
        else TNAFilterButton.drawWithTexture(context, TNATextureBW);
        if(TWPFilterButton.isActive) TWPFilterButton.drawWithTexture(context, TWPTexture);
        else TWPFilterButton.drawWithTexture(context, TWPTextureBW);
        if(PBFilterButton.isActive) PBFilterButton.drawWithTexture(context, PBTexture);
        else PBFilterButton.drawWithTexture(context, PBTextureBW);

        Pair<Integer, Integer> runs = getCompletedAndFailed(sortedList);
        String completed = "§aCompleted: " + runs.getFirst();
        String total = "§fTotal: " + sortedList.size();
        String failed =  "§cFailed: " + runs.getSecond();
        String combined = completed + " " + total + " " + failed;
        int totalStringStart = Math.round(xStart + width / 2f - font.width(total) / 2f) - 4;

        FontRenderer.getInstance().renderText(context, StyledText.fromString(combined), totalStringStart - font.width(completed), 57, CustomColor.fromHexString("FFFFFF"), HorizontalAlignment.LEFT, VerticalAlignment.TOP, TextShadow.NORMAL, 1.0f);


        for (int j = 0; j < listElements.size(); j++) {
            if(currentCollapsed.get(j)) {
                while (j >= currentCollapsedProgress.size()) currentCollapsedProgress.add(0f);
                if(currentCollapsedProgress.get(j) < 80) {
                    currentCollapsedProgress.set(j, currentCollapsedProgress.get(j) + 10 * delta);
                    listElements.get(j).setHeight(listElements.get(j).getHeight() + 10 * delta);
                } else {
                    currentCollapsedProgress.set(j, 80f);
                    listElements.get(j).setHeight(120);
                }
            } else {
                while (j >= currentCollapsedProgress.size()) currentCollapsedProgress.add(0f);
                if (currentCollapsedProgress.get(j) > 0) {
                    currentCollapsedProgress.set(j, currentCollapsedProgress.get(j) - 10 * delta);
                    RaidListElement currentElement = listElements.get(j);
                    listElements.get(j).setHeight(listElements.get(j).getHeight() - 10 * delta);
                } else {
                    currentCollapsed.set(j, false);
                    currentCollapsedProgress.set(j, 0f);
                    listElements.get(j).setHeight(40);
                }
            }
        }
        //context.disableScissor();
    }

    @Override
    public void onClose() {
        currentCollapsed.clear();
        currentCollapsedProgress.clear();
        super.onClose();
    }

    public Identifier getTexture(WERaidKind raidKind) {
        return switch (raidKind) {
            case NOTG -> NOTGTexture;
            case TNA -> TNATexture;
            case NOL -> NOLTexture;
            case TCC -> TCCTexture;
            case TWP -> TWPTexture;
            case UNKNOWN -> null;
        };
    }

    public static String convertTime(long time) {
        ZonedDateTime dateTime = Instant.ofEpochMilli(time)
                .atZone(ZoneId.systemDefault());

        return dateTime.format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();

        if ((!Filter.isActive() && Filter.isClickInBounds((int) mouseX, (int) mouseY))
                || Filter.isActive() && !Filter.isClickInBounds((int) mouseX, (int) mouseY)) {
            Filter.click();
            return true;
        }

        if(NOTGFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            NOTGFilterButton.click();
            return true;
        }

        if(NOLFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            NOLFilterButton.click();
            return true;
        }

        if(TCCFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            TCCFilterButton.click();
            return true;
        }

        if(TNAFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            TNAFilterButton.click();
            return true;
        }

        if(TWPFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            TWPFilterButton.click();
            return true;
        }

        if(PBFilterButton.isClickInBounds((int) mouseX, (int) mouseY)) {
            PBFilterButton.click();
            return true;
        }

        for (int i = 0; i < listElements.size(); i++) {
            RaidListElement element = listElements.get(i);
            int yPos = getElementY(i);

            if (element.isClickInBounds((int) mouseX, (int) mouseY - yPos + scrollOffset)) {
                if(currentCollapsed.get(i)) {
                    currentCollapsed.set(i, false);
                } else {
                    element.click();
                    currentCollapsed.set(i, true);
                    currentCollapsedProgress.set(i, 0f);
                }
                return true;
            }
        }
        return false;
    }

    private int getElementY(int index) {
        int y = 80;

        for (int i = 0; i < listElements.size(); i++) {
            if(index <= i) break;
            while (i >= currentCollapsedProgress.size()) currentCollapsedProgress.add(0f);
            while (i >= currentCollapsed.size()) currentCollapsed.add(false);

            y += currentCollapsedProgress.get(i);
        }

        return y;
    }

    public static String formatDuration(long durationMs) {
        if(durationMs == -1) return "§cFAILED";
        long minutes = durationMs / 60000;
        long seconds = (durationMs % 60000) / 1000;
        long millis = durationMs % 1000;

        return String.format("%02d:%02d:%03d", minutes, seconds, millis);
    }

    public List<RaidData> filterList(List<RaidData> rawList) {
        List<RaidData> result = new ArrayList<>();

        RaidParser parsed = RaidParser.parse(Filter.getInput());

        LocalDateTime from = parsed.from;
        ZoneId zoneId = ZoneId.systemDefault(); // or: ZoneId.of("Europe/Oslo");
        long fromEpoch = 0;
        if(from != null) {
            fromEpoch = from.atZone(zoneId).toEpochSecond() * 1000;
        }
        LocalDateTime until = parsed.until;
        long untilEpoch = 0;
        if(until != null) {
            untilEpoch = until.atZone(zoneId).toEpochSecond() * 1000;
        }
        List<String> players = parsed.players;

        for(RaidData raid : rawList) {
            if(from != null && fromEpoch != 0) {
                if(raid.raidEndTime < fromEpoch) {
                    continue;
                }
            }

            if(until != null && untilEpoch != 0) {
                if(raid.raidEndTime > untilEpoch) {
                    continue;
                }
            }

            if(!players.isEmpty()) {
                boolean playerNotContained = false;
                for (String player : players) {
                    if(raid.players.stream().noneMatch(p -> p.equalsIgnoreCase(player))) {
                        playerNotContained = true;
                        break;
                    }
                }
                if(playerNotContained) continue;
            }

            if(PBFilterButton.isActive && !raid.completed) {
                continue;
            }

            if(NOTGFilterButton.isActive && raid.raidInfo.raidKind() == WERaidKind.NOTG) {
                result.add(raid);
                continue;
            }
            if(NOLFilterButton.isActive && raid.raidInfo.raidKind() == WERaidKind.NOL) {
                result.add(raid);
                continue;
            }
            if(TCCFilterButton.isActive && raid.raidInfo.raidKind() == WERaidKind.TCC) {
                result.add(raid);
                continue;
            }
            if(TNAFilterButton.isActive && raid.raidInfo.raidKind() == WERaidKind.TNA) {
                result.add(raid);
                continue;
            }
            if(TWPFilterButton.isActive && raid.raidInfo.raidKind() == WERaidKind.TWP) {
                result.add(raid);
                continue;
            }
        }

        return result;
    }

    public List<RaidData> sort(List<RaidData> rawList) {
        if(!PBFilterButton.isActive) return rawList;
        rawList.sort(Comparator.comparingLong(raid -> raid.duration));
        return rawList;
    }

    @SubscribeEvent
    public void onInput(KeyInputEvent event) {
        Filter.onInput(event);
    }

    @SubscribeEvent
    public void onChar(CharInputEvent event) {
        Filter.onCharInput(event);
    }

    public Pair<Integer, Integer> getCompletedAndFailed(List<RaidData> rawList) {
        int completed = 0;
        int failed = 0;
        for(RaidData data : rawList) {
            if(data.completed) completed++;
            else failed ++;
        }
        return new Pair<>(completed, failed);
    }
}
