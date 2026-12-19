package julianh06.wynnextras.features.qol;

import julianh06.wynnextras.utils.InputUtils;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.mixin.Accessor.HandledScreenAccessor;
import julianh06.wynnextras.utils.HandledScreenAccess;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.WEHandledScreen;
import julianh06.wynnextras.utils.UI.UIUtils;
import julianh06.wynnextras.utils.UI.Widget;
import julianh06.wynnextras.utils.colors.CustomColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.List;

public class GuildAttackOverlay extends WEHandledScreen {
    private static final String TITLE_PREFIX = "Attacking: ";
    private static final int ATTACK_SLOT = 13;
    private static final float PANEL_WIDTH = 360;
    private static final float LINE_HEIGHT = 12;
    private static final int TOGGLE_WIDTH = 120;
    private static final int TOGGLE_HEIGHT = 20;
    private static final int TOGGLE_MARGIN = 8;
    private static final float TOGGLE_TEXT_SCALE = 0.8f;
    private static final ToggleButton VANILLA_TOGGLE_BUTTON = new ToggleButton();
    private static boolean forwardingSlotClick;

    private final AbstractContainerScreen<?> screen;
    private final AttackButton attackButton = new AttackButton();
    private final ToggleButton overlayToggleButton = new ToggleButton();
    private MouseButtonEvent overlayClick;

    public GuildAttackOverlay(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        rootWidgets.add(attackButton);
        rootWidgets.add(overlayToggleButton);
    }

    public static boolean isGuildAttackScreen(AbstractContainerScreen<?> screen) {
        return screen != null && clean(screen.getTitle().getString()).contains(TITLE_PREFIX);
    }

    @Override
    protected int getMinScreenWidth() {
        return 388;
    }

    @Override
    protected int getMinScreenHeight() {
        float panelHeight = panelHeight(getLore(getAttackItem()).size());
        return Math.max(375, (int) Math.ceil(panelHeight / 0.9));
    }

    @Override
    protected void drawBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {

    }

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        ui.setScaleFactor(1);
        ItemStack attackItem = getAttackItem();
        List<Component> lore = getLore(attackItem);
        AttackDetails details = AttackDetails.from(lore);
        int renderedLines = Math.max(1, lore.size());

        float panelHeight = panelHeight(renderedLines);
        float panelX = (screenWidth - PANEL_WIDTH) / 2f;
        float panelY = (screenHeight - panelHeight) / 2f;

        ui.drawVanillaPanel(panelX, panelY, PANEL_WIDTH, panelHeight, 4, 10, 10, 40, 50);
        ui.drawCenteredText(territoryName(), panelX + PANEL_WIDTH / 2f, panelY + 24,
                CustomColor.fromHexString("FFFFFF"), 3f);

        float summaryY = panelY + 48;
        float summaryWidth = 102;
        float summaryGap = 9;
        drawSummaryCard(panelX + 18, summaryY, summaryWidth, "Price (Emeralds)", details.priceText(),
                details.affordabilityColor());
        drawSummaryCard(panelX + 18 + summaryWidth + summaryGap, summaryY, summaryWidth, "Territory Defences", details.defenses,
                details.defenseColor(), 0.9f);
        drawSummaryCard(panelX + 18 + (summaryWidth + summaryGap) * 2, summaryY, summaryWidth, "Queue Time", details.queueTime,
                CustomColor.fromHexString("FFFFFF"));

        float loreY = panelY + 103;
        if (lore.isEmpty()) {
            ui.drawCenteredText("Loading attack information...", panelX + PANEL_WIDTH / 2f,
                    loreY + LINE_HEIGHT / 2f, CustomColor.fromHexString("AAAAAA"), 1f);
        } else {
            for (int i = 0; i < lore.size(); i++) {
                String line = lore.get(i).getString();
                if (line.isBlank()) continue;
                ui.drawText(legacyText(line), panelX + 24, loreY + i * LINE_HEIGHT,
                        CustomColor.fromHexString("FFFFFF"), 1.2f);
            }
        }

