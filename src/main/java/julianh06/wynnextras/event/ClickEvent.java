package julianh06.wynnextras.event;

import julianh06.wynnextras.utils.InputUtils;
import julianh06.wynnextras.event.api.WEEvent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public class ClickEvent extends WEEvent {
    private static boolean wasLeftPressed = false;

    public double mouseX;
    public double mouseY;

    public ClickEvent(double mouseX, double mouseY) {
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean isLeftPressed = InputUtils.isLeftButtonDown();

            if (isLeftPressed && !wasLeftPressed) {
                new ClickEvent(InputUtils.mouseX(client), InputUtils.mouseY(client)).post();
            }

            wasLeftPressed = isLeftPressed;
        });
    }
}
