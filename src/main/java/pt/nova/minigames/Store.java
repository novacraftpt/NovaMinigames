package pt.nova.minigames;

import java.io.File;
import java.io.IOException;
import java.util.*;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

/** Snapshots dos jogadores, estatísticas e idioma. */
public final class Store {
    private final NovaMinigames plugin;
    private final File dir, statsFile;
    private final YamlConfiguration stats;

    Store(NovaMinigames plugin) {
        this.plugin = plugin;
        dir = new File(plugin.getDataFolder(), "snapshots");
        dir.mkdirs();
        statsFile = new File(plugin.getDataFolder(), "players.yml");
        stats = YamlConfiguration.loadConfiguration(statsFile);
    }

    private File file(Player p) { return new File(dir, p.getUniqueId() + ".yml"); }

    public boolean snapshot(Player p) {
        YamlConfiguration y = new YamlConfiguration();
        y.set("inventory", Arrays.asList(p.getInventory().getContents()));
        y.set("health", p.getHealth());
        y.set("food", p.getFoodLevel());
        y.set("saturation", (double) p.getSaturation());
        y.set("gamemode", p.getGameMode().name());
        y.set("level", p.getLevel());
        y.set("exp", (double) p.getExp());
        y.set("effects", new ArrayList<>(p.getActivePotionEffects()));
        y.set("location", Arena.write(p.getLocation()));
        y.set("flight", p.getAllowFlight());
        try { y.save(file(p)); return true; }
        catch (IOException e) { plugin.getLogger().severe("Snapshot falhou: " + e); return false; }
    }

    public void clear(Player p) {
        p.closeInventory();
        p.getInventory().clear();
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.setGameMode(GameMode.ADVENTURE);
        p.setHealth(p.getMaxHealth());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setLevel(0);
        p.setExp(0);
        p.setInvisible(false);
        p.setGlowing(false);
    }

    public void restore(Player p) { restore(p, null); }

    public void restore(Player p, Location exit) {
        File f = file(p);
        if (!f.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
        clear(p);
        Location to = exit != null ? exit : Arena.read(y.getString("location"));
        if (to != null) p.teleport(to);
        p.getInventory().setContents(y.getList("inventory", List.of()).toArray(new ItemStack[0]));
        p.setGameMode(GameMode.valueOf(y.getString("gamemode", "SURVIVAL")));
        p.setAllowFlight(y.getBoolean("flight"));
        p.setHealth(Math.max(1, Math.min(y.getDouble("health", 20), p.getMaxHealth())));
        p.setFoodLevel(y.getInt("food", 20));
        p.setSaturation((float) y.getDouble("saturation"));
        p.setLevel(y.getInt("level"));
        p.setExp((float) y.getDouble("exp"));
        for (Object o : y.getList("effects", List.of())) if (o instanceof PotionEffect e) p.addPotionEffect(e);
        f.delete();
    }

    public int stat(UUID id, String key) { return stats.getInt(id + "." + key); }
    public void add(UUID id, String key, int n) { stats.set(id + "." + key, stat(id, key) + n); }

    public String language(Player p) {
        return stats.getString(p.getUniqueId() + ".language", plugin.getConfig().getString("default-language", "pt"));
    }

    public void language(Player p, String lang) { stats.set(p.getUniqueId() + ".language", lang); save(); }

    public void save() {
        try { stats.save(statsFile); }
        catch (IOException e) { plugin.getLogger().severe("Estatísticas não guardadas: " + e); }
    }
}
