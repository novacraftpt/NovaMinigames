package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class TopKiller extends Game {
    private final Map<UUID, Integer> kills = new HashMap<>();

    public TopKiller(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() { online(alive).forEach(this::kit); }

    private void kit(Player p) { give(plugin, arena, p); }

    static void give(NovaMinigames plugin, Arena arena, Player p) {
        p.getInventory().clear();
        List<String> items = arena.list("kit");
        if (items.isEmpty()) items = plugin.getConfig().getStringList("games.topkiller.kit");
        for (String s : items) { ItemStack i = item(s); if (i != null) p.getInventory().addItem(i); }
        List<String> armor = arena.list("armor"); // botas, calças, peitoral, capacete
        if (armor.isEmpty()) armor = plugin.getConfig().getStringList("games.topkiller.armor");
        ItemStack[] set = new ItemStack[4];
        for (int i = 0; i < 4 && i < armor.size(); i++) set[i] = item(armor.get(i));
        p.getInventory().setArmorContents(set);
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        if (e.getFinalDamage() < victim.getHealth()) return;
        e.setCancelled(true);
        if (attacker != null && !attacker.equals(victim)) {
            kills.merge(attacker.getUniqueId(), 1, Integer::sum);
            plugin.store.add(attacker.getUniqueId(), "kills", 1);
            online(alive).forEach(this::score); // o lugar dos outros também pode mudar
        }
        respawn(victim);
    }

    private void respawn(Player p) {
        List<Location> spawns = arena.locs("spawns.game");
        p.setHealth(p.getMaxHealth());
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.teleport(spawns.get(random.nextInt(spawns.size())));
        kit(p);
    }

    private void score(Player p) {
        int mine = kills.getOrDefault(p.getUniqueId(), 0);
        long place = 1 + alive.stream().filter(id -> kills.getOrDefault(id, 0) > mine).count();
        bar(p, plugin.text.get(p, "topkiller-bar", "kills", mine, "place", place, "total", alive.size()));
    }

    @Override protected void onSecond() {
        online(alive).forEach(this::score);
        int left = arena.num("duration") - elapsed - 1;
        if (left > 0 && left % 15 == 0) broadcast("time-left", "time", left);
    }

    @Override protected void onTick() {
        for (Player p : online(alive)) if (p.getLocation().getY() < arena.minY()) respawn(p);
    }

    @Override protected void timeUp() {
        int best = alive.stream().mapToInt(id -> kills.getOrDefault(id, 0)).max().orElse(0);
        List<UUID> winners = new ArrayList<>();
        for (UUID id : alive) if (kills.getOrDefault(id, 0) == best) winners.add(id);
        end(winners);
    }
}
