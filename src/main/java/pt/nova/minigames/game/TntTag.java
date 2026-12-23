package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class TntTag extends Game {
    private UUID holder;
    private int fuse, round;

    public TntTag(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() { pick(); }

    private void pick() {
        List<Player> list = online(alive);
        if (list.isEmpty()) return;
        int min = arena.num("fuse-min"), max = arena.num("fuse-max");
        fuse = Math.max(arena.num("fuse-floor"),
            min + random.nextInt(Math.max(1, max - min + 1)) - round * arena.num("fuse-reduction"));
        round++;
        give(list.get(random.nextInt(list.size())));
    }

    private void give(Player p) {
        Player old = holder == null ? null : Bukkit.getPlayer(holder);
        if (old != null) {
            old.getInventory().setHelmet(null);
            old.setGlowing(false);
        }
        holder = p.getUniqueId();
        p.getInventory().setHelmet(new ItemStack(Material.TNT));
        p.setGlowing(true);
        if (old == null) broadcast("bomb", "player", p.getName());
        else broadcast("bomb-pass", "from", old.getName(), "player", p.getName());
        sound("bomb-pass");
    }

    @Override protected void onSecond() {
        Player p = holder == null ? null : Bukkit.getPlayer(holder);
        if (p == null) { pick(); return; }
        if (--fuse > 0) {
            for (Player o : online(players)) bar(o, plugin.text.get(o, "fuse", "time", fuse, "player", p.getName()));
            return;
        }
        p.getWorld().createExplosion(p.getLocation(), 0f, false, false);
        holder = null;
        eliminate(p);
        if (state == State.RUNNING) pick();
    }

    @Override protected void onOut(Player p) {
        p.getInventory().setHelmet(null);
        p.setGlowing(false);
        if (p.getUniqueId().equals(holder)) holder = null;
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        e.setCancelled(true);
        if (attacker != null && attacker.getUniqueId().equals(holder)) give(victim);
    }
}
