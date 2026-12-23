package pt.nova.minigames.game;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import pt.nova.minigames.*;

public final class Sumo extends Game {
    private double floor;

    public Sumo(NovaMinigames plugin, Arena arena) { super(plugin, arena); }

    @Override protected void onStart() {
        floor = arena.locs("spawns.game").stream().mapToDouble(Location::getY).min().orElse(0) - arena.num("fall-depth");
        ItemStack sword = new ItemStack(Material.WOODEN_SWORD);
        ItemMeta meta = sword.getItemMeta();
        meta.addEnchant(Enchantment.KNOCKBACK, 2, true);
        meta.setUnbreakable(true);
        sword.setItemMeta(meta);
        for (Player p : online(alive)) p.getInventory().setItem(0, sword.clone());
        for (String s : arena.list("effects")) {
            String[] a = s.split(":");
            PotionEffectType type = PotionEffectType.getByName(a[0]);
            if (type != null) for (Player p : online(alive))
                p.addPotionEffect(new PotionEffect(type, Integer.MAX_VALUE, a.length > 1 ? Integer.parseInt(a[1]) : 0));
        }
    }

    @Override protected void onSecond() {
        for (Player p : online(alive)) {
            p.setFoodLevel(20);
            p.setSaturation(20f);
        }
    }

    @Override protected void onTick() {
        for (Player p : online(alive)) {
            Location l = p.getLocation();
            if (l.getY() < floor || l.getY() < arena.minY() || inLiquid(l)) eliminate(p);
        }
    }

    @Override public void onDamage(Player victim, Player attacker, EntityDamageEvent e) {
        if (attacker == null) e.setCancelled(true);
        else e.setDamage(0); // mantém o empurrão sem tirar vida
    }
}
