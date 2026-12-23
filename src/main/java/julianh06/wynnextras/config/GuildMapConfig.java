package julianh06.wynnextras.config;

/** Ported from SlateEco */
public class GuildMapConfig {
    public boolean openAnimation = true;
    public boolean reduceMotion = false;
    public boolean showTiles = true;
    public boolean showTerritories = true;
    public boolean showRoutes = true;
    public boolean showPlayer = true;
    public boolean showLabels = true;
    public boolean showTimers = true;
    public boolean onlyMyGuild = false;
    public boolean showAlerts = true;
    public boolean readTerritoryDetails = true;
    public boolean hideGuildContainer = true;
    public boolean labelTags = false;
    public String colorMode = "Guild";
    public boolean compactNumbers = true;
    // RueaES' throughput scale: negative is inverse logarithmic, 0 linear, positive logarithmic
    public double throughputCurve = 0;
    public boolean showHqStorage = true;
    public boolean throughputPerHour = false;
    public boolean alwaysShowRoute = true;
    public String style = "Normal";
    public boolean railAtBottom = true;
    public float territoryOpacity = 0.35f;
    public float routeWidth = 1.5f;
    public float tileOpacity = 1f;
    public boolean dimBackground = true;
    public float dimAmount = 0.35f;
    public String colorOre = "#ffb2b2";
    public String colorWood = "#5ce65c";
    public String colorFish = "#5ce6e6";
    public String colorCrops = "#e6e65c";
    public String colorNoResource = "#ffffff";
    public String colorDefenceVeryLow = "#006400";
    public String colorDefenceLow = "#32cd32";
    public String colorDefenceMedium = "#ffd400";
    public String colorDefenceHigh = "#ff8c00";
    public String colorDefenceVeryHigh = "#e02020";
    public String colorDefenceUnknown = "#808080";
    public String colorThroughputLow = "#324670";
    public String colorThroughputOwn = "#ff281e";
    public String colorThroughputMixed = "#ffdc28";
    public String colorThroughputForeign = "#28dc3c";
    public String colorProductionEmerald = "#55ff55";
    public String colorProductionResource = "#5555ff";
    public String colorProductionBoth = "#55ffff";
    public String colorProductionNone = "#808080";
    public String colorProductionAlert = "#ffff55";
    public String colorProductionStuck = "#ff5555";
    public String colorTreasuryLow = "#3cf23c";
    public String colorTreasuryMid = "#f2f23c";
    public String colorTreasuryHigh = "#f23c3c";
    public String colorUsageLow = "#ffe4f1";
    public String colorUsageMid = "#ff4fa3";
    public String colorUsageHigh = "#7a0040";
    public String colorImportanceLow = "#3cc850";
    public String colorImportanceMid = "#f0dc3c";
    public String colorImportanceHigh = "#e62d28";
    public String colorUnclaimed = "#505050";

    /** An opaque colour from "#rrggbb", grey when it does not parse */
    public static int argb(String hex) {
        try {
            return 0xFF000000 | Integer.parseInt(hex.replace("#", "").substring(0, 6), 16);
        } catch (RuntimeException e) {
            return 0xFF808080;
        }
    }

    /** From low through mid to high as t goes from 0 to 1 */
    public static int gradient(String low, String mid, String high, double t) {
        t = Math.clamp(t, 0, 1);

        if (t < 0.5) {
            return lerp(argb(low), argb(mid), t * 2);
        }

        return lerp(argb(mid), argb(high), (t - 0.5) * 2);
    }

    public static int lerp(int from, int to, double t) {
        int r = (int) Math.round((from >> 16 & 0xFF) + ((to >> 16 & 0xFF) - (from >> 16 & 0xFF)) * t);
        int g = (int) Math.round((from >> 8 & 0xFF) + ((to >> 8 & 0xFF) - (from >> 8 & 0xFF)) * t);
        int b = (int) Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);

        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
