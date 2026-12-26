package pt.nova.minigames;

import java.util.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import pt.nova.minigames.game.Game;

final class MinigameCommand implements TabExecutor {
    private final NovaMinigames plugin;
    /** staff -> id da arena em edição */
    private final Map<UUID, String> editing = new HashMap<>();

    MinigameCommand(NovaMinigames plugin) { this.plugin = plugin; }

    /** Subcomandos em português -> nome interno. Os ingleses continuam a funcionar. */
    private static final Map<String, String> PT = Map.ofEntries(
        Map.entry("entrar", "join"), Map.entry("sair", "leave"), Map.entry("lista", "list"),
        Map.entry("estatisticas", "stats"), Map.entry("idioma", "language"), Map.entry("criar", "create"),
        Map.entry("editar", "edit"), Map.entry("apagar", "delete"), Map.entry("definir", "set"),
        Map.entry("guardar", "save"), Map.entry("iniciar", "start"), Map.entry("comecar", "begin"),
        Map.entry("parar", "stop"), Map.entry("recarregar", "reload"), Map.entry("jogo", "game"),
        Map.entry("espectador", "spectator"), Map.entry("saida", "exit"), Map.entry("procuradores", "seekers"),
        Map.entry("meta", "finish"), Map.entry("ponto", "checkpoint"), Map.entry("bloco", "block"),
        Map.entry("minjogadores", "minplayers"), Map.entry("maxjogadores", "maxplayers"), Map.entry("limpar", "clear"),
        Map.entry("ajuda", "help"), Map.entry("teleportar", "tp"));

    private static String norm(String s) {
        String n = java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
        return PT.getOrDefault(n, n);
    }

    private boolean can(CommandSender s, String perm) {
        if (s.hasPermission("novaminigames." + perm)) return true;
        plugin.text.send(s, "no-permission");
        return false;
    }

    private void msg(CommandSender s, String key, Object... args) { plugin.text.send(s, key, args); }

    private static String rest(String[] a, int from) {
        return String.join(" ", Arrays.copyOfRange(a, Math.min(from, a.length), a.length));
    }

    /** aceita "<id>" ou "<tipo> <nome>" */
    private Arena arena(String[] a) {
        if (a.length == 2) return plugin.arenas.get(a[1]);
        return a.length > 2 ? plugin.arenas.find(a[1], rest(a, 2)) : null;
    }

