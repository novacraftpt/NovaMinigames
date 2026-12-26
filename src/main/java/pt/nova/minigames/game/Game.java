package pt.nova.minigames.game;

import java.util.*;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import pt.nova.minigames.*;

public abstract class Game {
    public enum State { WAITING, STARTING, RUNNING, ENDED }

    protected final NovaMinigames plugin;
    public final Arena arena;
    public State state = State.WAITING;
    public final Set<UUID> players = new LinkedHashSet<>();
    public final Set<UUID> alive = new LinkedHashSet<>();
    protected final Random random = new Random();
    private int countdown, waited;
    protected int elapsed;
    private boolean forced;

    protected Game(NovaMinigames plugin, Arena arena) { this.plugin = plugin; this.arena = arena; }

    // ---- ganchos de cada minijogo ----
    protected void onStart() {}
    protected void onSecond() {}
    protected void onTick() {}
    protected void onCleanup() {}
    protected void onOut(Player p) {}
    protected void onLeftRunning() { checkWin(); }
    public void onDamage(Player victim, Player attacker, EntityDamageEvent e) { e.setCancelled(true); }
    /** true = o jogo tratou dos limites deste jogador */
    public boolean onMove(Player p, Location to) { return false; }

    protected void checkWin() { if (alive.size() <= 1) end(new ArrayList<>(alive)); }
    protected void timeUp() { end(new ArrayList<>(alive)); }

