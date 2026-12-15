package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** The headquarters' storage in a screen corner: what is stored and how long until it fills or runs dry */
public class HqStorageBox extends Widget {
    private static final long REFRESH_NANOS = 500_000_000L;
    private static final int ROW = 11, PAD = 5, LIGHT_RED = 0xFFFF9090;

    private record Line(int index, String amount, String timer, int timerColor) {}

    private final IntUnaryOperator resourceColor;
    private List<Line> lines = List.of();
    private long refreshedAt;

    public HqStorageBox(IntUnaryOperator resourceColor) {
        super(0, 0, 10, 10);
        this.resourceColor = resourceColor;
    }

    /** Places the box with its top left corner at {@code left, top}; hidden while the HQ's storage is unknown */
    public void update(int left, int top, boolean enabled) {
        long now = System.nanoTime();

        if (now - refreshedAt >= REFRESH_NANOS) {
            refreshedAt = now;
            lines = read();
        }

        setVisible(enabled && !lines.isEmpty());

        if (!isVisible()) {
            return;
        }

        TextRenderer r = MinecraftClient.getInstance().textRenderer;
        int names = 0, amounts = 0, timers = 0;

        for (Line l : lines) {
            names = Math.max(names, tw(r, GuildUsage.displayName(GuildUsage.RESOURCES.get(l.index()))));
            amounts = Math.max(amounts, tw(r, l.amount()));
            timers = Math.max(timers, tw(r, l.timer()));
        }

        int w = Math.max(tw(r, "HQ storage"), names + 8 + amounts + 8 + timers) + PAD * 2;
        setBounds(left, top, w, ROW * (lines.size() + 1) + PAD * 2 - 1);
    }

    private List<Line> read() {
        List<Line> out = new ArrayList<>();

        if (!GuildProfile.isKnown()) {
            return out;
        }

        GuildUsage.Totals totals = GuildUsage.compute();

        for (int i = 0; i < GuildUsage.RESOURCES.size(); i++) {
            String type = GuildUsage.RESOURCES.get(i);
            long[] storage = GuildProfile.hqStorage(type);

            if (storage == null) {
                continue;
            }

            long net = totals.production().get(type) - totals.usage().get(type);
            Double hours = UsagePanel.hoursToLimit(type, net);
            String timer = "-";
            int color = UiTheme.MUTED;

            if (hours != null && net > 0) {
                timer = "full in " + UsagePanel.duration(hours);
                color = UiTheme.TEXT;

                if (hours <= UsagePanel.FULL_SOON_HOURS) {
                    timer = "full";
                }
            } else if (hours != null) {
                timer = "empty in " + UsagePanel.duration(hours);
                color = LIGHT_RED;

                if (hours <= 0) {
                    timer = "empty";
                }
            }

            out.add(new Line(i, UsagePanel.compact(storage[0]) + "/" + UsagePanel.compact(storage[1]), timer, color));
        }

        return out;
    }

    private int tw(TextRenderer r, String text) {
        // Sized every frame from the screen, which can come before the first draw hands the box its UI
        float scale = 1;

        if (ui != null) {
            scale = ui.getScaleFactorF();
        }

        return Math.round(r.getWidth(text) * scale);
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return false;
    }

    @Override
    protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
        TextRenderer r = MinecraftClient.getInstance().textRenderer;
        UiTheme.drawRoundedBox(ctx, ui, x, y, width, height, UiTheme.withAlpha(UiTheme.PANEL, 0x8C),
                UiTheme.withAlpha(UiTheme.BORDER, 0xB0));
        ui.drawTextWithShadow(r, "HQ storage", x + PAD, y + PAD, UiTheme.MUTED);
        int names = 0;

        for (Line l : lines) {
            names = Math.max(names, tw(r, GuildUsage.displayName(GuildUsage.RESOURCES.get(l.index()))));
        }

        int amountsRight = x + PAD + names + 8;

        for (Line l : lines) {
            amountsRight = Math.max(amountsRight, x + PAD + names + 8 + tw(r, l.amount()));
        }

        for (int i = 0; i < lines.size(); i++) {
            Line l = lines.get(i);
            int top = y + PAD + (i + 1) * ROW;
            ui.drawTextWithShadow(r, GuildUsage.displayName(GuildUsage.RESOURCES.get(l.index())), x + PAD, top,
                    resourceColor.applyAsInt(l.index()));
            ui.drawTextWithShadow(r, l.amount(), amountsRight - tw(r, l.amount()), top, UiTheme.TEXT);
            ui.drawTextWithShadow(r, l.timer(), x + width - PAD - tw(r, l.timer()), top, l.timerColor());
        }
    }
}