    private Game session(CommandSender s, String[] a) {
        if (a.length > 1) { Arena x = arena(a); return x == null ? null : plugin.games.get(x.id); }
        if (s instanceof Player p && plugin.gameOf(p) != null) return plugin.gameOf(p);
        return plugin.games.size() == 1 ? plugin.games.values().iterator().next() : null;
    }

    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "help" : norm(a[0]);
        if (sub.equals("set")) for (int i = 1; i < a.length; i++) a[i] = norm(a[i]);
        Player p = s instanceof Player x ? x : null;
        if (p == null && List.of("join", "leave", "list", "create", "edit", "set", "save", "language", "apply", "tp").contains(sub)) {
            msg(s, "players-only");
            return true;
        }
        switch (sub) {
            case "join" -> {
                if (!can(s, "join")) return true;
                Game g = session(s, a);
                if (a.length == 1) g = plugin.games.size() == 1 ? plugin.games.values().iterator().next() : null;
                if (g != null) g.join(p);
                else if (a.length == 1 && plugin.games.size() > 1) plugin.menus.list(p, 0);
                else msg(s, "no-session");
            }
            case "leave" -> {
                Game g = plugin.gameOf(p);
                if (g == null) msg(s, "not-in"); else g.leave(p);
            }
            case "list" -> plugin.menus.list(p, 0);
            case "language" -> {
                if (a.length < 2) return true;
                String lang = a[1].toLowerCase(Locale.ROOT).startsWith("en") ? "en" : "pt";
                plugin.store.language(p, lang);
                msg(s, "language");
            }
            case "stats" -> {
                OfflinePlayer t = a.length > 1 ? Bukkit.getOfflinePlayer(a[1]) : p;
                if (t == null) return true;
                UUID id = t.getUniqueId();
                msg(s, "stats", "player", t.getName() == null ? a[1] : t.getName(), "wins", plugin.store.stat(id, "wins"),
                    "losses", plugin.store.stat(id, "losses"), "kills", plugin.store.stat(id, "kills"), "games", plugin.store.stat(id, "games"));
            }
            case "create" -> {
                if (!can(s, "create")) return true;
                GameType t = a.length > 1 ? GameType.of(a[1]) : null;
                if (t == null) { s.sendMessage(Arrays.toString(Arrays.stream(GameType.values()).map(GameType::key).toArray())); return true; }
                String name = rest(a, 2).trim();
                if (name.isEmpty()) {
                    if (!plugin.menus.createDialog(p, t)) s.sendMessage("/mg create " + t.key() + " <nome>");
                    return true;
                }
                Arena x = plugin.arenas.create(t, name);
                if (x == null) { msg(s, "exists"); return true; }
                editing.put(p.getUniqueId(), x.id);
                msg(s, "editing", "arena", x.displayName());
                plugin.menus.config(p, x);
            }
            case "edit", "delete" -> {
                if (!can(s, sub)) return true;
                Arena x = arena(a);
                if (x == null) msg(s, "not-found");
                else if (plugin.games.containsKey(x.id)) msg(s, "busy");
                else if (sub.equals("delete")) { plugin.arenas.delete(x); msg(s, "deleted"); }
                else {
                    editing.put(p.getUniqueId(), x.id);
                    msg(s, "editing", "arena", x.displayName());
                    plugin.menus.config(p, x);
                }
            }
            case "apply" -> {
                if (!can(s, "edit") || a.length < 6) return true;
                Arena x = plugin.arenas.get(a[1]);
                if (x == null) { msg(s, "not-found"); return true; }
                try {
                    int min = Math.max(1, (int) Double.parseDouble(a[2]));
                    x.data.set("settings.min-players", min);
                    x.data.set("settings.max-players", Math.max(min, (int) Double.parseDouble(a[3])));
                    x.data.set("settings.lobby-countdown", (int) Double.parseDouble(a[4]));
                    if (x.type == GameType.TOPKILLER) x.data.set("settings.duration", Math.max(30, (int) Double.parseDouble(a[5])));
                } catch (NumberFormatException e) { return true; }
                if (a.length > 6) x.data.set("name", rest(a, 6));
                plugin.arenas.save(x);
                msg(s, "saved", "arena", x.displayName());
            }
            case "set" -> set(p, a);
            case "tp" -> {
                if (!can(s, "edit")) return true;
                Arena x = arena(a);
                if (x == null) msg(s, "not-found");
                else if (x.locs("spawns.game").isEmpty()) msg(s, "incomplete", "what", "spawns.game");
                else if (plugin.gameOf(p) != null) msg(s, "already");
                else p.teleport(x.locs("spawns.game").get(0));
            }
            case "save" -> {
                Arena x = edited(p);
                if (x == null) return true;
                if (!x.missing().isEmpty()) { msg(s, "incomplete", "what", String.join(", ", x.missing())); return true; }
                plugin.arenas.save(x);
                editing.remove(p.getUniqueId());
                msg(s, "saved", "arena", x.displayName());
            }
            case "start" -> {
                if (!can(s, "start")) return true;
                Arena x = arena(a);
                if (x == null) msg(s, "not-found");
                else if (plugin.games.containsKey(x.id)) msg(s, "busy");
                else if (!x.missing().isEmpty()) msg(s, "incomplete", "what", String.join(", ", x.missing()));
                else {
                    Game g = x.type.create(plugin, x);
                    plugin.games.put(x.id, g);
                    g.announce();
                }
            }
            case "begin" -> {
                if (!can(s, "start")) return true;
                Game g = session(s, a);
                if (g == null) msg(s, "no-session"); else if (!g.force()) msg(s, "no-players");
            }
            case "stop" -> {
                if (!can(s, "stop")) return true;
                Game g = session(s, a);
                if (g == null) msg(s, "no-session"); else g.stop();
            }
            case "reload" -> {
                if (!can(s, "reload")) return true;
                plugin.stopAll();
                plugin.reloadConfig();
                plugin.text.load();
                plugin.arenas.load();
                editing.clear();
                msg(s, "reloaded");
            }
            default -> msg(s, "help");
        }
        return true;
    }

    private Arena edited(Player p) {
        Arena x = plugin.arenas.get(editing.getOrDefault(p.getUniqueId(), ""));
        if (x == null) msg(p, "not-editing");
        return x;
    }

    private void set(Player p, String[] a) {
        if (!p.hasPermission("novaminigames.create") && !can(p, "edit")) return;
        Arena x = edited(p);
        if (x == null || a.length < 2) return;
        if (plugin.games.containsKey(x.id)) { msg(p, "busy"); return; }
        String what = a[1].toLowerCase(Locale.ROOT);
        String arg = a.length > 2 ? a[2].toLowerCase(Locale.ROOT) : "";
        boolean clear = a[a.length - 1].equalsIgnoreCase("clear");
        switch (what) {
            case "pos1", "pos2" -> x.data.set(what, Arena.write(p.getLocation()));
            case "finish" -> {
                if (!arg.equals("pos1") && !arg.equals("pos2")) { p.sendMessage("/mg definir meta pos1|pos2"); return; }
                x.data.set("finish." + arg, Arena.write(p.getLocation()));
                what = "finish " + arg;
            }
            case "checkpoint" -> { if (clear) x.data.set("checkpoints", null); else x.add("checkpoints", p.getLocation()); }
            case "block" -> {
                if (x.type != GameType.HIDESEEK) { msg(p, "help"); return; }
                org.bukkit.Material held = p.getInventory().getItemInMainHand().getType();
                if (clear) x.data.set("settings.blocks", null);
                else if (held.isBlock() && held.isSolid()) plugin.menus.addBlock(x, held);
                else { plugin.menus.blocks(p, x); return; }
            }
            case "minplayers", "maxplayers" -> {
                try { x.data.set("settings." + (what.startsWith("min") ? "min" : "max") + "-players", Math.max(1, Integer.parseInt(arg))); }
                catch (NumberFormatException e) { msg(p, "help"); return; }
            }
            case "spawn" -> {
                if (!List.of("lobby", "game", "spectator", "exit", "seekers").contains(arg)) { msg(p, "help"); return; }
                if (!arg.equals("game")) x.data.set("spawns." + arg, Arena.write(p.getLocation()));
                else if (clear) x.data.set("spawns.game", null);
                else if (x.data.getStringList("spawns.game").size() < x.num("max-players")) x.add("spawns.game", p.getLocation());
                else { msg(p, "full"); return; }
                if (arg.equals("game") && !clear) {
                    plugin.arenas.save(x);
                    msg(p, "spawn-added", "count", x.data.getStringList("spawns.game").size(), "max", x.num("max-players"));
                    return;
                }
                what = "spawn " + arg;
            }
            default -> { msg(p, "help"); return; }
        }
        plugin.arenas.save(x);
        msg(p, "set", "what", what);
    }

    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        boolean pt = (s instanceof Player p ? plugin.store.language(p)
            : plugin.getConfig().getString("default-language", "pt")).equals("pt");
        List<String> out = new ArrayList<>();
        String sub = norm(a[0]);
        if (a.length == 1) out.addAll(words(pt, "join leave list stats language create edit delete set save start begin stop reload tp",
            "entrar sair lista estatisticas idioma criar editar apagar definir guardar iniciar comecar parar recarregar tp"));
        else if (a.length == 2 && sub.equals("set")) out.addAll(words(pt, "pos1 pos2 spawn finish checkpoint block minplayers maxplayers",
            "pos1 pos2 spawn meta ponto bloco minjogadores maxjogadores"));
        else if (a.length == 3 && sub.equals("set") && a[1].equalsIgnoreCase("spawn")) out.addAll(words(pt,
            "lobby game spectator exit seekers", "lobby jogo espectador saida procuradores"));
        else if (a.length == 3 && sub.equals("set") && List.of("meta", "finish").contains(a[1].toLowerCase(Locale.ROOT)))
            out.addAll(List.of("pos1", "pos2"));
        else if (a.length == 2 && sub.equals("language")) out.addAll(List.of("pt", "en"));
        else if (a.length == 2 && List.of("create", "edit", "delete", "start", "stop", "begin", "tp").contains(sub))
            for (GameType t : GameType.values()) out.add(t.key());
        else if (a.length == 3 && List.of("edit", "delete", "start", "stop", "begin", "tp").contains(sub))
            for (Arena x : plugin.arenas.all()) if (x.type == GameType.of(a[1])) out.add(x.data.getString("name"));
        String last = a[a.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> o == null || !o.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }

    private static List<String> words(boolean pt, String en, String portuguese) {
        return List.of((pt ? portuguese : en).split(" "));
    }
}
