package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class Murder extends Game {
    private UUID murderer, detective;
    private final Map<UUID, Integer> coins = new HashMap<>();
    private final Map<Location, Item> drops = new HashMap<>();
    private int coinTimer;

    public Murder(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        List<Player> list = online(alive);
        Collections.shuffle(list);
        if (list.size() < 2) { stop(); return; }
        murderer = list.get(0).getUniqueId();
        detective = list.get(1).getUniqueId();
        for (Player p : list) {
            String role = p.getUniqueId().equals(murderer) ? "murderer" : p.getUniqueId().equals(detective) ? "detective" : "innocent";
            title(p, plugin.text.get(p, "role-" + role), "");
        }
        list.get(0).getInventory().setItem(1, new ItemStack(Material.IRON_SWORD));
        bow(list.get(1), arena.num("arrows"));
        spawnCoins();
    }

    private void bow(Player p, int arrows) {
        if (!p.getInventory().contains(Material.BOW)) p.getInventory().addItem(new ItemStack(Material.BOW));
        p.getInventory().addItem(new ItemStack(Material.ARROW, arrows));
    }

    private void spawnCoins() {
        Material m = Material.matchMaterial(arena.str("coin-item"));
        for (Location l : arena.locs("coins")) {
            Item old = drops.get(l);
            if (old != null && old.isValid()) continue;
            Item item = l.getWorld().dropItem(l, new ItemStack(m == null ? Material.GOLD_INGOT : m));
            item.setVelocity(new org.bukkit.util.Vector());
            item.setPersistent(false);
            drops.put(l, item);
        }
    }

    public void onPickup(Player p, Item item) {
        if (state != State.RUNNING || !drops.containsValue(item) || !alive.contains(p.getUniqueId())) return;
        if (p.getUniqueId().equals(murderer) || p.getUniqueId().equals(detective)) return;
        item.remove();
        int need = arena.num("coins-for-bow"), have = coins.merge(p.getUniqueId(), 1, Integer::sum);
        bar(p, plugin.text.get(p, "coins", "count", have, "max", need));
        if (have >= need) { coins.put(p.getUniqueId(), 0); bow(p, 1); }
    }

    @Override protected void onSecond() {
        if (++coinTimer >= arena.num("coin-respawn")) { coinTimer = 0; spawnCoins(); }
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        e.setCancelled(true);
        if (attacker == null || attacker.equals(victim)) return;
        boolean arrow = e.getCause() == EntityDamageEvent.DamageCause.PROJECTILE;
        boolean stab = attacker.getUniqueId().equals(murderer)
            && attacker.getInventory().getItemInMainHand().getType() == Material.IRON_SWORD;
        if (!arrow && !stab) return;
        boolean mistake = arrow && !victim.getUniqueId().equals(murderer) && attacker.getUniqueId().equals(detective);
        eliminate(victim);
        if (mistake && arena.flag("detective-dies-on-mistake")) eliminate(attacker);
    }

    @Override protected void checkWin() {
        if (!alive.contains(murderer)) innocentsWin();
        else if (alive.size() == 1) end(List.of(murderer));
    }

    @Override protected void timeUp() { innocentsWin(); }

    private void innocentsWin() {
        List<UUID> team = new ArrayList<>(players);
        team.remove(murderer);
        end(team);
    }

    @Override protected boolean isDraw() { return false; }

    @Override protected void onCleanup() {
        drops.values().forEach(Item::remove);
        drops.clear();
    }
}
