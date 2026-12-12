package julianh06.wynnextras.features.shoppinglist.cart;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class ShoppingCart {
    private final LinkedHashMap<ShoppingEntry, Integer> entries = new LinkedHashMap<>();
    private final LinkedHashMap<ShoppingEntry, Integer> speedAmounts = new LinkedHashMap<>();
    public void add(ShoppingEntry entry, int amount) {
        add(entry, amount, speedAmount(entry, amount));
    }
    public void add(ShoppingEntry entry, int amount, int speedAmount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        if (speedAmount < 0 || speedAmount > amount) throw new IllegalArgumentException("invalid speed amount");
        int current = entries.getOrDefault(entry, 0);
        int total = Math.addExact(current, amount);
        int speedTotal = Math.addExact(speedAmounts.getOrDefault(entry, 0), speedAmount);
        entries.put(entry, total);
        speedAmounts.put(entry, speedTotal);
    }
    public void set(ShoppingEntry entry, int amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        entries.remove(entry);
        entries.put(entry, amount);
        speedAmounts.put(entry, speedAmount(entry, amount));
    }
    private static int speedAmount(ShoppingEntry entry, int amount) {
        return entry.type() == julianh06.wynnextras.features.shoppinglist.model.RequirementType.MATERIAL
                ? Math.max(1, amount / 2) : amount;
    }
    public int speedAmount(ShoppingEntry entry) { return speedAmounts.getOrDefault(entry, 0); }
    public boolean remove(ShoppingEntry entry) { speedAmounts.remove(entry); return entries.remove(entry) != null; }
    public boolean contains(ShoppingEntry entry) { return entries.containsKey(entry); }
    public int count(ShoppingEntry entry) { return entries.getOrDefault(entry, 0); }
    public Map<ShoppingEntry, Integer> entries() { return Collections.unmodifiableMap(entries); }
    public ShoppingCart copy() { ShoppingCart copy = new ShoppingCart(); copy.replaceWith(this); return copy; }
    public void replaceWith(ShoppingCart other) { entries.clear(); entries.putAll(other.entries); speedAmounts.clear(); speedAmounts.putAll(other.speedAmounts); }
}
