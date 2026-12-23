package pt.nova.minigames.game;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public final class Murder extends Game {
    private UUID murderer, detective;

    public Murder(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        List<Player> list = online(alive);
        Collections.shuffle(list);
        if (list.isEmpty()) return;
        murderer = list.get(0).getUniqueId();
        detective = list.size() > 1 ? list.get(1).getUniqueId() : null;
        for (Player p : list) {
            String role = p.getUniqueId().equals(murderer) ? "murderer" : p.getUniqueId().equals(detective) ? "detective" : "innocent";
            title(p, plugin.text.get(p, "role-" + role), "");
        }
        list.get(0).getInventory().setItem(1, new ItemStack(Material.IRON_SWORD));
        if (list.size() > 1) list.get(1).getInventory().addItem(new ItemStack(Material.BOW),
            new ItemStack(Material.ARROW, arena.num("arrows")));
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
}
