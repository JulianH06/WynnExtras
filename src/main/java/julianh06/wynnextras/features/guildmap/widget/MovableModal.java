package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.ThemedButton;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** A port of SlateUI's MovableModal */
public class MovableModal extends Widget {
    private static final int TITLE_HEIGHT = 18;
    private static final int GRIP = 8;

    private String title;
    private final LayoutBox body;
    private final ThemedButton closeButton;
    private int minWidth = 80, minHeight = 50;
    private boolean movable = true, resizable = true;
    private boolean moving, resizing;
    private double grabX, grabY;
    private Runnable onClose;
    // Area the modal is kept inside while moved or resized; none until set
    private int boundsWidth = -1, boundsHeight = -1;

    public MovableModal(String title, int x, int y, int width, int height, LayoutBox body) {
        super(x, y, width, height);
        this.title = title;
        this.body = body;
        this.closeButton = new ThemedButton(0, 0, 14, 14, Text.literal("x"), this::close);
        addChild(body);
        addChild(closeButton);
        relayout();
    }

    public void title(String title) {
        this.title = title;
    }

    public LayoutBox body() {
        return body;
    }

    public MovableModal minSize(int width, int height) {
        minWidth = width;
        minHeight = height;

        return this;
    }

    public MovableModal movable(boolean movable) {
        this.movable = movable;

        return this;
    }

    public MovableModal resizable(boolean resizable) {
        this.resizable = resizable;

        return this;
    }

    /** Keeps the modal inside 0..width by 0..height while it is dragged or resized */
    public MovableModal bounds(int width, int height) {
        boundsWidth = width;
        boundsHeight = height;

        return this;
    }

    public MovableModal onClose(Runnable onClose) {
        this.onClose = onClose;

        return this;
    }

    public void close() {
        setVisible(false);
        
        if (onClose != null) {
            onClose.run();
        }
    }

    @Override
    protected void onResize(int newWidth, int newHeight) {
        relayout();
    }

    private void relayout() {
        if (body == null || closeButton == null) {
            return;
        }

        body.setBounds(x + 4, y + TITLE_HEIGHT + 2, width - 8, height - TITLE_HEIGHT - 6);
        body.layout();
        closeButton.setBounds(x + width - 17, y + 2, 14, 14);
    }

    public void clampTo(int screenWidth, int screenHeight) {
        int w = Math.min(width, screenWidth), h = Math.min(height, screenHeight);
        setBounds(Math.clamp(x, 0, Math.max(0, screenWidth - w)), Math.clamp(y, 0, Math.max(0, screenHeight - h)), w, h);
        relayout();
    }

    @Override
    protected void drawBackground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        relayout();
        UiTheme.drawPanel(ctx, ui, x, y, width, height);
        ui.fill(x + 1, y + TITLE_HEIGHT, x + width - 1, y + TITLE_HEIGHT + 1, UiTheme.BORDER);
        var renderer = MinecraftClient.getInstance().textRenderer;
        // Room is left for the close button and one more title bar button
        String shown = title;

        if (renderer.getWidth(title) > width - 42) {
            shown = renderer.trimToWidth(title, width - 48) + "...";
        }

        ui.drawTextWithShadow(renderer, shown, x + 6, y + (TITLE_HEIGHT - renderer.fontHeight) / 2 + 1, UiTheme.TEXT);
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {}

    @Override
    protected void drawForeground(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        if (!resizable) {
            return;
        }

        int color = resizing || overGrip(mouseX, mouseY) ? UiTheme.TEXT : UiTheme.MUTED;
        int right = x + width - 3, bottom = y + height - 3;

        for (int i = 0; i < 3; i++) {
            int offset = i * 3;
            ui.fill(right - 1 - offset, bottom - 1, right - offset, bottom, color);
            ui.fill(right - 1, bottom - 1 - offset, right, bottom - offset, color);
        }
    }

    private boolean overGrip(double mx, double my) {
        return mx >= x + width - GRIP && mx < x + width && my >= y + height - GRIP && my < y + height;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (!visible || !enabled) {
            return false;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && resizable && overGrip(mx, my)) {
            resizing = true;
            grabX = x + width - mx;
            grabY = y + height - my;

            return true;
        }
        
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        
        if (!contains((int) mx, (int) my)) {
            return false;
        }
        
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && movable && my < y + TITLE_HEIGHT) {
            moving = true;
            grabX = mx - x;
            grabY = my - y;
        }

        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (resizing) {
            int newWidth = (int) Math.round(mx + grabX) - x;
            int newHeight = (int) Math.round(my + grabY) - y;

            if (boundsWidth > 0) {
                newWidth = Math.min(newWidth, boundsWidth - x);
                newHeight = Math.min(newHeight, boundsHeight - y);
            }

            setSize(Math.max(minWidth, newWidth), Math.max(minHeight, newHeight));
            relayout();

            return true;
        }

        if (moving) {
            int newX = (int) Math.round(mx - grabX);
            int newY = (int) Math.round(my - grabY);

            if (boundsWidth > 0) {
                newX = Math.clamp(newX, 0, Math.max(0, boundsWidth - width));
                newY = Math.clamp(newY, 0, Math.max(0, boundsHeight - height));
            }

            translate(newX - x, newY - y);

            return true;
        }

        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (moving || resizing) {
            moving = resizing = false;

            return true;
        }
        
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        return super.mouseScrolled(mx, my, delta) || (visible && contains((int) mx, (int) my));
    }

    @Override
    protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }
}
