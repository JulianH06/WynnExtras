package julianh06.wynnextras.features.guildmap.widget;

import julianh06.wynnextras.config.GuildMapConfig;
import julianh06.wynnextras.config.WynnExtrasConfig;
import julianh06.wynnextras.core.WynnExtras;
import julianh06.wynnextras.features.buildplanner.gui.UiTheme;
import julianh06.wynnextras.features.guildmap.data.EconomyPreview;
import julianh06.wynnextras.features.guildmap.data.GuildProfile;
import julianh06.wynnextras.features.guildmap.data.GuildUsage;
import julianh06.wynnextras.utils.MinecraftUtils;
import julianh06.wynnextras.utils.UI.Widget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Ported from SlateEco's UsagePopup */
public class UsagePanel extends MovableModal {
    private static final long REFRESH_NANOS = 500_000_000L;
    private static final int RED = 0xFFFF5555;
    private static final int LIGHT_RED = 0xFFFF9090;
    // Storage that fills sooner than this is shown as already full
    static final double FULL_SOON_HOURS = 5 / 60.0;
    private static final int EMERALD_COLOR = 0xFF55FF55;
    private static final String[] NAMES = {"Emerald", "Ore", "Crop", "Wood", "Fish"};

    private final Supplier<GuildMapConfig> config;
    private final Table table = new Table();
    private final UsageRings rings = new UsageRings();
    private GuildUsage.Totals totals;
    private Consumer<String> onPick;
    private long refreshedAt;

    public UsagePanel(int x, int y, Supplier<GuildMapConfig> config) {
        super("Usage and production", x, y, 560, 170, LayoutBox.row().gap(10).align(LayoutBox.Align.STRETCH));
        this.config = config;
        body().add(table, Table.WIDTH, 0);
        body().add(rings, 0, 1);
        minSize(Table.WIDTH + 100, 150);
    }

    /** Runs with a resource type when its row or ring is clicked */
    public UsagePanel onPick(Consumer<String> onPick) {
        this.onPick = onPick;

        return this;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (visible && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && onPick != null) {
            String type = rings.hoveredType();

            if (type == null) {
                type = table.hoveredType();
            }

            if (type != null) {
                MinecraftUtils.playSoundUI(SoundEvents.UI_BUTTON_CLICK.value());
                onPick.accept(type);

                return true;
            }
        }

        return super.mouseClicked(mx, my, button);
    }

    public void update() {
        long now = System.nanoTime();

        if (!visible || totals != null && now - refreshedAt < REFRESH_NANOS) {
            return;
        }

        refreshedAt = now;
        totals = GuildUsage.compute();
        List<UsageRings.Ring> list = new ArrayList<>();

        for (int i = 0; i < GuildUsage.RESOURCES.size(); i++) {
            String type = GuildUsage.RESOURCES.get(i);
            long own = 0;

            if (totals.territory() != null) {
                own = totals.territory().getOrDefault(type, 0L);
            }

            list.add(new UsageRings.Ring(type, NAMES[i], totals.production().get(type), totals.usage().get(type), own, colorOf(type)));
        }

        rings.rings(list);
    }

    public List<Text> hoveredTooltip() {
        if (!visible) {
            return null;
        }

        List<Text> lines = rings.hoveredTooltip();

        if (lines == null) {
            lines = table.hoveredTooltip();
        }

        return lines;
    }

    @Override
    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    public int colorOf(String type) {
        GuildMapConfig c = config.get();
        String hex;

        switch (type) {
            case "ORE":
                hex = c.colorOre;
                break;

            case "WOOD":
                hex = c.colorWood;
                break;

            case "FISH":
                hex = c.colorFish;
                break;

            case "CROPS":
                hex = c.colorCrops;
                break;

            default:
                return EMERALD_COLOR;
        }

        try {
            return 0xFF000000 | Integer.parseInt(hex.replace("#", "").substring(0, 6), 16);
        } catch (RuntimeException e) {
            return UiTheme.TEXT;
        }
    }

