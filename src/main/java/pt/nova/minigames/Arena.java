package pt.nova.minigames;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Arena {
    public final String id;
    public final GameType type;
    private final NovaMinigames plugin;
    public final YamlConfiguration data;

    Arena(NovaMinigames plugin, String id, GameType type, YamlConfiguration data) {
        this.plugin = plugin; this.id = id; this.type = type; this.data = data;
    }

    public String displayName() { return type.title + " - " + data.getString("name", id); }

    public int num(String key) { return (int) Math.round(decimal(key)); }

    public double decimal(String key) {
        if (data.contains("settings." + key)) return data.getDouble("settings." + key);
        var c = plugin.getConfig();
        String game = "games." + type.key() + "." + key;
        return c.contains(game) ? c.getDouble(game) : c.getDouble("defaults." + key);
    }

    public String str(String key) {
        return data.getString("settings." + key, plugin.getConfig().getString("games." + type.key() + "." + key, ""));
    }

    public boolean flag(String key) { return Boolean.parseBoolean(str(key)); }

    public List<String> list(String key) {
        return data.contains("settings." + key) ? data.getStringList("settings." + key)
            : plugin.getConfig().getStringList("games." + type.key() + "." + key);
    }

    public static String write(Location l) {
        return l.getWorld().getName() + "," + l.getX() + "," + l.getY() + "," + l.getZ() + "," + l.getYaw() + "," + l.getPitch();
    }

    public static Location read(String s) {
        if (s == null) return null;
        String[] a = s.split(",");
        World w = Bukkit.getWorld(a[0]);
        return w == null ? null : new Location(w, Double.parseDouble(a[1]), Double.parseDouble(a[2]),
            Double.parseDouble(a[3]), Float.parseFloat(a[4]), Float.parseFloat(a[5]));
    }

    public Location loc(String path) { return read(data.getString(path)); }

    public List<Location> locs(String path) {
        List<Location> out = new ArrayList<>();
        for (String s : data.getStringList(path)) { Location l = read(s); if (l != null) out.add(l); }
        return out;
    }

    public void add(String path, Location l) {
        List<String> list = data.getStringList(path);
        list.add(write(l));
        data.set(path, list);
    }

    public int minY() { return Math.min(loc("pos1").getBlockY(), loc("pos2").getBlockY()); }

    public boolean contains(Location l) {
        Location a = loc("pos1"), b = loc("pos2");
        if (a == null || b == null || !a.getWorld().equals(l.getWorld())) return false;
        return in(l.getBlockX(), a.getBlockX(), b.getBlockX()) && in(l.getBlockY(), a.getBlockY(), b.getBlockY())
            && in(l.getBlockZ(), a.getBlockZ(), b.getBlockZ());
    }

    public boolean containsColumn(Location l) {
        Location c = l.clone();
        c.setY(minY());
        return contains(c);
    }

    /** Dentro da área da meta (com 1 bloco extra em cima, para quem chega a saltar). */
    public boolean inFinish(Location l) {
        Location a = loc("finish.pos1"), b = loc("finish.pos2");
        if (a == null || b == null || !a.getWorld().equals(l.getWorld())) return false;
        return in(l.getBlockX(), a.getBlockX(), b.getBlockX()) && in(l.getBlockZ(), a.getBlockZ(), b.getBlockZ())
            && l.getBlockY() >= Math.min(a.getBlockY(), b.getBlockY())
            && l.getBlockY() <= Math.max(a.getBlockY(), b.getBlockY()) + 1;
    }

    private static boolean in(int v, int a, int b) { return v >= Math.min(a, b) && v <= Math.max(a, b); }

    /** Lista do que falta para a arena ser jogável. */
    public List<String> missing() {
        List<String> m = new ArrayList<>();
        for (String k : new String[]{"pos1", "pos2", "spawns.lobby", "spawns.spectator"}) if (loc(k) == null) m.add(k);
        if (locs("spawns.game").isEmpty()) m.add("spawns.game");
        else if (loc("pos1") != null && loc("pos2") != null && !locs("spawns.game").stream().allMatch(this::containsColumn))
            m.add("spawns.game (dentro de pos1/pos2)");
        if (type == GameType.PARKOUR) for (String k : new String[]{"finish.pos1", "finish.pos2"}) if (loc(k) == null) m.add(k);
        if (type == GameType.HIDESEEK && loc("spawns.seekers") == null) m.add("spawns.seekers");
        return m;
    }
}
