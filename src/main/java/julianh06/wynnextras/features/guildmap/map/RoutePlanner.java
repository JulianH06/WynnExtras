package julianh06.wynnextras.features.guildmap.map;

import julianh06.wynnextras.features.guildmap.data.TerritoryData.TerritoryView;
import julianh06.wynnextras.features.guildmap.data.TerritorySession;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

public final class RoutePlanner {
    public static final int MAX_ROUTES = 256;
    private static final int OWN_COST = 100;
    private static final int UNKNOWN_TAX = 70;
    private static final double THIRD_GUILD_FACTOR = 1.7;

    private final Map<String, List<String>> links = new HashMap<>();
    // Each territory's own list first, as NiaMod walks it, then links only the other side lists
    private final Map<String, List<String>> ordered = new HashMap<>();
    private final Map<String, String> owners = new HashMap<>();
    private final String guild;

    public RoutePlanner(List<TerritoryView> views, String guild) {
        this.guild = guild;
        Map<String, Set<String>> both = new HashMap<>();

        for (TerritoryView t : views) {
            owners.put(t.name(), t.prefix());
            both.computeIfAbsent(t.name(), k -> new LinkedHashSet<>());
        }

        for (TerritoryView t : views) {
            for (String other : t.routes()) {
                if (!owners.containsKey(other)) {
                    continue;
                }

                both.get(t.name()).add(other);
                both.get(other).add(t.name());
            }
        }

        for (Map.Entry<String, Set<String>> e : both.entrySet()) {
            links.put(e.getKey(), List.copyOf(e.getValue()));
        }

        for (TerritoryView t : views) {
            Set<String> order = new LinkedHashSet<>();

            for (String other : t.routes()) {
                if (owners.containsKey(other)) {
                    order.add(other);
                }
            }

            order.addAll(both.get(t.name()));
            ordered.put(t.name(), List.copyOf(order));
        }
    }

    public List<String> neighbours(String territory) {
        return links.getOrDefault(territory, List.of());
    }

    public boolean own(String territory) {
        String owner = owners.get(territory);

        return owner != null && guild != null && owner.equalsIgnoreCase(guild);
    }

    private int cost(String to, boolean fastest) {
        if (fastest || own(to)) {
            return OWN_COST;
        }

        int tax = TerritorySession.knownTax(to, owners.get(to));

        if (tax < 0) {
            tax = UNKNOWN_TAX;
        }

        return OWN_COST + Math.clamp(tax, 0, 100);
    }

    public List<String> niaPath(String start, String target) {
        if (!links.containsKey(start) || !links.containsKey(target)) {
            return List.of();
        }

        if (start.equals(target)) {
            return List.of(start);
        }

        record Entry(String name, double cost, int distance) {}
        PriorityQueue<Entry> queue = new PriorityQueue<>(Comparator.comparingDouble(Entry::cost)
                .thenComparingInt(Entry::distance));
        Map<String, String> parents = new HashMap<>();
        String startGuild = guildOf(start), endGuild = guildOf(target);
        queue.add(new Entry(start, 1.0, 0));
        parents.put(start, start);

        while (!queue.isEmpty()) {
            Entry next = queue.poll();

            for (String conn : ordered.getOrDefault(next.name(), List.of())) {
                if (parents.containsKey(conn)) {
                    continue;
                }

                parents.put(conn, next.name());

                if (conn.equals(target)) {
                    return walkBack(parents, start, target);
                }

                double cost = next.cost();
                String connGuild = guildOf(conn);

                if (connGuild == null || !connGuild.equals(startGuild) && !connGuild.equals(endGuild)) {
                    cost *= THIRD_GUILD_FACTOR;
                }

                queue.add(new Entry(conn, cost, next.distance() + 1));
            }
        }

        return List.of();
    }

    private String guildOf(String territory) {
        String owner = owners.get(territory);

        if (owner == null || owner.isEmpty()) {
            return null;
        }

        return owner.toLowerCase(java.util.Locale.ROOT);
    }

