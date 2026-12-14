package julianh06.wynnextras.features.guildmap.data;

import julianh06.wynnextras.annotations.WEModule;
import julianh06.wynnextras.event.ChatEvent;
import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.wynncraft.state.TerritoryState;
import net.neoforged.bus.api.SubscribeEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@WEModule
public final class GuildWarTimers {

    public static final Duration COOLDOWN_LENGTH = Duration.ofMinutes(10);
    // "The war for X will start in N minutes."
    private static final Pattern WAR_MESSAGE = Pattern.compile("The war for (?<territory>.+?) will start in (?:(?<m>\\d+) minutes?)?(?: and )?(?:(?<s>\\d+) seconds?)?\\.\\s*$");
    private static final Pattern CAPTURED_MESSAGE = Pattern.compile("\\[(?<guild>.+?)] (?:has )?captured the territory (?<territory>.+?)\\.\\s*$");
    private static final Pattern DEFENCE_MESSAGE = Pattern.compile("(?<territory>[^\\[\\]:]+?) defense is (?<level>Very Low|Low|Medium|High|Very High)\\b");
    private static final Pattern FORMAT_CODE = Pattern.compile("§[0-9a-fk-or]");

    private static final Map<String, Instant> ATTACKS = new HashMap<>();
    private static final Map<String, Instant> CAPTURES = new HashMap<>();
    private static final AtomicInteger VERSION = new AtomicInteger();

    public static int version() {
        return VERSION.get();
    }

    @SubscribeEvent
    public void onChat(ChatEvent event) {
        onMessage(FORMAT_CODE.matcher(event.message.getString()).replaceAll(""));
    }

    public static void onMessage(String message) {
        if (message == null || message.isEmpty()) {
            return;
        }

        Instant now = Instant.now();
        Matcher war = WAR_MESSAGE.matcher(message);
        
        if (war.find() && (war.group("m") != null || war.group("s") != null)) {
            Instant end = now;
            
            if (war.group("m") != null) {
                end = end.plus(Duration.ofMinutes(Integer.parseInt(war.group("m"))));
            }
            
            if (war.group("s") != null) {
                end = end.plusSeconds(Integer.parseInt(war.group("s")));
            }

            synchronized (ATTACKS) {
                ATTACKS.put(war.group("territory").trim(), end);
            }

            VERSION.incrementAndGet();
        
            return;
        }
        
        Matcher captured = CAPTURED_MESSAGE.matcher(message);
        
        if (captured.find()) {
            String territory = captured.group("territory").trim();

            synchronized (ATTACKS) {
                ATTACKS.remove(territory);
                CAPTURES.put(territory, now);
            }

            VERSION.incrementAndGet();

            return;
        }

        Matcher defence = DEFENCE_MESSAGE.matcher(message);

        if (defence.find()) {
            TerritoryState.cacheDefense(defence.group("territory").trim(), defence.group("level"));
            VERSION.incrementAndGet();
        }
    }

    public static Optional<Duration> attackRemaining(String territory, Instant now) {
        synchronized (ATTACKS) {
            Instant end = ATTACKS.get(territory);
            Optional<Duration> cooldown;

            if (end != null && end.isAfter(now)) {
                cooldown = Optional.of(Duration.between(now, end));
            } else {
                cooldown = Optional.empty();
            }

            return cooldown;
        }
    }

    public static Optional<String> defence(String territory) {
        return TerritoryState.defense(territory);
    }

    public static Optional<Duration> cooldownRemaining(TerritoryView t, Instant now) {
        Instant capturedAt = t.acquired();

        synchronized (ATTACKS) {
            Instant chat = CAPTURES.get(t.name());

            if (chat != null && (capturedAt == null || chat.isAfter(capturedAt))) {
                capturedAt = chat;
            }
        }

        if (capturedAt == null) {
            return Optional.empty();
        }

        Duration left = Duration.between(now, capturedAt.plus(COOLDOWN_LENGTH));

        return left.isNegative() || left.isZero() ? Optional.empty() : Optional.of(left);
    }

    public static List<Map.Entry<String, Duration>> activeAttacks(Instant now) {
        synchronized (ATTACKS) {
            ATTACKS.values().removeIf(end -> !end.isAfter(now));
            return ATTACKS.entrySet().stream()
                    .map(e -> Map.entry(e.getKey(), Duration.between(now, e.getValue())))
                    .sorted(Map.Entry.comparingByValue())
                    .toList();
        }
    }
}
