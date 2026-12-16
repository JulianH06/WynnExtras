package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.RouteIndex;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public class IndexDialog extends Widget {
    private static final int WIDTH = 230, HEIGHT = 74;
    private static final int WARN_COLOR = 0xFFFFD166;

    private final ThemedButton index = new ThemedButton(0, 0, 70, 18, Text.literal("Index"), RouteIndex::approve);
    private final ThemedButton later = new ThemedButton(0, 0, 70, 18, Text.literal("Not now"), RouteIndex::decline);

    public IndexDialog() {
        super(0, 0, WIDTH, HEIGHT);
        index.setHoverText(Text.literal("Reads each territory's trading route one at a time"));
        later.setHoverText(Text.literal("Uses calculated routes"));
        addChild(index);
        addChild(later);
        setVisible(false);
    }

    public void update(int screenWidth, int screenHeight, boolean blocked) {
        setVisible(!blocked && RouteIndex.needsApproval());
        setBounds((screenWidth - WIDTH) / 2, (screenHeight - HEIGHT) / 2, WIDTH, HEIGHT);
        index.setBounds(x + WIDTH / 2 - 76, y + HEIGHT - 24, 70, 18);
        later.setBounds(x + WIDTH / 2 + 6, y + HEIGHT - 24, 70, 18);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
        UiTheme.drawPanel(ctx, ui, x, y, width, height);
        ui.drawCenteredTextWithShadow(renderer, "Indexing needed", x + width / 2, y + 7, WARN_COLOR);
        String text = "This can take a while to index " + RouteIndex.pendingChecks() + " territories";
        ui.drawCenteredTextWithShadow(renderer, renderer.trimToWidth(text, width - 12), x + width / 2, y + 22, UiTheme.TEXT);
        ui.drawCenteredTextWithShadow(renderer, "Routes need tiebreak", x + width / 2, y + 34, UiTheme.MUTED);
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