    private String tributeNote(String type) {
        long tribute = totals.tribute().getOrDefault(type, 0L);

        if (tribute <= 0) {
            return "";
        }

        return " (incl. " + full(tribute) + " from tributes)";
    }

    public static String share(long part, long whole) {
        if (whole <= 0) {
            return "-";
        }

        return new DecimalFormat("0.#").format(part * 100.0 / whole) + "%";
    }

    public static String compact(long value) {
        if (!WynnExtrasConfig.INSTANCE.guildMap.compactNumbers) {
            return Long.toString(value);
        }

        long abs = Math.abs(value);
        String text;

        if (abs >= 1_000_000) {
            text = new DecimalFormat("0.##").format(abs / 1_000_000.0) + "M";
        } else if (abs >= 10_000) {
            text = new DecimalFormat("0.##").format(abs / 1000.0) + "k";
        } else {
            text = Long.toString(abs);
        }

        if (value < 0) {
            return "-" + text;
        }

        return text;
    }

    /**
     * Hours until the headquarters' storage of a resource fills (net above zero) or runs dry (below zero), counting
     * from when that storage was read; null when the storage is unknown or the net is zero
     */
    static Double hoursToLimit(String type, long net) {
        long[] storage = GuildProfile.hqStorage(type);

        if (storage == null || net == 0) {
            return null;
        }

        // A preview may change the HQ's storage upgrades
        if (EconomyPreview.active()) {
            long capacity = EconomyPreview.after().hqCapacity().getOrDefault(type, 0L);

            if (capacity > 0) {
                storage = new long[]{Math.min(storage[0], capacity), capacity};
            }
        }

        double stored = storage[0];
        Instant readAt = GuildProfile.hqStorageReadAt();

        if (readAt != null) {
            double hours = Duration.between(readAt, Instant.now()).toMillis() / 3_600_000.0;
            stored = Math.clamp(stored + net * hours, 0, storage[1]);
        }

        if (net > 0) {
            return (storage[1] - stored) / net;
        }

        return stored / -net;
    }

    /** "45m", "3h 20m", "2d 5h" */
    static String duration(double hours) {
        long minutes = Math.round(hours * 60);

        if (minutes < 60) {
            return minutes + "m";
        }

        if (minutes < 24 * 60) {
            return minutes / 60 + "h " + minutes % 60 + "m";
        }

        return minutes / (24 * 60) + "d " + minutes / 60 % 24 + "h";
    }

    static String full(long value) {
        return new DecimalFormat("#,##0").format(value);
    }

    private final class Table extends Widget {
        static final int NAME = 48, NUMBER = 58, PERCENT = 44, TIMER = 60;
        static final int WIDTH = NAME + NUMBER * 3 + TIMER + PERCENT * 2;
        static final int ROW = 13;
        // Name, production, usage, net, HQ timer, usage share, open territory share
        private static final int[] COLUMNS = {NAME, NUMBER, NUMBER, NUMBER, TIMER, PERCENT, PERCENT};
        private static final String[] HEADERS = {"", "Production", "Usage", "Net", "HQ time", "%"};

        private List<Text> hoverLines;
        private String hoverType;

        Table() {
            super(0, 0, WIDTH, ROW * 7);
        }

        List<Text> hoveredTooltip() {
            return hoverLines;
        }

        String hoveredType() {
            return hoverType;
        }

        @Override
        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
        }

