package julianh06.wynnextras.features.misc;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.wynncraft.item.WynnItemParser;
import julianh06.wynnextras.wynncraft.item.WynnItemData;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.ContainerUtils;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.mixin.Accessor.HandledScreenAccessor;
import julianh06.wynnextras.utils.UI.WEMenuExtension;
import julianh06.wynnextras.utils.UI.Widget;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class QuickRepair extends WEMenuExtension {

    private static final String BLACKSMITH_TITLE = "󏿸";
    private static final String REPAIR_TITLE = "󏿸";
    private static final int SLOT_REPAIR_ITEMS = 18;
    private static final int[] SLOT_ITEMS = {11, 12, 13, 14, 15};
    private static final int SLOT_NEXT_PAGE = 23;
    private static final int EMPTY_CLOSE_THRESHOLD = 6;
    private static final int BTN_W = 90, BTN_H = 16;
    private static final Pattern DURABILITY_LORE_PATTERN = Pattern.compile("\\[(\\d+)\\s*/\\s*(\\d+)\\s+durability]", Pattern.CASE_INSENSITIVE);

    private static boolean repairing = false;
    private static int spamCooldown = 0;
    private static int emptySlotTicks = 0;
    private static boolean keyWasDown = false;
    private static String lastNextPageSignature = null;

    private RepairButtonWidget repairButton = null;

    public static void startRepair() {
        repairing = true;
        spamCooldown = 0;
        emptySlotTicks = 0;
        lastNextPageSignature = null;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!WynnExtrasConfig.INSTANCE.quickRepairEnabled) return;
            if (client.player == null) return;

            String title = getCurrentTitle(client);

            if (title == null || (!title.equals(BLACKSMITH_TITLE) && !title.equals(REPAIR_TITLE))) {
                repairing = false;
                spamCooldown = 0;
                emptySlotTicks = 0;
                keyWasDown = false;
                lastNextPageSignature = null;
                return;
            }

            int key = WynnExtrasConfig.INSTANCE.quickRepairKey;
            boolean keyDown = key != -1 && InputConstants.isKeyDown(key);
            if (keyDown && !keyWasDown) {
                startRepair();
                MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("§aRepairing..."));
            }
            keyWasDown = keyDown;

            if (!repairing) return;

            if (spamCooldown > 0) { spamCooldown--; return; }

            AbstractContainerMenu menu = MinecraftUtils.containerMenu();
            if (menu == null) return;

            if (title.equals(BLACKSMITH_TITLE)) {
                if (menu.slots.size() > SLOT_REPAIR_ITEMS) {
                    ItemStack stack = menu.getSlot(SLOT_REPAIR_ITEMS).getItem();
                    if (!stack.isEmpty()) {
                        ContainerUtils.clickOnSlot(SLOT_REPAIR_ITEMS, menu.containerId, 0, menu.getItems());
                        spamCooldown = 4;
                    }
                }
            } else if (title.equals(REPAIR_TITLE)) {
                handleRepairScreen(client, menu);
            }
        });
    }

    private static void handleRepairScreen(Minecraft client, AbstractContainerMenu menu) {
        for (int slot : SLOT_ITEMS) {
            if (menu.slots.size() <= slot) continue;

            ItemStack stack = menu.getSlot(slot).getItem();
            if (isEmptyRepairSlot(stack)) continue;
            List<Component> tooltip = getTooltip(stack);
            if (cannotAffordRepair(tooltip)) continue;

            Integer durability = getDurabilityPercentage(stack, tooltip);
            if (durability == null || durability <= WynnExtrasConfig.INSTANCE.quickRepairDurabilityThreshold) {
                emptySlotTicks = 0;
                lastNextPageSignature = null;
                ContainerUtils.clickOnSlot(slot, menu.containerId, 0, menu.getItems());
                spamCooldown = 2;
                return;
            }
        }

        if (hasNextPage(menu)) {
            String signature = getPageSignature(menu);
            if (!signature.equals(lastNextPageSignature)) {
                emptySlotTicks = 0;
                lastNextPageSignature = signature;
                ContainerUtils.clickOnSlot(SLOT_NEXT_PAGE, menu.containerId, 0, menu.getItems());
                spamCooldown = 4;
                return;
            }
        }

        emptySlotTicks++;
        if (emptySlotTicks >= EMPTY_CLOSE_THRESHOLD) {
            repairing = false;
            emptySlotTicks = 0;
            lastNextPageSignature = null;
            client.execute(() -> client.player.closeContainer());
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("§aAll items under the threshold of " + WynnExtrasConfig.INSTANCE.quickRepairDurabilityThreshold +  "% repaired!"));
        }
    }

    private static boolean hasNextPage(AbstractContainerMenu menu) {
        if (menu.slots.size() <= SLOT_NEXT_PAGE) return false;
        return !isEmptyRepairSlot(menu.getSlot(SLOT_NEXT_PAGE).getItem());
    }

    private static boolean isEmptyRepairSlot(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return true;
        String itemName = getCleanItemName(stack);
        return itemName.contains("empty");
    }

    private static String getPageSignature(AbstractContainerMenu menu) {
        StringBuilder signature = new StringBuilder();
        for (int slot : SLOT_ITEMS) {
            if (menu.slots.size() <= slot) continue;
            ItemStack stack = menu.getSlot(slot).getItem();
            List<Component> tooltip = getTooltip(stack);
            signature.append(slot).append(':')
                    .append(getCleanItemName(stack)).append(':')
                    .append(cannotAffordRepair(tooltip)).append(':')
                    .append(getDurabilityPercentage(stack, tooltip)).append('|');
        }
        return signature.toString();
    }

    private static String getCleanItemName(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        return stack.getHoverName().getString().replaceAll("§[0-9a-fk-or]", "").toLowerCase();
    }

    private static Integer getDurabilityPercentage(ItemStack stack, List<Component> tooltip) {
        Integer loreDurability = getLoreDurabilityPercentage(tooltip);
        if (loreDurability != null) return loreDurability;

        Integer parsedDurability = WynnItemParser.parse(stack)
                .flatMap(item -> item.durability()).map(WynnItemData.Amount::percentage).orElse(null);
        if (parsedDurability != null) return parsedDurability;

        if (!stack.isDamageableItem() || stack.getMaxDamage() <= 0) return null;

        int remaining = stack.getMaxDamage() - stack.getDamageValue();
        return Math.clamp(Math.round(remaining * 100f / stack.getMaxDamage()), 0, 100);
    }

    private static List<Component> getTooltip(ItemStack stack) {
        try {
            return stack.getTooltipLines(Item.TooltipContext.EMPTY, Minecraft.getInstance().player, TooltipFlag.NORMAL);
        } catch (Exception ignored) {}
        return List.of();
    }

    private static boolean cannotAffordRepair(List<Component> tooltip) {
        for (Component line : tooltip) {
            if (line.getString().toLowerCase().contains("cannot afford to repair")) return true;
        }
        return false;
    }

    private static Integer getLoreDurabilityPercentage(List<Component> tooltip) {
        for (Component line : tooltip) {
            Matcher matcher = DURABILITY_LORE_PATTERN.matcher(line.getString());
            if (!matcher.find()) continue;

            int current = Integer.parseInt(matcher.group(1));
            int max = Integer.parseInt(matcher.group(2));
            if (max <= 0) return null;
            return Math.clamp(Math.round(current * 100f / max), 0, 100);
        }
        return null;
    }

    private static String getCurrentTitle(Minecraft mc) {
        if (mc.gui.screen() == null) return null;
        return mc.gui.screen().getTitle().getString();
    }

    @Override
    protected void drawBackground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {}

    @Override
    protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        if (!WynnExtrasConfig.INSTANCE.quickRepairEnabled) return;
        if (!(MinecraftUtils.screen() instanceof AbstractContainerScreen<?> screen)) return;
        if (!screen.getTitle().getString().equals(BLACKSMITH_TITLE) && !screen.getTitle().getString().equals(REPAIR_TITLE)) return;

        if (repairButton == null) {
            repairButton = new RepairButtonWidget();
            rootWidgets.add(repairButton);
        }

        HandledScreenAccessor acc = (HandledScreenAccessor) screen;
        int bx = acc.getX() + acc.getBackgroundWidth() / 2 - BTN_W / 2;
        int by = acc.getY() + acc.getBackgroundWidth() - BTN_H / 4;
        repairButton.setBounds(bx, by, BTN_W, BTN_H);
        repairButton.setVisible(true);
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        if (repairButton != null && !WynnExtrasConfig.INSTANCE.quickRepairEnabled)
            repairButton.setVisible(false);
    }

    private static class RepairButtonWidget extends Widget {
        @Override
        protected void drawContent(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float tickDelta) {
            String keyName = InputConstants.Type.KEYBOARD.getOrCreate(WynnExtrasConfig.INSTANCE.quickRepairKey).getDisplayName().getString();
            if (keyName == null) keyName = "?";
            String label = "Quick Repair [" + keyName.toUpperCase() + "]";

            ui.drawButton(x, y, width, height, hovered);
            ui.drawCenteredText(label, x + width / 2f, y + height / 2f, 1f);
        }

        @Override
        protected boolean onClick(int button) {
            startRepair();
            MinecraftUtils.sendMessageToClient(WynnExtras.addWynnExtrasPrefix("§aRepairing..."));
            return true;
        }
    }
}
