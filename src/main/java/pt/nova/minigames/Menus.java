package pt.nova.minigames;

import com.google.gson.*;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import pt.nova.minigames.game.Game;

public final class Menus implements Listener {
    private static final class Holder implements InventoryHolder {
        final Map<Integer, java.util.function.Consumer<Boolean>> actions = new HashMap<>();
        java.util.function.Consumer<Material> own; // clique no inventário do próprio
        Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private final NovaMinigames plugin;
    /** Dialogs existem a partir da 1.21.6; sprites em texto a partir da 1.21.9. */
    private final boolean dialogs = exists("io.papermc.paper.dialog.Dialog");
    private final boolean sprites = exists("net.kyori.adventure.text.ObjectComponent");

    Menus(NovaMinigames plugin) { this.plugin = plugin; }

    private static boolean exists(String name) {
        try { Class.forName(name); return true; } catch (ClassNotFoundException e) { return false; }
    }

    private Holder chest(int size, String title) {
        Holder h = new Holder();
        h.inventory = Bukkit.createInventory(h, size, title);
        Material border = Material.matchMaterial(plugin.getConfig().getString("menu.border", ""));
        if (border != null) for (int i = 0; i < size; i++)
            if (i < 9 || i >= size - 9 || i % 9 == 0 || i % 9 == 8) h.inventory.setItem(i, icon(border, " "));
        return h;
    }

    private static ItemStack icon(Material m, String name, String... lore) {
        ItemStack item = new ItemStack(m);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(Text.color(name));
        meta.setLore(Arrays.stream(lore).map(Text::color).toList());
        meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    public void list(Player p, int page) {
        List<Arena> all = new ArrayList<>(plugin.arenas.all());
        Holder h = chest(54, plugin.text.get(p, "menu-title"));
        int slot = 10;
        for (int i = page * 28; i < Math.min(all.size(), (page + 1) * 28); i++) {
            Arena a = all.get(i);
            Game g = plugin.games.get(a.id);
            Material m = Material.matchMaterial(a.str("icon"));
            List<String> lore = new ArrayList<>();
            lore.add(plugin.text.get(p, "menu-state", "state", g == null ? "-" : g.state, "count",
                g == null ? 0 : g.players.size(), "max", a.num("max-players")));
            lore.add(plugin.text.get(p, "menu-join"));
            if (p.hasPermission("novaminigames.start")) lore.add(plugin.text.get(p, "menu-start"));
            h.inventory.setItem(slot, icon(m == null ? Material.PAPER : m, "&b&l" + a.displayName(), lore.toArray(new String[0])));
            h.actions.put(slot, right -> {
                p.closeInventory();
                if (right) p.performCommand("minigame start " + a.id);
                else p.performCommand("minigame join " + a.id);
            });
            slot += slot % 9 == 7 ? 3 : 1;
        }
        if (page > 0) { h.inventory.setItem(45, icon(Material.ARROW, "&e«")); h.actions.put(45, r -> list(p, page - 1)); }
        if (all.size() > (page + 1) * 28) { h.inventory.setItem(53, icon(Material.ARROW, "&e»")); h.actions.put(53, r -> list(p, page + 1)); }
        p.openInventory(h.inventory);
    }

    private JsonObject text(String s) {
        JsonObject o = new JsonObject();
        o.addProperty("text", ChatColor.stripColor(s));
        return o;
    }

    private JsonElement title(Arena a, String s) {
        JsonArray array = new JsonArray();
        array.add("");
        if (a != null && sprites && plugin.getConfig().getBoolean("sprites")) {
            JsonObject sprite = new JsonObject();
            sprite.addProperty("sprite", a.str("sprite"));
            array.add(sprite);
        }
        array.add(text(" " + s));
        return array;
    }

    private JsonObject slider(Player p, String key, int min, int max, int value) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:number_range");
        o.addProperty("key", key);
        o.add("label", text(plugin.text.get(p, "cfg-" + key)));
        o.addProperty("start", min);
        o.addProperty("end", max);
        o.addProperty("step", 1);
        o.addProperty("initial", Math.max(min, Math.min(max, value)));
        return o;
    }

    private JsonObject textInput(Player p, String value) {
        JsonObject o = new JsonObject();
        o.addProperty("type", "minecraft:text");
        o.addProperty("key", "name");
        o.add("label", text(plugin.text.get(p, "cfg-name")));
        o.addProperty("initial", value);
        o.addProperty("max_length", 32);
        return o;
    }

    private void show(Player p, JsonElement title, JsonArray inputs, String button, String template) {
        JsonObject action = new JsonObject();
        action.addProperty("type", "minecraft:dynamic/run_command");
        action.addProperty("template", template);
        JsonObject save = new JsonObject();
        save.add("label", text(button));
        save.add("action", action);
        JsonArray actions = new JsonArray();
        actions.add(save);
        JsonObject close = new JsonObject();
        close.add("label", text(plugin.text.get(p, "cfg-close")));
        JsonObject d = new JsonObject();
        d.addProperty("type", "minecraft:multi_action");
        d.add("title", title);
        d.add("inputs", inputs);
        d.add("actions", actions);
        d.addProperty("columns", 1);
        d.add("exit_action", close);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "minecraft:dialog show " + p.getName() + " " + d);
    }

