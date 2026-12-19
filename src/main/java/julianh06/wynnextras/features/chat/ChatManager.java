package julianh06.wynnextras.features.chat;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.core.loader.WELoader;
import julianh06.wynnextras.event.ChatEvent;
import julianh06.wynnextras.features.inventory.TradeMarketComparisonPanel;
import julianh06.wynnextras.features.shoppinglist.service.ShoppingListTradeMarketSlotMatcher;
import julianh06.wynnextras.features.shoppinglist.service.ShoppingListTradeMarketSearchService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import julianh06.wynnextras.event.KeyInputEvent;

@WEModule
public class ChatManager implements WELoader {
    public enum ChatChannel { ALL, PARTY, GUILD }

    private static ChatChannel currentChannel = ChatChannel.ALL;
    private static boolean awaitingRawInput = false;

    public static ChatChannel getCurrentChannel() { return currentChannel; }

    public static void setCurrentChannel(ChatChannel channel) {
        currentChannel = channel;

        String channelColor;
        switch (channel) {
            case PARTY -> channelColor = "§e";
            case GUILD -> channelColor = "§b";
            default -> channelColor = "§f";
        }

        MinecraftUtils.sendMessageToClient(
             WynnExtras.addWynnExtrasPrefix(Component.nullToEmpty("§dYou are now in the " + channelColor + channel.name() + "§d channel"))
        );
    }

    private static long rawInputExpireTime = 0;

    @SubscribeEvent
    public void onChatMessage(ChatEvent event) {
       observeIncomingMessage(event.message);
    }

    public static void observeIncomingMessage(Component message) {
       String msg = message.getString().toLowerCase();

       boolean containsCancel = msg.contains("cancel") || msg.contains("clear");
       if (currentChannel != ChatChannel.ALL && msg.contains("type") && containsCancel) {
           awaitRawInput();
       }
    }

    public static void onSlotClick(int syncId, int slotId, int button, ContainerInput actionType) {
        Minecraft client = Minecraft.getInstance();
        if (currentChannel == ChatChannel.ALL || ShoppingListTradeMarketSearchService.isWorkflowActive()
                || button != 0 || actionType != ContainerInput.PICKUP
                || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)
                || !TradeMarketComparisonPanel.isInTradeMarket()
                || screen.getMenu().containerId != syncId
                || slotId < 0 || slotId >= screen.getMenu().slots.size()) return;

        Slot slot = screen.getMenu().slots.get(slotId);
        if (client.player != null && slot.container != client.player.getInventory() && slot.hasItem()
                && ShoppingListTradeMarketSlotMatcher.isSearchFilterLabel(slot.getItem().getHoverName().getString())) {
            awaitRawInput();
        }
    }

    private static void awaitRawInput() {
        awaitingRawInput = true;
        rawInputExpireTime = System.currentTimeMillis() + 30_000;
    }

    @SubscribeEvent
    public void onEscape(KeyInputEvent event) {
        handleEscape(event);
    }

    private static void handleEscape(KeyInputEvent event) {
        if (event.getKey() == InputConstants.KEY_ESCAPE && event.getAction() == InputConstants.PRESS) {
            awaitingRawInput = false;
        }
    }

    public static String processMessageForSend(String message) {

       if (awaitingRawInput) {
           if (System.currentTimeMillis() > rawInputExpireTime) {
               awaitingRawInput = false;
               return switch(currentChannel) {
                   case PARTY -> "/p " + message;
                   case GUILD -> "/g " + message;
                   default -> message;
               };
           }
           awaitingRawInput = false;
           return message;
       }

       return switch(currentChannel) {
           case PARTY -> "/p " + message;
           case GUILD -> "/g " + message;
           default -> message;
       };
    }
}
