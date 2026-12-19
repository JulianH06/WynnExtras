package julianh06.wynnextras.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import julianh06.wynnextras.event.CharInputEvent;
import julianh06.wynnextras.event.KeyInputEvent;
import julianh06.wynnextras.features.bankoverlay.BankOverlay2;
import julianh06.wynnextras.features.inventory.BankOverlay;
import julianh06.wynnextras.features.shoppinglist.ui.ShoppingListMenuExtension;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void wynnextras$keyPress(long window, int action, KeyEvent input, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (window != client.getWindow().handle()) return;
        int key = input.key();
        if (input.repeat()) action = InputConstants.REPEAT;
        if (ShoppingListMenuExtension.handleGlobalKeyInput(key, input.keycode(), action, input.modifiers())) {
            ci.cancel();
            return;
        }
        new KeyInputEvent(key, input.keycode(), action, input.modifiers()).post();
        if (!BankOverlay.isOverlayInputActive()) return;
        if (BankOverlay2.isAnyTextInputFocused() && client.options.keyInventory.matches(input)
                || key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
            ci.cancel();
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void wynnextras$charTyped(long window, CharacterEvent input, CallbackInfo ci) {
        if (window != Minecraft.getInstance().getWindow().handle()) return;
        char character = (char) input.codepoint();
        if (ShoppingListMenuExtension.handleGlobalCharTyped(character) || BankOverlay.handleScreenCharTyped(character)) {
            ci.cancel();
            return;
        }
        new CharInputEvent(character).post();
    }
}
