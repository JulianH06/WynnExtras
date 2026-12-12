package julianh06.wynnextras.features.chat;

import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.core.loader.WELoader;
import julianh06.wynnextras.event.ChatEvent;
import julianh06.wynnextras.features.inventory.TradeMarketComparisonPanel;
import julianh06.wynnextras.features.shoppinglist.service.ShoppingListTradeMarketSlotMatcher;
import julianh06.wynnextras.features.shoppinglist.service.ShoppingListTradeMarketSearchService;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.neoforged.bus.api.SubscribeEvent;
import julianh06.wynnextras.event.KeyInputEvent;
import org.lwjgl.glfw.GLFW;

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
             WynnExtras.addWynnExtrasPrefix(Text.of("§dYou are now in the " + channelColor + channel.name() + "§d channel"))
        );
    }

    private static long rawInputExpireTime = 0;

    @SubscribeEvent
    public void onChatMessage(ChatEvent event) {
       observeIncomingMessage(event.message);
    }

    public static void observeIncomingMessage(Text message) {
       String msg = message.getString().toLowerCase();

       boolean containsCancel = msg.contains("cancel") || msg.contains("clear");
       if (currentChannel != ChatChannel.ALL && msg.contains("type") && containsCancel) {
           awaitRawInput();
       }
    }

    public static void onSlotClick(int syncId, int slotId, int button, SlotActionType actionType) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (currentChannel == ChatChannel.ALL || ShoppingListTradeMarketSearchService.isWorkflowActive()
                || button != 0 || actionType != SlotActionType.PICKUP
                || !(client.currentScreen instanceof HandledScreen<?> screen)
                || !TradeMarketComparisonPanel.isInTradeMarket()
                || screen.getScreenHandler().syncId != syncId
                || slotId < 0 || slotId >= screen.getScreenHandler().slots.size()) return;

        Slot slot = screen.getScreenHandler().slots.get(slotId);
        if (client.player != null && slot.inventory != client.player.getInventory() && slot.hasStack()
                && ShoppingListTradeMarketSlotMatcher.isSearchFilterLabel(slot.getStack().getName().getString())) {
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
        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE && event.getAction() == GLFW.GLFW_PRESS) {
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
