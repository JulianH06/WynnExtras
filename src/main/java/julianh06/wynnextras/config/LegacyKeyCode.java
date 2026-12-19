package julianh06.wynnextras.config;

import com.mojang.blaze3d.platform.InputConstants;
import com.google.gson.JsonObject;
import org.lwjgl.sdl.SDLScancode;

final class LegacyKeyCode {
    private LegacyKeyCode() {}

    // Only keys explicitly saved by the GLFW client need conversion. New defaults already use SDL.
    static void migrate(JsonObject config) {
        if (config.has("sdlKeyCodes")) return;
        for (String name : config.keySet()) {
            if (!name.endsWith("Key")) continue;
            var value = config.get(name);
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                config.addProperty(name, toScanCode(value.getAsInt()));
            }
        }
    }

    static int toScanCode(int key) {
        if (key >= 65 && key <= 90) return InputConstants.KEY_A + key - 65;
        if (key >= 49 && key <= 57) return InputConstants.KEY_1 + key - 49;
        if (key >= 290 && key <= 301) return InputConstants.KEY_F1 + key - 290;
        if (key >= 302 && key <= 313) return InputConstants.KEY_F13 + key - 302;
        if (key >= 321 && key <= 329) return InputConstants.KEY_NUMPAD1 + key - 321;
        return switch (key) {
            case 32 -> InputConstants.KEY_SPACE;
            case 39 -> InputConstants.KEY_APOSTROPHE;
            case 44 -> InputConstants.KEY_COMMA;
            case 45 -> InputConstants.KEY_MINUS;
            case 46 -> InputConstants.KEY_PERIOD;
            case 47 -> InputConstants.KEY_SLASH;
            case 48 -> InputConstants.KEY_0;
            case 59 -> InputConstants.KEY_SEMICOLON;
            case 61 -> InputConstants.KEY_EQUALS;
            case 91 -> InputConstants.KEY_LBRACKET;
            case 92 -> InputConstants.KEY_BACKSLASH;
            case 93 -> InputConstants.KEY_RBRACKET;
            case 96 -> InputConstants.KEY_GRAVE;
            case 161 -> SDLScancode.SDL_SCANCODE_NONUSBACKSLASH;
            case 256 -> InputConstants.KEY_ESCAPE;
            case 257 -> InputConstants.KEY_RETURN;
            case 258 -> InputConstants.KEY_TAB;
            case 259 -> InputConstants.KEY_BACKSPACE;
            case 260 -> InputConstants.KEY_INSERT;
            case 261 -> InputConstants.KEY_DELETE;
            case 262 -> InputConstants.KEY_RIGHT;
            case 263 -> InputConstants.KEY_LEFT;
            case 264 -> InputConstants.KEY_DOWN;
            case 265 -> InputConstants.KEY_UP;
            case 266 -> InputConstants.KEY_PAGEUP;
            case 267 -> InputConstants.KEY_PAGEDOWN;
            case 268 -> InputConstants.KEY_HOME;
            case 269 -> InputConstants.KEY_END;
            case 280 -> InputConstants.KEY_CAPSLOCK;
            case 281 -> InputConstants.KEY_SCROLLLOCK;
            case 282 -> InputConstants.KEY_NUMLOCK;
            case 283 -> InputConstants.KEY_PRINTSCREEN;
            case 284 -> InputConstants.KEY_PAUSE;
            case 320 -> InputConstants.KEY_NUMPAD0;
            case 330 -> SDLScancode.SDL_SCANCODE_KP_PERIOD;
            case 331 -> SDLScancode.SDL_SCANCODE_KP_DIVIDE;
            case 332 -> InputConstants.KEY_MULTIPLY;
            case 333 -> SDLScancode.SDL_SCANCODE_KP_MINUS;
            case 334 -> InputConstants.KEY_ADD;
            case 335 -> InputConstants.KEY_NUMPADENTER;
            case 336 -> InputConstants.KEY_NUMPADEQUALS;
            case 340 -> InputConstants.KEY_LSHIFT;
            case 341 -> InputConstants.KEY_LCONTROL;
            case 342 -> InputConstants.KEY_LALT;
            case 343 -> InputConstants.KEY_LGUI;
            case 344 -> InputConstants.KEY_RSHIFT;
            case 345 -> InputConstants.KEY_RCONTROL;
            case 346 -> InputConstants.KEY_RALT;
            case 347 -> InputConstants.KEY_RGUI;
            case 348 -> SDLScancode.SDL_SCANCODE_APPLICATION;
            default -> -1;
        };
    }
}
