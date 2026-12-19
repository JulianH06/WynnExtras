package julianh06.wynnextras.utils;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLMouse;

public final class InputUtils {
    private InputUtils() {}

    public static double mouseX(Minecraft client) {
        var window = client.getWindow();
        return client.mouseHandler.getScaledXPos(window) * window.getScreenWidth() / window.getGuiScaledWidth();
    }

    public static double mouseY(Minecraft client) {
        var window = client.getWindow();
        return client.mouseHandler.getScaledYPos(window) * window.getScreenHeight() / window.getGuiScaledHeight();
    }

    public static boolean isLeftButtonDown() {
        return (SDLMouse.SDL_GetMouseState(null, null) & SDLMouse.SDL_BUTTON_LMASK) != 0;
    }

    // WynnExtras widgets and container packets use zero-based left, right, middle buttons.
    public static int button(int sdlButton) {
        return switch (sdlButton) {
            case InputConstants.MOUSE_BUTTON_LEFT -> 0;
            case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> sdlButton - 1;
        };
    }
}
