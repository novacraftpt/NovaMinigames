package pt.nova.minigames;

import java.io.File;
import java.io.IOException;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Arenas {
    private final NovaMinigames plugin;
    private final File dir;
    private final Map<String, Arena> arenas = new TreeMap<>();

    Arenas(NovaMinigames plugin) {
        this.plugin = plugin;
        dir = new File(plugin.getDataFolder(), "arenas");
        load();
    }

    void load() {
        arenas.clear();
        dir.mkdirs();
        for (File f : Objects.requireNonNull(dir.listFiles((d, n) -> n.endsWith(".yml")))) {
            YamlConfiguration y = YamlConfiguration.loadConfiguration(f);
            GameType t = GameType.of(y.getString("type", ""));
            String id = f.getName().substring(0, f.getName().length() - 4);
            if (t != null) arenas.put(id, new Arena(plugin, id, t, y));
        }
    }

    public static String id(GameType t, String name) {
        return t.key() + "_" + name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", "-");
    }

    public Arena get(String id) { return arenas.get(id); }
    public Collection<Arena> all() { return arenas.values(); }

    public Arena find(String type, String name) {
        GameType t = GameType.of(type);
        if (t == null) return null;
        Arena direct = arenas.get(id(t, name));
        if (direct != null) return direct;
        return arenas.values().stream().filter(a -> a.type == t && name.equalsIgnoreCase(a.data.getString("name")))
            .findFirst().orElse(null);
    }

    public Arena create(GameType t, String name) {
        String id = id(t, name);
        if (arenas.containsKey(id)) return null;
        YamlConfiguration y = new YamlConfiguration();
        y.set("type", t.key());
        y.set("name", name);
        Arena a = new Arena(plugin, id, t, y);
        arenas.put(id, a);
        save(a);
        return a;
    }

    public void save(Arena a) {
        try { a.data.save(new File(dir, a.id + ".yml")); }
        catch (IOException e) { plugin.getLogger().severe("Não foi possível guardar " + a.id + ": " + e); }
    }

    public void delete(Arena a) {
        arenas.remove(a.id);
        new File(dir, a.id + ".yml").delete();
    }
}
