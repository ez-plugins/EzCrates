package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Storage;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * The in-game crate editor. Every change is read from the crate file, applied, validated and saved
 * at once, so there is no save button and two admins do not overwrite each other with stale copies.
 *
 * <p>This class saves changes and handles input; the screens are in {@link EditorHub},
 * {@link EditorRewards} and {@link EditorAppearance}.
 */
final class Editor implements Listener {
    /** Command rewards run as the console, so changing them needs more than key-giving rights. */
    static final String COMMANDS = "ezcrates.editor.commands";
    static final String ADMIN = "ezcrates.admin";

    final EzCratesPlugin plugin;
    final CrateFiles files;
    final EditorHub hub;
    final EditorRewards rewards;
    final EditorAppearance appearance;
    /** New crates that have no reward yet. A crate needs one before it can be saved. */
    final Map<String, YamlConfiguration> drafts = new ConcurrentHashMap<>();
    /** What the next chat message of a player answers. */
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();
    /** The crate each player is about to place. */
    private final Map<UUID, String> placing = new ConcurrentHashMap<>();
    /** The crate block each player opened the editor from. */
    private final Map<UUID, Storage.Location> opened = new ConcurrentHashMap<>();

    Editor(EzCratesPlugin plugin, CrateFiles files) {
        this.plugin = plugin;
        this.files = files;
        hub = new EditorHub(this);
        rewards = new EditorRewards(this);
        appearance = new EditorAppearance(this);
    }

    static boolean validId(String id) {
        return id.matches("[a-z0-9_-]{1,64}");
    }

    boolean exists(String id) {
        return validId(id) && (drafts.containsKey(id) || files.file(id).exists());
    }

    /** Whether this right-click on a crate block is for managing it rather than opening it. */
    boolean opensFor(Player player, String crate) {
        if (!player.hasPermission(ADMIN)) {
            return false;
        }
        return switch (plugin.editorOpenOn()) {
            case "right-click" -> !player.isSneaking()
                    && !crate.equals(plugin.keys().crateOf(player.getInventory().getItemInMainHand()));
            case "sneak-right-click" -> player.isSneaking();
            default -> false;
        };
    }

    /** Opens the hub for the crate block that was clicked. */
    void openFromBlock(Player player, String id, Storage.Location at) {
        prompts.remove(player.getUniqueId());
        opened.put(player.getUniqueId(), at);
        hub.open(player, id);
    }

    /** Opens the hub from a command or the crate list, not tied to any block. */
    void openHub(Player player, String id) {
        opened.remove(player.getUniqueId());
        hub.open(player, id);
    }

    /** The crate block the player came from, if it still is this crate. */
    Storage.Location blockOf(Player player, String id) {
        Storage.Location at = opened.get(player.getUniqueId());
        return at != null && id.equals(plugin.blocks().get(at)) ? at : null;
    }

    void openList(Player player) {
        opened.remove(player.getUniqueId());
        hub.openList(player, 0);
    }

    void create(Player player, String id) {
        if (!validId(id)) {
            Messages.error(player, "A crate id may only use a-z, 0-9, _ and -");
            return;
        }
        if (files.file(id).exists()) {
            Messages.error(player, "Crate " + id + " already exists. Use /ezcrates edit " + id);
            return;
        }
        if (files.deleted(id)) {
            Messages.info(player, "A crate called " + id + " was deleted before. Its keys will work for this one.");
        }
        drafts.computeIfAbsent(id, key -> {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("display-name", key);
            yaml.set("key.material", Material.TRIPWIRE_HOOK.name());
            yaml.set("key.name", "<gold>" + key + " key");
            yaml.createSection("rewards");
            return yaml;
        });
        opened.remove(player.getUniqueId());
        rewards.open(player, id, 0);
    }

    /** A copy of the crate's content, or null after telling the player why there is none. */
    YamlConfiguration yaml(Player player, String id) {
        try {
            YamlConfiguration draft = drafts.get(id);
            if (draft == null) {
                return files.read(id);
            }
            YamlConfiguration copy = new YamlConfiguration();
            copy.loadFromString(draft.saveToString());
            return copy;
        } catch (Exception e) {
            Messages.error(player, "Could not read crate " + id + ": " + e.getMessage());
            return null;
        }
    }

    boolean change(Player player, String id, Consumer<YamlConfiguration> edit, Runnable then) {
        return tryChange(player, id, yaml -> {
            edit.accept(yaml);
            return null;
        }, then);
    }

    /**
     * Applies an edit to the file as it is now and saves it.
     *
     * @param edit returns why it cannot be applied, without having changed anything, or null
     * @param then shows the screen again; also run when the edit no longer applies
     */
    synchronized boolean tryChange(Player player, String id, Function<YamlConfiguration, String> edit,
            Runnable then) {
        if (!player.hasPermission(ADMIN)) {
            return false;
        }
        YamlConfiguration yaml = yaml(player, id);
        if (yaml == null) {
            return false;
        }
        String refused = edit.apply(yaml);
        if (refused != null) {
            Messages.error(player, refused);
            then.run();
            return false;
        }
        ConfigurationSection section = yaml.getConfigurationSection("rewards");
        if (drafts.containsKey(id) && (section == null || section.getKeys(false).isEmpty())) {
            drafts.put(id, yaml);
        } else {
            try {
                files.write(id, yaml);
            } catch (Exception e) {
                Messages.error(player, "Not saved: " + e.getMessage());
                return false;
            }
            drafts.remove(id);
            plugin.reload();
        }
        then.run();
        return true;
    }

