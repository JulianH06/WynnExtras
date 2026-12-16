package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** During high ping or unresponsive server states */
public class StallDialog extends Widget {
    private static final int WIDTH = 220, HEIGHT = 74;
    private static final int ERROR_COLOR = 0xFFFF5555;

    private final ThemedButton retry = new ThemedButton(0, 0, 70, 18, Text.literal("Retry"), TerritorySession::retry);
    private final ThemedButton cancel = new ThemedButton(0, 0, 70, 18, Text.literal("Cancel"), TerritorySession::cancel);

    public StallDialog() {
        super(0, 0, WIDTH, HEIGHT);
        addChild(retry);
        addChild(cancel);
        setVisible(false);
    }

    public void update(int screenWidth, int screenHeight) {
        setVisible(TerritorySession.status() == TerritorySession.Status.STALLED);
        setBounds((screenWidth - WIDTH) / 2, (screenHeight - HEIGHT) / 2, WIDTH, HEIGHT);
        retry.setBounds(x + WIDTH / 2 - 76, y + HEIGHT - 24, 70, 18);
        cancel.setBounds(x + WIDTH / 2 + 6, y + HEIGHT - 24, 70, 18);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        UiTheme.drawPanel(ctx, ui, x, y, width, height);
        ui.drawCenteredTextWithShadow(renderer, "Server not responding", x + width / 2, y + 7, ERROR_COLOR);
        ui.drawCenteredTextWithShadow(renderer, "You can retry or cancel the operations", x + width / 2, y + 20, UiTheme.TEXT);
        String reason = renderer.trimToWidth(TerritorySession.stallReason(), width - 12);
        ui.drawCenteredTextWithShadow(renderer, reason, x + width / 2, y + 32, UiTheme.MUTED);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible) {
            return false;
        }

        super.mouseClicked(mx, my, button);

        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return visible;
    }
}
