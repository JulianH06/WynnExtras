package julianh06.wynnextras.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.event.SetEntityDataEvent;
import julianh06.wynnextras.features.bankoverlay.BankOverlay2;
import julianh06.wynnextras.features.chat.ChatManager;
import julianh06.wynnextras.features.misc.ServerTpsHud;
import julianh06.wynnextras.utils.containernav.ContainerNavigationRuntime;
import julianh06.wynnextras.wynncraft.state.RaidState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.data.DataTracker;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.network.packet.s2c.play.CloseScreenS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ClientPlayNetworkHandler.class)
public class ClientPacketListenerMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void wynnExtras$measureServerTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        ServerTpsHud.onWorldTimeUpdate();
    }

    @Inject(method = "onTitle", at = @At("TAIL"))
    private void wynnExtras$observeRaidTitle(TitleS2CPacket packet, CallbackInfo ci) {
        RaidState.observeTitle(packet.text());
    }

    @Inject(
            method = "onGameMessage",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/NetworkThreadUtils;forceMainThread(Lnet/minecraft/network/packet/Packet;Lnet/minecraft/network/listener/PacketListener;Lnet/minecraft/network/PacketApplyBatcher;)V",
                    shift = At.Shift.AFTER))
    private void wynnExtras$observeGameMessage(GameMessageS2CPacket packet, CallbackInfo ci) {
        ChatManager.observeIncomingMessage(packet.content());
    }

    @Inject(method = "onCloseScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;closeScreen()V"), cancellable = true)
    private void wynnExtras$keepMapOnTaxClose(CloseScreenS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.player != null && TerritorySession.awaitingTaxPrompt() && !(client.currentScreen instanceof HandledScreen<?>)) {
            client.player.currentScreenHandler = client.player.playerScreenHandler;
            WynnExtras.LOGGER.info("[GuildMap] Server closed the guild menu for the tax prompt; map kept open");
            ci.cancel();
        }
    }

    @Inject(method = "onInventory", at = @At("TAIL"))
    private void wynnExtras$continueBankPageJump(InventoryS2CPacket packet, CallbackInfo ci) {
        BankOverlay2.onBankContainerUpdate(packet.syncId(), packet.revision(), -1);
        BankOverlay2.onBankPageNavigationUpdate(packet.syncId(), packet.revision(), -1);
        ContainerNavigationRuntime.receivedContent(packet.syncId());
    }

    @Inject(method = "onScreenHandlerSlotUpdate", at = @At("TAIL"))
    private void wynnExtras$continueBankPageJump(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo ci) {
        BankOverlay2.onBankContainerUpdate(packet.getSyncId(), packet.getRevision(), packet.getSlot());
        if (packet.getSlot() == 51 || packet.getSlot() == 52) {
            BankOverlay2.onBankPageNavigationUpdate(packet.getSyncId(), packet.getRevision(), packet.getSlot());
        }
        ContainerNavigationRuntime.receivedContent(packet.getSyncId());
    }

    @ModifyArg(
            method = "onEntityTrackerUpdate(Lnet/minecraft/network/packet/s2c/play/EntityTrackerUpdateS2CPacket;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/entity/data/DataTracker;writeUpdatedEntries(Ljava/util/List;)V"),
            index = 0)
    private List<DataTracker.SerializedEntry<?>> handleSetEntityDataPre(
            List<DataTracker.SerializedEntry<?>> packedItems,
            @Local(argsOnly = true) EntityTrackerUpdateS2CPacket packet) {
        if (!isRenderThread()) return packedItems;

        SetEntityDataEvent event = new SetEntityDataEvent(packet);
        event.post();
        return event.getPackedItems();
    }

    @Unique
    private static boolean isRenderThread() {
        return MinecraftClient.getInstance().isOnThread();
    }
}
