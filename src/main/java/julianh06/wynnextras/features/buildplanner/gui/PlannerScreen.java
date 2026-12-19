package julianh06.wynnextras.features.buildplanner.gui;

import julianh06.wynnextras.duck.WidgetRenderAccess;
import julianh06.wynnextras.utils.UI.WEScreen;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Common uniformly-scaled canvas for the builder, crafter and atlas workspaces. */
abstract class PlannerScreen extends WEScreen {
    private static final long UPDATE_NOTICE_MILLIS = 8_000L;
    private static final float UPDATE_NOTICE_TEXT_SCALE = 1.5F;
    private final Widget content = new PlannerCanvas(false);
    private final Widget foreground = new PlannerCanvas(true);
    private PendingTooltip pendingTooltip;
    private long updateNoticeUntil;

    protected PlannerScreen(Component title) {
        super(title);
    }

    @Override protected double getTargetScaleFactor() { return 2.0; }
    @Override protected int getMinLogicalWidth() { return (int) Math.round(1100 * scaleFactor); }
    @Override protected int getMinLogicalHeight() { return (int) Math.round(600 * scaleFactor); }

    @Override
    public void computeScaleAndOffsets() {
        super.computeScaleAndOffsets();
        scaleFactor = getTargetScaleFactor();
        if (ui != null) ui.updateContext(drawContext, scaleFactor, xStart, yStart);
    }

    @Override
    protected void init() {
        if (focusedWidget instanceof ThemedButton) setFocusedWidget(null);
        rootWidgets.removeIf(ThemedButton.class::isInstance);
        super.init();
        computeScaleAndOffsets();
        width = screenWidth;
        height = screenHeight;
    }

    @Override
    protected final void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ui.updateContext(context, 1.0, 0, 0);
        try {
            content.setBounds(0, 0, width, height);
            content.draw(context, mouseX, mouseY, delta, ui);
        } finally {
            ui.updateContext(context, scaleFactor, xStart, yStart);
        }
    }

    protected abstract void drawPlannerContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta);

    @Override
    protected final void drawForeground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        ui.updateContext(context, 1.0, 0, 0);
        try {
            foreground.setBounds(0, 0, width, height);
            foreground.draw(context, mouseX, mouseY, delta, ui);
            List<Component> buttonTooltip = ThemedButton.takePendingTooltip();
            if (pendingTooltip == null && buttonTooltip != null) {
                pendingTooltip = new PendingTooltip(buttonTooltip, null, mouseX, mouseY);
            }
            if (pendingTooltip != null) {
                PlannerTooltip.render(context, font, pendingTooltip.lines(), pendingTooltip.style(),
                        pendingTooltip.mouseX(), pendingTooltip.mouseY(), width, height, (float) matrixScale);
                pendingTooltip = null;
            }
        } finally {
            ui.updateContext(context, scaleFactor, xStart, yStart);
        }
    }

    protected void drawPlannerForeground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {}

    final void showDataUpdateNotice() {
        updateNoticeUntil = Util.getMillis() + UPDATE_NOTICE_MILLIS;
    }

    private void drawDataUpdateNotice() {
        if (Util.getMillis() >= updateNoticeUntil) return;
        String message = "WEBuilder data updated, the new data will be used the next time you open WEBuilder";
        int noticeWidth = Math.min(width - 24,
                Math.round(font.width(message) * UPDATE_NOTICE_TEXT_SCALE) + 24);
        int noticeHeight = Math.round(font.lineHeight * UPDATE_NOTICE_TEXT_SCALE) + 12;
        int x = (width - noticeWidth) / 2;
        int y = 40;
        ui.fill(x, y, x + noticeWidth, y + noticeHeight, 0xF0000000);
        ui.pushMatrix();
        ui.translate(width / 2.0F, y + noticeHeight / 2.0F);
        ui.scale(UPDATE_NOTICE_TEXT_SCALE, UPDATE_NOTICE_TEXT_SCALE);
        ui.drawCenteredTextWithShadow(font, Component.literal(message), 0,
                -font.lineHeight / 2, 0xFF00FF00);
        ui.popMatrix();
    }

    protected final void renderVanillaChildren(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        for (var child : children()) {
            if (child instanceof Renderable drawable) ((WidgetRenderAccess) context).wynnextras$extractAt(drawable, mouseX, mouseY);
        }
        for (Widget widget : rootWidgets) {
            if (widget instanceof ThemedButton button) button.draw(context, mouseX, mouseY, delta, ui);
        }
    }

    protected final ThemedButton addButton(ThemedButton button) {
        addRootWidget(button);
        return button;
    }

    protected final void removeButton(ThemedButton button) {
        removeRootWidget(button);
    }

    protected final void renderPlannerTooltip(GuiGraphicsExtractor context, List<Component> lines, int mouseX, int mouseY) {
        pendingTooltip = new PendingTooltip(lines, null, mouseX, mouseY);
    }

    protected final void renderPlannerTooltip(
            GuiGraphicsExtractor context, List<Component> lines, Identifier style, int mouseX, int mouseY) {
        pendingTooltip = new PendingTooltip(lines, style, mouseX, mouseY);
    }

    protected final MouseButtonEvent logicalClick(MouseButtonEvent click) {
        return new MouseButtonEvent(click.x() / matrixScale, click.y() / matrixScale, click.buttonInfo());
    }

    protected final double logicalCoordinate(double coordinate) {
        return coordinate / matrixScale;
    }

    private final class PlannerCanvas extends Widget {
        private final boolean foreground;

        private PlannerCanvas(boolean foreground) {
            this.foreground = foreground;
        }

        @Override
        protected void drawContent(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            if (foreground) {
                drawPlannerForeground(context, mouseX, mouseY, delta);
                drawDataUpdateNotice();
            }
            else drawPlannerContent(context, mouseX, mouseY, delta);
        }
    }

    private record PendingTooltip(List<Component> lines, Identifier style, int mouseX, int mouseY) {}
}
