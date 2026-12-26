package pt.nova.minigames;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pt.nova.minigames.game.Game;

public final class NovaMinigames extends JavaPlugin {
    public Text text;
    public Store store;
    public Journal journal;
    public Arenas arenas;
    public Menus menus;
    /** arena id -> partida ativa */
    public final Map<String, Game> games = new LinkedHashMap<>();
    private long ticks;

    @Override public void onEnable() {
        migrate();
        saveDefaultConfig();
        reloadConfig();
        text = new Text(this);
        store = new Store(this);
        journal = new Journal(this);
        journal.recoverAll();
        arenas = new Arenas(this);
        menus = new Menus(this);
        MinigameCommand cmd = new MinigameCommand(this);
        getCommand("minigame").setExecutor(cmd);
        getCommand("minigame").setTabCompleter(cmd);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(menus, this);
        // recupera jogadores que ficaram presos após /reload ou crash
        Bukkit.getOnlinePlayers().forEach(store::restore);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            ticks++;
            for (Game g : new ArrayList<>(games.values())) {
                try {
                    g.tick();
                    if (ticks % 20 == 0) g.tickSecond();
                } catch (Exception ex) {
                    getLogger().log(java.util.logging.Level.SEVERE, "Erro na arena " + g.arena.id, ex);
                    g.stop();
                }
            }
        }, 1L, 1L);
    }

    /** Guarda a configuração antiga como *.v1.yml para serem criados os ficheiros novos. */
    private void migrate() {
        java.io.File config = new java.io.File(getDataFolder(), "config.yml");
        if (!config.exists()) return;
        int version = getConfig().getInt("config-version", 1);
        if (version == 2) {
            String bp = "games.blockparty.";
            // só troca os tempos se ainda forem os antigos valores de origem
            if (getConfig().getDouble(bp + "time-start", 0) == 30 && getConfig().getDouble(bp + "time-min", 0) == 5) {
                getConfig().set(bp + "time-start", 10);
                getConfig().set(bp + "time-step", 1);
                getConfig().set(bp + "time-min", 3);
            }
            getConfig().set("config-version", 3);
            saveConfig();
        }
        if (getConfig().getInt("config-version", 1) == 3) {
            // só altera valores que continuem iguais aos de origem
            if (getConfig().getDouble("games.blockparty.time-min", 0) == 3) getConfig().set("games.blockparty.time-min", 1);
            if (getConfig().getInt("games.tntrun.delay-ticks", 0) == 50) getConfig().set("games.tntrun.delay-ticks", 60);
            if (getConfig().getInt("games.tntrun.grace-seconds", 0) == 3) getConfig().set("games.tntrun.grace-seconds", 5);
            getConfig().set("config-version", 4);
            saveConfig();
        }
        if (version >= 2) return;
        for (String name : new String[]{"config", "lang/pt", "lang/en"}) {
            java.io.File f = new java.io.File(getDataFolder(), name + ".yml");
            if (f.exists() && !f.renameTo(new java.io.File(getDataFolder(), name + ".v1.yml")))
                getLogger().warning("Não foi possível renomear " + f);
        }
        getLogger().warning("Configuração atualizada; a anterior ficou em *.v1.yml");
    }

    @Override public void onDisable() { stopAll(); }

    public void stopAll() { new ArrayList<>(games.values()).forEach(Game::stop); }

    public Game gameOf(Player p) {
        for (Game g : games.values()) if (g.players.contains(p.getUniqueId())) return g;
        return null;
    }
}