        @Override
        protected void drawContent(DrawContext ctx, int mouseX, int mouseY, float tickDelta) {
            TextRenderer renderer = MinecraftClient.getInstance().textRenderer;
            hoverLines = null;
            hoverType = null;

            for (int c = 0; c < HEADERS.length; c++) {
                cell(renderer, c, 0, HEADERS[c], UiTheme.MUTED);
            }

            boolean withTerritory = totals != null && totals.territory() != null;

            if (withTerritory) {
                cell(renderer, 6, 0, "T%", UiTheme.MUTED);
            }

            ui.fill(x, y + ROW - 2, x + width, y + ROW - 1, UiTheme.BORDER);

            if (totals == null) {
                return;
            }

            for (int i = 0; i < GuildUsage.RESOURCES.size(); i++) {
                String type = GuildUsage.RESOURCES.get(i);
                long produced = totals.production().get(type), used = totals.usage().get(type);
                long net = produced - used;
                int row = i + 1;
                int netColor = UiTheme.TEXT;
                int percentColor = UiTheme.TEXT;
                String percent = "0%";

                if (net < 0) {
                    netColor = RED;
                }

                if (produced > 0) {
                    double share = used * 100.0 / produced;
                    percent = new DecimalFormat("0.#").format(share) + "%";

                    if (share > 100) {
                        percentColor = RED;
                    }
                } else if (used > 0) {
                    percent = "∞";
                    percentColor = RED;
                }

                cell(renderer, 0, row, NAMES[i], colorOf(type));
                cell(renderer, 1, row, compact(produced), UiTheme.TEXT);
                cell(renderer, 2, row, compact(used), UiTheme.TEXT);
                cell(renderer, 3, row, compact(net), netColor);
                Double hours = hoursToLimit(type, net);
                String timer = "-";
                int timerColor = UiTheme.MUTED;
                String timerLine = null;

                if (hours != null && net > 0) {
                    timerColor = UiTheme.TEXT;
                    timer = duration(hours);
                    timerLine = "HQ storage full in " + timer;

                    if (hours <= FULL_SOON_HOURS) {
                        timer = "Full";
                        timerLine = "HQ storage is full";
                    }
                } else if (hours != null) {
                    timerColor = LIGHT_RED;
                    timer = duration(hours);
                    timerLine = "HQ storage empty in " + timer;

                    if (hours <= 0) {
                        timer = "Empty";
                        timerLine = "HQ storage is empty";
                    }
                }

                cell(renderer, 4, row, timer, timerColor);
                cell(renderer, 5, row, percent, percentColor);
                long own = 0;

                if (withTerritory) {
                    own = totals.territory().getOrDefault(type, 0L);
                    cell(renderer, 6, row, share(own, produced), UiTheme.TEXT);
                }

                int top = y + row * ROW;

                if (hovered && mouseY >= top && mouseY < top + ROW) {
                    hoverType = type;
                    ui.fill(x, top, x + width, top + ROW, UiTheme.withAlpha(0xFFFFFF, 0x18));
                    List<Text> lines = new ArrayList<>();
                    lines.add(Text.literal(NAMES[i]).withColor(colorOf(type) & 0xFFFFFF));
                    lines.add(Text.literal("Production: " + full(produced) + " / h" + tributeNote(type)));
                    lines.add(Text.literal("Usage: " + full(used) + " / h"));
                    lines.add(Text.literal("Net: " + full(net) + " / h"));
                    long[] storage = GuildProfile.hqStorage(type);

                    if (storage != null) {
                        lines.add(Text.literal("HQ storage: " + full(storage[0]) + " / " + full(storage[1])));
                    }

                    if (timerLine != null) {
                        lines.add(Text.literal(timerLine).withColor(timerColor & 0xFFFFFF));
                    }

                    if (withTerritory) {
                        lines.add(Text.literal(totals.territoryName() + ": " + full(own) + " / h (" + share(own, produced) + ")"));
                    }

                    lines.add(Text.literal("Click to show its users on the map").withColor(UiTheme.MUTED & 0xFFFFFF));
                    hoverLines = lines;
                }
            }

            String footer = totals.territories() + " territories";

            if (totals.territories() == 0) {
                footer = "Waiting for the Territories menu";
            }

            ui.drawTextWithShadow(renderer, footer, x, y + 6 * ROW + 3, UiTheme.MUTED);
        }

        private void cell(TextRenderer renderer, int column, int row, String text, int color) {
            int left = x;

            for (int c = 0; c < column; c++) {
                left += COLUMNS[c];
            }

            int columnWidth = COLUMNS[column];

            int textX = left;

            if (column > 0) {
                textX = left + columnWidth - renderer.getWidth(text) - 2;
            }

            ui.drawTextWithShadow(renderer, text, textX, y + row * ROW + 1, color);
        }
    }
}