        float buttonX = panelX + 24;
        float buttonY = panelY + panelHeight - 42;
        attackButton.setBounds(Math.round(buttonX), Math.round(buttonY), Math.round(PANEL_WIDTH - 48), 30);
        attackButton.setEnabled(!attackItem.isEmpty());
        layoutOverlayToggleButton();
    }

    private static float panelHeight(int loreLines) {
        return 165 + Math.max(1, loreLines) * LINE_HEIGHT;
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        ctx.pose().pushMatrix();
        ctx.pose().scale((float) (1.0 / matrixScale), (float) (1.0 / matrixScale));
        AttackTimer.renderInScreen(ctx);
        ctx.pose().popMatrix();
    }

    private void drawSummaryCard(float x, float y, float width, String label, String value, CustomColor valueColor) {
        drawSummaryCard(x, y, width, label, value, valueColor, 1.1f);
    }

    private void drawSummaryCard(float x, float y, float width, String label, String value, CustomColor valueColor, float labelSize) {
        ui.drawVanillaPanel(x, y, width, 43, 4, 5, 5, 17, 5);
        ui.drawCenteredText(label, x + width / 2f, y + 11,
                CustomColor.fromHexString("FFFFFF"), labelSize);
        ui.drawCenteredText(value, x + width / 2f, y + 28, valueColor, 1.5f);
    }

    private ItemStack getAttackItem() {
        AbstractContainerMenu handler = screen.getMenu();
        if (handler == null || handler.slots.size() <= ATTACK_SLOT) return ItemStack.EMPTY;
        return handler.getSlot(ATTACK_SLOT).getItem();
    }

    private static List<Component> getLore(ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines();
    }

    private String territoryName() {
        String title = clean(screen.getTitle().getString());
        int prefix = title.indexOf(TITLE_PREFIX);
        return prefix >= 0 ? title.substring(prefix + TITLE_PREFIX.length()).trim() : title;
    }

    private void clickAttackItem() {
        Minecraft client = Minecraft.getInstance();
        if (overlayClick == null || client.gui.screen() != screen || !isGuildAttackScreen(screen)
                || client.player == null || getAttackItem().isEmpty()) return;

        AbstractContainerMenu handler = screen.getMenu();
        Slot slot = handler.getSlot(ATTACK_SLOT);
        Slot previousFocusedSlot = HandledScreenAccess.focusedSlot(screen);
        MouseButtonEvent slotClick = new MouseButtonEvent(
                HandledScreenAccess.x(screen) + slot.x + 8,
                HandledScreenAccess.y(screen) + slot.y + 8,
                overlayClick.buttonInfo());

        forwardingSlotClick = true;
        HandledScreenAccess.setFocusedSlot(screen, slot);
        try {
            screen.mouseClicked(slotClick, false);
        } finally {
            HandledScreenAccess.setFocusedSlot(screen, previousFocusedSlot);
            forwardingSlotClick = false;
        }
        MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
    }

    public boolean mouseClicked(MouseButtonEvent click) {
        overlayClick = click;
        try {
            return mouseClicked(click.x(), click.y(), InputUtils.button(click.button()));
        } finally {
            overlayClick = null;
        }
    }

    public static boolean isForwardingSlotClick() {
        return forwardingSlotClick;
    }

    public static void renderVanillaToggleButton(GuiGraphicsExtractor ctx, AbstractContainerScreen<?> screen) {
        if (WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled || !isGuildAttackScreen(screen)) return;

        AttackTimer.renderInScreen(ctx);
        Minecraft client = Minecraft.getInstance();
        int screenWidth = client.getWindow().getGuiScaledWidth();
        double mouseX = InputUtils.mouseX(client) * screenWidth / client.getWindow().getScreenWidth();
        double mouseY = InputUtils.mouseY(client) * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight();
        UIUtils vanillaUi = new UIUtils(ctx, 1, 0, 0);
        layoutToggleButton(VANILLA_TOGGLE_BUTTON, screenWidth, 1f);
        VANILLA_TOGGLE_BUTTON.draw(ctx, (int) mouseX, (int) mouseY, 0, vanillaUi);
    }

    public static boolean handleVanillaToggleClick(double mouseX, double mouseY, AbstractContainerScreen<?> screen) {
        if (WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled || !isGuildAttackScreen(screen)) return false;

        layoutToggleButton(VANILLA_TOGGLE_BUTTON, Minecraft.getInstance().getWindow().getGuiScaledWidth(), 1f);
        return VANILLA_TOGGLE_BUTTON.mouseClicked(mouseX, mouseY, 0);
    }

    private void layoutOverlayToggleButton() {
        layoutToggleButton(overlayToggleButton, screenWidth, 1f);
    }

    private static void layoutToggleButton(ToggleButton button, float screenWidth, float logicalScale) {
        int x = Math.round((screenWidth - TOGGLE_WIDTH - TOGGLE_MARGIN) * logicalScale);
        int y = Math.round(TOGGLE_MARGIN * logicalScale);
        button.setBounds(x, y, Math.round(TOGGLE_WIDTH * logicalScale), Math.round(TOGGLE_HEIGHT * logicalScale));
        button.setTextScale(TOGGLE_TEXT_SCALE * logicalScale);
    }

    private static String clean(String value) {
        return value == null ? "" : value.replaceAll("§[0-9a-fk-orA-FK-OR]", "").trim();
    }

    private static Component legacyText(String value) {
        MutableComponent result = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder part = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            if (character != ChatFormatting.PREFIX_CODE || i + 1 >= value.length()) {
                part.append(character);
                continue;
            }

            ChatFormatting formatting = ChatFormatting.getByCode(Character.toLowerCase(value.charAt(i + 1)));
            if (formatting == null) {
                part.append(character);
                continue;
            }

            append(result, part, style);
            if (formatting == ChatFormatting.RESET) {
                style = Style.EMPTY;
            } else if (net.minecraft.network.chat.TextColor.fromLegacyFormat(formatting) != null) {
                style = Style.EMPTY.withColor(formatting);
            } else {
                style = style.applyFormat(formatting);
            }
            i++;
        }

        append(result, part, style);
        return result;
    }

    private static void append(MutableComponent result, StringBuilder part, Style style) {
        if (part.isEmpty()) return;
        result.append(Component.literal(part.toString()).setStyle(style));
        part.setLength(0);
    }

    private record AttackDetails(String defenses, String price, String queueTime, Boolean affordable) {
        private static AttackDetails from(List<Component> lore) {
            String defenses = "Unknown";
            String price = "Unknown";
            String queueTime = "Unknown";
            Boolean affordable = null;

            for (Component text : lore) {
                String line = clean(text.getString());
                if (line.startsWith("Territory Defences:")) {
                    defenses = line.substring("Territory Defences:".length()).trim();
                } else if (line.startsWith("Price:")) {
                    String value = line.substring("Price:".length()).trim();
                    if (value.contains("✔")) affordable = true;
                    else if (value.contains("✖")) affordable = false;
                    price = value.replace("✔", "").replace("✖", "").trim();
                } else if (line.startsWith("Time to Start:")) {
                    queueTime = line.substring("Time to Start:".length()).trim();
                }
            }

            return new AttackDetails(defenses, price, queueTime, affordable);
        }

        private String priceText() {
            if (affordable == null) return "? " + price;
            return (affordable ? "✔ " : "✖ ") + price;
        }

        private CustomColor affordabilityColor() {
            if (affordable == null) return CustomColor.fromHexString("AAAAAA");
            return CustomColor.fromHexString(affordable ? "55FF55" : "FF5555");
        }

        private CustomColor defenseColor() {
            return switch (defenses) {
                case "Very Low", "Low" -> CustomColor.fromHexString("55FF55");
                case "Medium" -> CustomColor.fromHexString("FFFF55");
                case "High" -> CustomColor.fromHexString("FF5555");
                case "Very High" -> CustomColor.fromHexString("AA0000");
                default -> CustomColor.fromHexString("AAAAAA");
            };
        }
    }

    private class AttackButton extends Widget {
        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawVanillaPanelButton(x, y, width, height, 5, 2, hovered && enabled);
            ui.drawCenteredText(enabled ? "Attack " + territoryName() : "Waiting for attack information...",
                    x + width / 2f, y + height / 2f,
                    enabled ? CustomColor.fromHexString("FFFFFF") : CustomColor.fromHexString("777777"), 1.5f);
        }

        @Override
        protected boolean onClick(int button) {
            if (button == 0) clickAttackItem();
            return true;
        }
    }

    private static class ToggleButton extends Widget {
        private float textScale = TOGGLE_TEXT_SCALE;

        private void setTextScale(float textScale) {
            this.textScale = textScale;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText(WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled
                            ? "Disable attack overlay" : "Enable attack overlay",
                    x + width / 2f, y + height / 2f, CustomColor.fromHexString("FFFFFF"), textScale);
        }

        @Override
        protected boolean onClick(int button) {
            if (button != 0) return true;
            WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled = !WynnExtrasConfig.INSTANCE.guildAttackOverlayEnabled;
            WynnExtrasConfig.save();
            MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
            return true;
        }
    }
}