    /** Writes a copy of a crate under a new id. Never replaces an existing one. */
    synchronized boolean duplicate(Player player, String source, String id) {
        if (!player.hasPermission(ADMIN)) {
            return false;
        }
        if (!validId(id) || exists(id)) {
            Messages.error(player, validId(id) ? "Crate " + id + " already exists."
                    : "A crate id may only use a-z, 0-9, _ and -");
            return false;
        }
        YamlConfiguration yaml = yaml(player, source);
        if (yaml == null) {
            return false;
        }
        ConfigurationSection section = yaml.getConfigurationSection("rewards");
        boolean commands = section != null && section.getKeys(false).stream()
                .anyMatch(reward -> "command".equalsIgnoreCase(section.getString(reward + ".type")));
        if (commands && !allowedCommands(player)) {
            return false;
        }
        if (files.deleted(id)) {
            Messages.info(player, "A crate called " + id + " was deleted before. Its keys will work for this one.");
        }
        try {
            files.write(id, yaml);
        } catch (Exception e) {
            Messages.error(player, "Not saved: " + e.getMessage());
            return false;
        }
        plugin.reload();
        return true;
    }

    synchronized boolean delete(Player player, String id) {
        if (!player.hasPermission(ADMIN)) {
            return false;
        }
        if (drafts.remove(id) == null) {
            try {
                files.delete(id);
            } catch (Exception e) {
                Messages.error(player, "Not deleted: " + e.getMessage());
                return false;
            }
            plugin.reload();
        }
        return true;
    }

    void testKey(Player player, String id) {
        if (!plugin.crates().containsKey(id)) {
            Messages.error(player, "Add a reward first.");
            return;
        }
        plugin.service().addKeys(player.getUniqueId(), id, 1)
                .thenRun(() -> Messages.info(player, "You got 1 " + id + " key."));
    }

    void startPlacing(Player player, String id) {
        if (!plugin.crates().containsKey(id)) {
            Messages.error(player, "Add a reward first.");
            return;
        }
        player.closeInventory();
        placing.put(player.getUniqueId(), id);
        Messages.info(player, "Right-click the block that should become the crate. Left-click to cancel.");
    }

    /** @return true if the click was used to place a crate or to cancel placing */
    boolean handlePlacement(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        boolean right = event.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (!right && event.getAction() != Action.LEFT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return false;
        }
        String id = placing.remove(player.getUniqueId());
        if (id == null) {
            return false;
        }
        event.setCancelled(true);
        if (right && player.hasPermission(ADMIN) && plugin.crates().containsKey(id)) {
            plugin.placeCrate(player, event.getClickedBlock(), id);
        } else {
            Messages.info(player, "Placing cancelled.");
        }
        return true;
    }

    boolean allowedCommands(Player player) {
        if (player.hasPermission(COMMANDS)) {
            return true;
        }
        Messages.error(player, "Command rewards need the permission " + COMMANDS);
        return false;
    }

    /** Closes the menu and passes the next chat message to {@code answer}; "cancel" goes {@code back}. */
    void ask(Player player, String question, Runnable back, Consumer<String> answer) {
        player.closeInventory();
        prompts.put(player.getUniqueId(), text -> {
            if (text.equalsIgnoreCase("cancel")) {
                back.run();
            } else {
                answer.accept(text);
            }
        });
        Messages.info(player, question + " in chat, or type cancel.");
    }

    static void back(EditorMenu menu, int slot, Consumer<Player> to) {
        menu.button(slot, Material.ARROW, "Back", List.of(), (p, click) -> to.accept(p));
    }

    static Material material(String name, Material fallback) {
        Material material = name == null ? null : Material.matchMaterial(name);
        return material == null || !material.isItem() || material.isAir() ? fallback : material;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Consumer<String> answer = prompts.remove(event.getPlayer().getUniqueId());
        if (answer == null) {
            return;
        }
        event.setCancelled(true); // the answer is not for other players
        String text = PlainTextComponentSerializer.plainText().serialize(event.originalMessage()).trim();
        plugin.onPlayer(event.getPlayer(), player -> {
            if (player.hasPermission(ADMIN)) {
                answer.accept(text);
            }
        }, null);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof EditorMenu menu)) {
            return;
        }
        event.setCancelled(true);
        ClickType click = event.getClick();
        // Other click types would repeat an action, for example DOUBLE_CLICK after two clicks.
        if (!(event.getWhoClicked() instanceof Player player) || !(click.isLeftClick() || click.isRightClick())
                || click == ClickType.DOUBLE_CLICK) {
            return;
        }
        int slot = event.getRawSlot();
        ItemStack item = event.getCurrentItem() == null ? null : event.getCurrentItem().clone();
        BiConsumer<Player, ClickType> action = slot < menu.getInventory().getSize() ? menu.action(slot) : null;
        boolean own = slot >= menu.getInventory().getSize() && item != null && !item.getType().isAir();
        // Inventories may not be changed inside the click event itself.
        plugin.onPlayer(player, p -> {
            if (p.getOpenInventory().getTopInventory().getHolder() != menu || !p.hasPermission(ADMIN)) {
                return;
            }
            if (action != null) {
                action.accept(p, click);
            } else if (own && menu.ownItemAction() != null) {
                menu.ownItemAction().accept(p, item);
            }
        }, null);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof EditorMenu) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.remove(event.getPlayer().getUniqueId());
        placing.remove(event.getPlayer().getUniqueId());
        opened.remove(event.getPlayer().getUniqueId());
    }
}