    // ---- ciclo de vida ----
    public void announce() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            String msg = plugin.text.get(p, "prefix") + plugin.text.get(p, "announce", "arena", arena.displayName())
                + plugin.text.get(p, "click");
            p.sendMessage(Text.c(msg).clickEvent(ClickEvent.runCommand("/minigame join " + arena.id)));
        }
    }

    public void join(Player p) {
        if (plugin.gameOf(p) != null) { plugin.text.send(p, "already"); return; }
        if (state == State.RUNNING || state == State.ENDED) { plugin.text.send(p, "started-already"); return; }
        if (players.size() >= arena.num("max-players")) { plugin.text.send(p, "full"); return; }
        if (p.isDead() || !plugin.store.snapshot(p)) return;
        p.leaveVehicle();
        plugin.store.clear(p);
        p.setAllowFlight(false);
        p.teleport(arena.loc("spawns.lobby"));
        players.add(p.getUniqueId());
        broadcast("joined", "player", p.getName(), "count", players.size(), "max", arena.num("max-players"));
    }

    public void leave(Player p) {
        if (!players.contains(p.getUniqueId())) return;
        boolean wasAlive = alive.remove(p.getUniqueId());
        if (wasAlive) onOut(p);
        broadcast("left", "player", p.getName());
        players.remove(p.getUniqueId());
        release(p);
        if (state == State.RUNNING && wasAlive) {
            plugin.store.add(p.getUniqueId(), "losses", 1);
            plugin.store.save();
            onLeftRunning();
        }
    }

    private void release(Player p) {
        if (plugin.isEnabled()) for (Player other : Bukkit.getOnlinePlayers()) { other.showPlayer(plugin, p); p.showPlayer(plugin, other); }
        plugin.store.restore(p, arena.loc("spawns.exit"));
    }

    /** /mg begin */
    public boolean force() {
        // o staff pode forçar o início com qualquer número de jogadores
        if (state == State.RUNNING || players.isEmpty()) return false;
        forced = true;
        state = State.STARTING;
        countdown = 10;
        return true;
    }

    public void tick() { if (state == State.RUNNING) onTick(); }

    public void tickSecond() {
        switch (state) {
            case WAITING -> {
                if (players.size() >= arena.num("min-players")) {
                    state = State.STARTING;
                    countdown = arena.num("lobby-countdown");
                } else if (++waited >= arena.num("lobby-timeout")) {
                    broadcast("not-enough");
                    stop();
                }
            }
            case STARTING -> {
                if (!forced && players.size() < arena.num("min-players")) { state = State.WAITING; return; }
                if (forced && players.isEmpty()) { stop(); return; }
                if (countdown <= 0) { begin(); return; }
                if (countdown <= 5) {
                    for (Player p : online(players)) title(p, "&e&l" + countdown, "");
                    sound("countdown");
                } else if (countdown % 10 == 0) broadcast("countdown", "time", countdown);
                countdown--;
            }
            case RUNNING -> {
                onSecond();
                boolean timed = arena.type == GameType.TOPKILLER || arena.type == GameType.MURDER || arena.type == GameType.HIDESEEK;
                if (state == State.RUNNING && ++elapsed >= arena.num("duration") && timed) timeUp();
            }
            default -> {}
        }
    }

    private void begin() {
        state = State.RUNNING;
        alive.addAll(players);
        List<Location> spawns = arena.locs("spawns.game");
        Collections.shuffle(spawns);
        int i = 0;
        for (Player p : online(players)) {
            p.teleport(spawns.get(i++ % spawns.size()));
            plugin.store.add(p.getUniqueId(), "games", 1);
            title(p, plugin.text.get(p, "go"), "");
        }
        sound("start");
        onStart();
    }

    public void eliminate(Player p) {
        if (state != State.RUNNING || !alive.remove(p.getUniqueId())) return;
        onOut(p);
        spectate(p);
        broadcast("eliminated", "player", p.getName());
        sound("eliminate");
        checkWin();
    }

    protected void spectate(Player p) {
        p.getInventory().clear();
        p.setFireTicks(0);
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(arena.loc("spawns.spectator"));
    }

    public void stop() { finish(List.of(), true); }

    protected void end(Collection<UUID> winners) { finish(winners, false); }

    private void finish(Collection<UUID> winnerIds, boolean cancelled) {
        if (state == State.ENDED) return;
        boolean played = state == State.RUNNING && !cancelled;
        state = State.ENDED;
        onCleanup();
        plugin.journal.restore(arena.id);
        List<UUID> winners = new ArrayList<>(winnerIds);
        if (winners.size() > 1 && isDraw() && "none".equals(plugin.getConfig().getString("draw-policy"))) winners.clear();
        List<Player> all = online(players);
        for (Player p : all) release(p);
        if (played) {
            for (Player p : all) {
                boolean won = winners.contains(p.getUniqueId());
                if (won) plugin.store.add(p.getUniqueId(), "wins", 1);
                else if (!winners.isEmpty()) plugin.store.add(p.getUniqueId(), "losses", 1);
                reward(p, won ? "winner" : "participant");
                if (won) p.playSound(p.getLocation(), plugin.getConfig().getString("sounds.win", ""), 1f, 1f);
            }
            List<String> names = new ArrayList<>();
            for (UUID id : winners) names.add(Bukkit.getOfflinePlayer(id).getName());
            for (Player p : Bukkit.getOnlinePlayers())
                plugin.text.send(p, names.isEmpty() ? "draw" : "win", "arena", arena.displayName(), "player", String.join(", ", names));
            plugin.store.save();
        } else {
            for (Player p : all) plugin.text.send(p, "stopped");
        }
        players.clear();
        alive.clear();
        plugin.games.remove(arena.id);
    }

    /** Há vencedores múltiplos por empate (e não por serem da mesma equipa). */
    protected boolean isDraw() { return true; }

    private void reward(Player p, String kind) {
        String own = "games." + arena.type.key() + ".rewards." + kind;
        ConfigurationSection s = plugin.getConfig().getConfigurationSection(own);
        if (s == null) s = plugin.getConfig().getConfigurationSection("rewards." + kind);
        if (s == null) return;
        double money = s.getDouble("money");
        if (money > 0) console(plugin.getConfig().getString("money-command", ""), p, money);
        for (String spec : s.getStringList("items")) {
            ItemStack item = item(spec);
            if (item != null) p.getInventory().addItem(item).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
        }
        for (String cmd : s.getStringList("commands")) console(cmd, p, money);
    }

    private void console(String cmd, Player p, double money) {
        if (cmd.isBlank()) return;
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
            cmd.replace("%player%", p.getName()).replace("%amount%", String.valueOf(money)));
    }

    // ---- utilitários ----
    protected static ItemStack item(String spec) {
        String[] a = spec.split(":");
        Material m = Material.matchMaterial(a[0]);
        return m == null ? null : new ItemStack(m, a.length > 1 ? Integer.parseInt(a[1]) : 1);
    }

    public static List<Player> online(Collection<UUID> ids) {
        List<Player> out = new ArrayList<>();
        for (UUID id : ids) { Player p = Bukkit.getPlayer(id); if (p != null) out.add(p); }
        return out;
    }

    protected void broadcast(String key, Object... args) { for (Player p : online(players)) plugin.text.send(p, key, args); }
    protected void title(Player p, String a, String b) { p.sendTitle(Text.color(a), Text.color(b), 0, 30, 10); }
    protected void bar(Player p, String s) { p.sendActionBar(Text.c(s)); }

    protected void sound(String key) {
        String s = java.util.Objects.requireNonNullElse(plugin.getConfig().getString("sounds." + key), "");
        for (Player p : online(players)) p.playSound(p.getLocation(), s, 1f, 1f);
    }

    protected static boolean inLiquid(Location l) {
        Material m = l.getBlock().getType();
        return m == Material.WATER || m == Material.LAVA;
    }
}
