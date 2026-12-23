package pt.nova.minigames.game;

import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import pt.nova.minigames.*;

/** PvP com o kit do Top Killer, sem reaparecer: ganha o último sobrevivente. */
public final class BattleRoyale extends Game {
    public BattleRoyale(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        for (Player p : online(alive)) TopKiller.give(plugin, arena, p);
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        if (e.getFinalDamage() < victim.getHealth()) return;
        e.setCancelled(true);
        if (attacker != null && !attacker.equals(victim)) plugin.store.add(attacker.getUniqueId(), "kills", 1);
        eliminate(victim);
    }

    @Override protected void onTick() {
        for (Player p : online(alive)) if (p.getLocation().getY() < arena.minY()) eliminate(p);
    }
}