    /** RueaES' A* implementation */
    public List<String> astar(String start, String target, boolean fastest) {
        if (!links.containsKey(start) || !links.containsKey(target)) {
            return List.of();
        }

        if (start.equals(target)) {
            return List.of(start);
        }

        Map<String, Integer> heuristic = heuristic(target);
        Map<String, Integer> g = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        Set<String> visited = new HashSet<>();
        record Node(String name, int f, long sequence) {}
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> {
            if (a.f() != b.f()) {
                return Integer.compare(a.f(), b.f());
            }

            return Long.compare(a.sequence(), b.sequence());
        });
        long sequence = 0;
        g.put(start, 0);
        queue.add(new Node(start, heuristic.getOrDefault(start, 0), sequence++));

        while (!queue.isEmpty()) {
            String current = queue.poll().name();

            if (!visited.add(current)) {
                continue;
            }

            if (current.equals(target)) {
                return walkBack(previous, start, target);
            }

            for (String next : neighbours(current)) {
                if (visited.contains(next)) {
                    continue;
                }

                int tentative = g.get(current) + cost(next, fastest);
                Integer existing = g.get(next);

                if (existing == null || tentative < existing) {
                    g.put(next, tentative);
                    previous.put(next, current);
                    queue.add(new Node(next, tentative + heuristic.getOrDefault(next, 0), sequence++));
                }
            }
        }

        return List.of();
    }

    private Map<String, Integer> heuristic(String target) {
        Map<String, Integer> hops = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        hops.put(target, 0);
        queue.add(target);

        while (!queue.isEmpty()) {
            String current = queue.poll();

            for (String previous : neighbours(current)) {
                if (hops.containsKey(previous)) {
                    continue;
                }

                hops.put(previous, (hops.get(current) + 1) * OWN_COST);
                queue.add(previous);
            }
        }

        return hops;
    }

    private static List<String> walkBack(Map<String, String> previous, String start, String target) {
        List<String> path = new ArrayList<>();
        String at = target;

        while (at != null) {
            path.add(at);

            if (at.equals(start)) {
                break;
            }

            at = previous.get(at);
        }

        Collections.reverse(path);

        return path;
    }

    /** RueaES' port of FindAllCheapestRoutes and FindAllFastestRoutes */
    public List<List<String>> allCheapest(String start, String target, boolean fastest) {
        if (!links.containsKey(start) || !links.containsKey(target)) {
            return List.of();
        }

        if (start.equals(target)) {
            return List.of(List.of(start));
        }

        Map<String, Integer> distance = new HashMap<>();
        Map<String, List<String>> predecessors = new HashMap<>();
        Set<String> visited = new HashSet<>();
        record Node(String name, int cost) {}
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> Integer.compare(a.cost(), b.cost()));
        distance.put(start, 0);
        queue.add(new Node(start, 0));

        while (!queue.isEmpty()) {
            String current = queue.poll().name();

            if (!visited.add(current)) {
                continue;
            }

            for (String next : neighbours(current)) {
                int reached = distance.get(current) + cost(next, fastest);
                Integer existing = distance.get(next);

                if (existing == null || reached < existing) {
                    distance.put(next, reached);
                    predecessors.put(next, new ArrayList<>(List.of(current)));
                    queue.add(new Node(next, reached));
                } else if (reached == existing && !predecessors.get(next).contains(current)) {
                    predecessors.get(next).add(current);
                }
            }
        }

        if (!distance.containsKey(target)) {
            return List.of();
        }

        List<List<String>> routes = new ArrayList<>();
        enumerate(target, start, predecessors, new ArrayList<>(), new HashSet<>(), routes);

        return routes;
    }

    private static void enumerate(String node, String start, Map<String, List<String>> predecessors, List<String> path,
                                  Set<String> onPath, List<List<String>> out) {
        if (out.size() >= MAX_ROUTES || !onPath.add(node)) {
            return;
        }

        path.add(node);

        if (node.equals(start)) {
            List<String> route = new ArrayList<>(path);
            Collections.reverse(route);
            out.add(List.copyOf(route));
        } else {
            for (String previous : predecessors.getOrDefault(node, List.of())) {
                enumerate(previous, start, predecessors, path, onPath, out);
            }
        }

        path.removeLast();
        onPath.remove(node);
    }
}
