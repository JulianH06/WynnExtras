package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;

/** Easing shared by the guild map's widgets; with reduce motion on, everything lands at once */
public final class Motion {
    private Motion() {}

    public static boolean reduced() {
        return WynnExtrasConfig.INSTANCE.guildMap.reduceMotion;
    }

    /** Exponential follow, or the target itself with reduce motion on */
    static float approach(float current, float target, float speed, float elapsedSeconds) {
        if (reduced()) {
            return target;
        }

        return UiTheme.approach(current, target, speed, elapsedSeconds);
    }

    /** Moves from 0 towards 1, or back, by {@code amount} */
    static float advance(float value, boolean up, float amount) {
        if (up) {
            return Math.min(1, value + amount);
        }

        return Math.max(0, value - amount);
    }

    /** Smoothstep, the same forwards and backwards so a fade can turn around halfway without a jump */
    static float easeInOut(float t) {
        return t * t * (3 - 2 * t);
    }

    /** Starts fast, so a colour that is retargeted every frame still keeps moving */
    static float easeOut(float t) {
        float rest = 1 - t;

        return 1 - rest * rest * rest;
    }
}