    /** Pede o nome da nova arena. */
    public boolean createDialog(Player p, GameType type) {
        if (!dialogs) return false;
        JsonArray inputs = new JsonArray();
        inputs.add(textInput(p, ""));
        show(p, title(null, type.title), inputs, plugin.text.get(p, "cfg-create"), "/minigame create " + type.key() + " $(name)");
        return true;
    }

    public void config(Player p, Arena a) {
        if (!dialogs) { chestConfig(p, a); return; }
        JsonArray inputs = new JsonArray();
        inputs.add(textInput(p, a.data.getString("name", "")));
        inputs.add(slider(p, "min", 1, 100, a.num("min-players")));
        inputs.add(slider(p, "max", 1, 100, a.num("max-players")));
        inputs.add(slider(p, "countdown", 5, 180, a.num("lobby-countdown")));
        boolean timed = a.type == GameType.TOPKILLER;
        if (timed) inputs.add(slider(p, "duration", 30, 1800, a.num("duration")));
        show(p, title(a, plugin.text.get(p, "cfg-title", "arena", a.displayName())), inputs, plugin.text.get(p, "cfg-save"),
            "/minigame apply " + a.id + " $(min) $(max) $(countdown) " + (timed ? "$(duration)" : "0") + " $(name)");
    }

    /** Alternativa para versões sem dialogs: clique esquerdo +, direito -. */
    private void chestConfig(Player p, Arena a) {
        Holder h = chest(27, a.displayName());
        String[][] options = {{"min-players", "cfg-min", "1"}, {"max-players", "cfg-max", "1"},
            {"lobby-countdown", "cfg-countdown", "5"}, {"duration", "cfg-duration", "30"}};
        Material[] mats = {Material.IRON_INGOT, Material.GOLD_INGOT, Material.CLOCK, Material.COMPASS};
        for (int i = 0; i < (a.type == GameType.TOPKILLER ? 4 : 3); i++) {
            String[] o = options[i];
            int slot = 10 + i * 2, step = Integer.parseInt(o[2]);
            h.inventory.setItem(slot, icon(mats[i], "&e" + plugin.text.get(p, o[1]), "&f" + a.num(o[0]), "&a+" + step + " &7/ &c-" + step));
            h.actions.put(slot, right -> {
                a.data.set("settings." + o[0], Math.max(1, a.num(o[0]) + (right ? -step : step)));
                plugin.arenas.save(a);
                chestConfig(p, a);
            });
        }
        p.openInventory(h.inventory);
    }

    public void addBlock(Arena a, Material m) {
        List<String> list = new ArrayList<>(a.data.getStringList("settings.blocks"));
        if (!list.contains(m.name())) list.add(m.name());
        a.data.set("settings.blocks", list);
        plugin.arenas.save(a);
    }

    /** Blocos de disfarce: clicar num item do inventário adiciona, clicar no menu remove. */
    public void blocks(Player p, Arena a) {
        Holder h = chest(54, plugin.text.get(p, "blocks-title"));
        List<String> list = a.list("blocks");
        int slot = 10;
        for (String name : list) {
            Material m = Material.matchMaterial(name);
            if (m == null || !m.isItem() || slot > 43) continue;
            h.inventory.setItem(slot, icon(m, "&e" + m.name(), plugin.text.get(p, "blocks-remove")));
            h.actions.put(slot, right -> {
                List<String> copy = new ArrayList<>(a.list("blocks"));
                copy.remove(name);
                a.data.set("settings.blocks", copy);
                plugin.arenas.save(a);
                blocks(p, a);
            });
            slot += slot % 9 == 7 ? 3 : 1;
        }
        h.inventory.setItem(49, icon(Material.BOOK, plugin.text.get(p, "blocks-add")));
        h.own = m -> {
            if (!m.isBlock() || !m.isSolid()) return;
            if (!a.data.contains("settings.blocks")) a.data.set("settings.blocks", list);
            addBlock(a, m);
            blocks(p, a);
        };
        p.openInventory(h.inventory);
    }

    @EventHandler(priority = EventPriority.HIGH) void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true);
        if (h.own != null && e.getRawSlot() >= e.getInventory().getSize() && e.getCurrentItem() != null) {
            Material m = e.getCurrentItem().getType();
            Bukkit.getScheduler().runTask(plugin, () -> h.own.accept(m));
            return;
        }
        var action = h.actions.get(e.getRawSlot());
        if (action != null) {
            boolean right = e.isRightClick();
            Bukkit.getScheduler().runTask(plugin, () -> action.accept(right));
        }
    }

    @EventHandler void drag(org.bukkit.event.inventory.InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
