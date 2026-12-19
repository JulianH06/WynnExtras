package julianh06.wynnextras.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.duck.ContainerSlotAccess;
import julianh06.wynnextras.features.bankoverlay.BankOverlay2;
import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.features.inventory.BankOverlayType;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.wynncraft.menu.MenuType;
import julianh06.wynnextras.wynncraft.menu.WynncraftMenuService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
public class InventoryScreenMixin {
    @WrapWithCondition(method = "extractRenderStateWithTooltipAndSubtitles",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;extractBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
    private boolean wynnextras$drawBackground(Screen screen, GuiGraphicsExtractor context) {
        if (screen instanceof AbstractContainerScreen<?>) {
            wynnextras$prepareInventory();
        }
        return !(screen instanceof ContainerSlotAccess container && container.wynnextras$replacesBackground());
    }

    @Unique
    private static void wynnextras$prepareInventory() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;

        AbstractContainerMenu menu = MinecraftUtils.containerMenu();
        if (menu == null) return;

        if (WynnExtrasConfig.INSTANCE.differentGUIScale && !WynnExtras.hasStoredNormalGuiScale()) {
            WynnExtras.storeNormalGuiScale(client.options.guiScale().get());
            client.options.guiScale().set(WynnExtrasConfig.INSTANCE.customGUIScale);
        }

        if (!WynnExtrasConfig.INSTANCE.toggleBankOverlay) {
            if (WynncraftMenuService.isCurrentAny(
                    MenuType.ACCOUNT_BANK, MenuType.CHARACTER_BANK, MenuType.BOOKSHELF, MenuType.MISC_BUCKET)) {
                BankOverlay.currentOverlayType = BankOverlayType.NONE;
                BankOverlay.currentData = null;
            }
            return;
        }

        BankOverlay.updateOverlayType();
        if (BankOverlay.expectedOverlayType == null) {
            BankOverlay.expectedOverlayType = BankOverlay.currentOverlayType;
        }

        if (BankOverlay.currentOverlayType != BankOverlayType.NONE) {
            BankOverlay2.retryLoad();
            WynnExtras.updateTestInventory(menu.slots);
        }
    }
}
