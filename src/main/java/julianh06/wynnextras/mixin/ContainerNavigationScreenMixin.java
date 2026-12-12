package julianh06.wynnextras.mixin;

import julianh06.wynnextras.utils.containernav.ContainerNavigationRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents a menu owned by ContainerNavigation from becoming a visible client screen. */
@Mixin(MinecraftClient.class)
public class ContainerNavigationScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void wynnExtras$suppressNavigationScreen(Screen screen, CallbackInfo ci) {
        if (screen instanceof HandledScreen<?> handled && ContainerNavigationRuntime.suppress(handled))
            ci.cancel();
    }
}
