package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Reward;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The editor's screens about rewards. */
final class EditorRewards {
    private static final int PAGE = 45;
    private static final int MAX_WEIGHT = 1_000_000;

    private final Editor editor;

    EditorRewards(Editor editor) {
        this.editor = editor;
    }

    /** A crate's rewards, with the buttons to add more. */
    void open(Player player, String id, int page) {
        YamlConfiguration yaml = editor.yaml(player, id);
        if (yaml == null) {
            return;
        }
        ConfigurationSection section = yaml.getConfigurationSection("rewards");
        List<String> ids = section == null ? List.of() : new ArrayList<>(section.getKeys(false));
        CrateConfig config = editor.drafts.containsKey(id) ? null : editor.plugin.crates().get(id);
        if (config == null && !ids.isEmpty()) {
            Messages.error(player, "Crate " + id + " has an error. Fix the file, then run /ezcrates reload");
            return;
        }
        int shown = Math.min(page, Math.max(0, (ids.size() - 1) / PAGE));
        EditorMenu menu = new EditorMenu(54, "Crate: " + id);
        for (int slot = 0; slot < PAGE && shown * PAGE + slot < ids.size(); slot++) {
            String rewardId = ids.get(shown * PAGE + slot);
            Reward reward = find(config, rewardId);
            if (reward == null) {
                Messages.error(player, "The file of crate " + id + " changed. Run /ezcrates reload");
                return;
            }
            ItemStack icon = config.icon(rewardId);
            icon.lore(List.of(chance(config, reward),
                    EditorMenu.line("Click to change", NamedTextColor.GRAY)));
            menu.button(slot, icon, (p, click) -> openReward(p, id, rewardId));
        }
        if (shown > 0) {
            menu.button(45, Material.ARROW, "Previous page", List.of(), (p, click) -> open(p, id, shown - 1));
        }
        Runnable here = () -> open(player, id, shown);
        menu.button(46, Material.GOLD_INGOT, "Add money reward", List.of("You type the amount in chat"),
                (p, click) -> editor.ask(p, "Type the amount of money", here, text -> addMoney(p, id, text)));
        menu.button(47, Material.COMMAND_BLOCK, "Add command reward",
                List.of("You type the command in chat", "%player% becomes the winner's name"), (p, click) -> {
                    if (editor.allowedCommands(p)) {
                        editor.ask(p, "Type the command without /", here, text -> addCommand(p, id, text));
                    }
                });
        menu.button(48, Material.PAINTING, "Appearance", List.of("Name, key, animation and floating text"),
                (p, click) -> {
                    if (config == null) {
                        Messages.error(p, "Add a reward first.");
                    } else {
                        editor.appearance.open(p, id);
                    }
                });
        Editor.back(menu, 49, p -> {
            if (editor.drafts.containsKey(id)) {
                editor.hub.openList(p, 0);
            } else {
                editor.hub.open(p, id);
            }
        });
        menu.button(50, Material.TRIPWIRE_HOOK, "Give me a test key", List.of("Adds 1 virtual key"),
                (p, click) -> editor.testKey(p, id));
        menu.button(51, Material.CHEST, "Place this crate", List.of("Then right-click a block"),
                (p, click) -> editor.startPlacing(p, id));
        menu.button(52, Material.BOOK, "Add an item reward",
                List.of("Click any item in your own inventory.", "You keep the item; a copy is added.",
                        "Changes are saved at once."), null);
        if ((shown + 1) * PAGE < ids.size()) {
            menu.button(53, Material.ARROW, "Next page", List.of(), (p, click) -> open(p, id, shown + 1));
        }
        menu.onOwnItem((p, item) -> addItem(p, id, item));
        player.openInventory(menu.getInventory());
    }

    private void openReward(Player player, String id, String rewardId) {
        CrateConfig config = editor.plugin.crates().get(id);
        Reward reward = find(config, rewardId);
        if (reward == null) {
            open(player, id, 0);
            return;
        }
        List<Reward> all = config.crate().rewards();
        int index = all.indexOf(reward);
        Runnable here = () -> openReward(player, id, rewardId);
        EditorMenu menu = new EditorMenu(36, "Reward: " + rewardId);
        ItemStack icon = config.icon(rewardId);
        icon.lore(List.of(chance(config, reward)));
        menu.button(4, icon, null);
        int[] steps = {-10, -1, 1, 10};
        int[] slots = {10, 11, 15, 16};
        for (int i = 0; i < steps.length; i++) {
            int step = steps[i];
            // Added to the weight in the file, so another admin's change is not undone.
            menu.button(slots[i], step < 0 ? Material.RED_DYE : Material.LIME_DYE,
                    "Weight " + (step > 0 ? "+" : "") + step, List.of(),
                    (p, click) -> setWeight(p, id, rewardId, weight -> weight + step));
        }
        menu.button(13, Material.PAPER, "Type an exact weight", List.of("Now: " + reward.weight()),
                (p, click) -> editor.ask(p, "Type the weight (a whole number)", here, text -> {
                    try {
                        int typed = Integer.parseInt(text);
                        setWeight(p, id, rewardId, weight -> typed);
                    } catch (NumberFormatException e) {
                        Messages.error(p, "That is not a whole number.");
                        openReward(p, id, rewardId);
                    }
                }));
        if (index > 0) {
            menu.button(19, Material.SPECTRAL_ARROW, "Move earlier", List.of("Position " + (index + 1)),
                    (p, click) -> move(p, id, rewardId, -1));
        }
        menu.button(20, Material.WRITABLE_BOOK, "Duplicate", List.of(), (p, click) -> duplicate(p, id, rewardId));
        menu.button(21, Material.ITEM_FRAME, "Icon", List.of("What menus show for this reward"),
                (p, click) -> openIcon(p, id, rewardId));
        menu.button(22, Material.NAME_TAG, "Name in menus",
                List.of("Click to type it", "Right-click for the default"), (p, click) -> {
                    if (click.isRightClick()) {
                        changeReward(p, id, rewardId, r -> r.set("name", null), here);
                    } else {
                        editor.ask(p, "Type the name shown in menus", here,
                                text -> changeReward(p, id, rewardId, r -> r.set("name", text), here));
                    }
                });
        switch (reward.type()) {
            case ITEM -> menu.button(23, Material.CHEST, "Items: " + reward.data().size(),
                    List.of("Add or remove items"), (p, click) -> openItems(p, id, rewardId));
            case COMMAND -> menu.button(23, Material.COMMAND_BLOCK, "Commands: " + reward.data().size(),
                    List.of("Add, change or remove"), (p, click) -> openCommands(p, id, rewardId));
            case MONEY -> menu.button(23, Material.GOLD_INGOT, "Amount: " + reward.data().get(0),
                    List.of("You type it in chat"), (p, click) -> editor.ask(p, "Type the amount of money", here,
                            text -> setAmount(p, id, rewardId, text)));
        }
        if (index < all.size() - 1) {
            menu.button(25, Material.SPECTRAL_ARROW, "Move later", List.of("Position " + (index + 1)),
                    (p, click) -> move(p, id, rewardId, 1));
        }
        Editor.back(menu, 27, p -> open(p, id, index / PAGE));
        menu.button(35, Material.BARRIER, "Delete reward", List.of("Shift-click to delete"), (p, click) -> {
            if (!click.isShiftClick()) {
                return;
            }
            editor.tryChange(p, id, file -> {
                ConfigurationSection rewards = file.getConfigurationSection("rewards");
                if (rewards != null && rewards.getKeys(false).equals(java.util.Set.of(rewardId))) {
                    return "A crate needs a reward. Add another one before deleting this one.";
                }
                file.set("rewards." + rewardId, null);
                return null;
            }, () -> {
                if (find(editor.plugin.crates().get(id), rewardId) == null) {
                    open(p, id, index / PAGE);
                } else {
                    openReward(p, id, rewardId);
                }
            });
        });
        player.openInventory(menu.getInventory());
    }

    private void openIcon(Player player, String id, String rewardId) {
        CrateConfig config = editor.plugin.crates().get(id);
        if (find(config, rewardId) == null) {
            open(player, id, 0);
            return;
        }
        Runnable here = () -> openIcon(player, id, rewardId);
        EditorMenu menu = new EditorMenu(27, "Icon: " + rewardId);
        menu.button(4, config.icon(rewardId), null);
        menu.button(11, Material.BOOK, "Change the icon",
                List.of("Click any item in your own inventory.", "Only its type is used."), null);
        menu.button(15, Material.BUCKET, "Use the default icon", List.of(),
                (p, click) -> changeReward(p, id, rewardId, r -> r.set("icon", null), here));
        Editor.back(menu, 18, p -> openReward(p, id, rewardId));
        menu.onOwnItem((p, item) -> changeReward(p, id, rewardId, r -> r.set("icon", item.getType().name()), here));
        player.openInventory(menu.getInventory());
    }

    private void openItems(Player player, String id, String rewardId) {
        Reward reward = find(editor.plugin.crates().get(id), rewardId);
        YamlConfiguration yaml = editor.yaml(player, id);
        if (reward == null || yaml == null) {
            open(player, id, 0);
            return;
        }
        List<Map<?, ?>> entries = yaml.getMapList("rewards." + rewardId + ".items");
        Runnable here = () -> openItems(player, id, rewardId);
        EditorMenu menu = new EditorMenu(54, "Items: " + rewardId);
        for (int slot = 0; slot < PAGE && slot < entries.size() && slot < reward.data().size(); slot++) {
            Map<?, ?> entry = entries.get(slot);
            ItemStack item = ItemStack.deserializeBytes(Base64.getDecoder().decode(reward.data().get(slot)));
            item.lore(List.of(EditorMenu.line("Shift-click to remove", NamedTextColor.GRAY)));
            menu.button(slot, item, (p, click) -> {
                if (click.isShiftClick()) {
                    changeList(p, id, rewardId, "items", list -> {
                        if (list.size() == 1) {
                            return "A reward needs an item. Delete the reward instead.";
                        }
                        return list.remove(entry) ? null : "That item was changed meanwhile.";
                    }, here);
                }
            });
        }
        Editor.back(menu, 45, p -> openReward(p, id, rewardId));
        menu.button(49, Material.BOOK, "Add an item",
                List.of("Click any item in your own inventory.", "You keep the item; a copy is added."), null);
        menu.onOwnItem((p, item) -> changeList(p, id, rewardId, "items", list -> {
            if (list.size() >= PAGE) {
                return "A reward can hold " + PAGE + " items here.";
            }
            list.add(Map.of("data", Base64.getEncoder().encodeToString(item.serializeAsBytes())));
            return null;
        }, here));
        player.openInventory(menu.getInventory());
    }

    private void openCommands(Player player, String id, String rewardId) {
        Reward reward = find(editor.plugin.crates().get(id), rewardId);
        if (reward == null) {
            open(player, id, 0);
            return;
        }
        Runnable here = () -> openCommands(player, id, rewardId);
        EditorMenu menu = new EditorMenu(54, "Commands: " + rewardId);
        for (int slot = 0; slot < PAGE && slot < reward.data().size(); slot++) {
            String command = reward.data().get(slot);
            menu.button(slot, Material.PAPER, command,
                    List.of("Click to type a new one", "Shift-click to remove"), (p, click) -> {
                        if (!editor.allowedCommands(p)) {
                            return;
                        }
                        if (click.isShiftClick()) {
                            changeList(p, id, rewardId, "commands", list -> {
                                if (list.size() == 1) {
                                    return "A reward needs a command. Delete the reward instead.";
                                }
                                return list.remove(command) ? null : "That command was changed meanwhile.";
                            }, here);
                        } else {
                            askCommand(p, here, typed -> changeList(p, id, rewardId, "commands", list -> {
                                int at = list.indexOf(command);
                                if (at < 0) {
                                    return "That command was changed meanwhile.";
                                }
                                list.set(at, typed);
                                return null;
                            }, here));
                        }
                    });
        }
        Editor.back(menu, 45, p -> openReward(p, id, rewardId));
        menu.button(49, Material.COMMAND_BLOCK, "Add a command",
                List.of("Commands run from left to right", "%player% becomes the winner's name"), (p, click) -> {
                    if (editor.allowedCommands(p)) {
                        askCommand(p, here, typed -> changeList(p, id, rewardId, "commands", list -> {
                            list.add(typed);
                            return null;
                        }, here));
                    }
                });
        player.openInventory(menu.getInventory());
    }

    private void askCommand(Player player, Runnable back, Consumer<String> answer) {
        editor.ask(player, "Type the command without /", back, text -> {
            String command = text.startsWith("/") ? text.substring(1) : text;
            // Checked again: the permission may have gone while the question was open.
            if (editor.allowedCommands(player) && !command.isBlank()) {
                answer.accept(command);
            } else {
                back.run();
            }
        });
    }

    /** Edits one reward, unless another admin deleted it meanwhile. */
    private void changeReward(Player player, String id, String rewardId, Consumer<ConfigurationSection> edit,
            Runnable then) {
        editor.tryChange(player, id, file -> {
            ConfigurationSection reward = file.getConfigurationSection("rewards." + rewardId);
            if (reward == null) {
                return "That reward no longer exists.";
            }
            edit.accept(reward);
            return null;
        }, then);
    }

    /** Edits a list of a reward, such as its commands. */
    @SuppressWarnings("unchecked")
    private <T> void changeList(Player player, String id, String rewardId, String key,
            Function<List<T>, String> edit, Runnable then) {
        editor.tryChange(player, id, file -> {
            ConfigurationSection reward = file.getConfigurationSection("rewards." + rewardId);
            List<?> current = reward == null ? null : reward.getList(key);
            if (current == null) {
                return "That reward no longer exists.";
            }
            List<T> list = new ArrayList<>((List<T>) current);
            String refused = edit.apply(list);
            if (refused == null) {
                reward.set(key, list);
            }
            return refused;
        }, then);
    }

    private void setWeight(Player player, String id, String rewardId, Function<Integer, Integer> weight) {
        changeReward(player, id, rewardId, reward -> reward.set("weight",
                Math.max(1, Math.min(MAX_WEIGHT, weight.apply(reward.getInt("weight"))))),
                () -> openReward(player, id, rewardId));
    }

    private void move(Player player, String id, String rewardId, int by) {
        editor.tryChange(player, id, file -> {
            ConfigurationSection rewards = file.getConfigurationSection("rewards");
            List<String> order = rewards == null ? List.of() : new ArrayList<>(rewards.getKeys(false));
            int from = order.indexOf(rewardId);
            int to = from + by;
            if (from < 0 || to < 0 || to >= order.size()) {
                return "That reward cannot be moved.";
            }
            Collections.swap(order, from, to);
            return rewrite(file, order, Map.of());
        }, () -> openReward(player, id, rewardId));
    }

    private void duplicate(Player player, String id, String rewardId) {
        Reward reward = find(editor.plugin.crates().get(id), rewardId);
        if (reward == null || reward.type() == Reward.Type.COMMAND && !editor.allowedCommands(player)) {
            return;
        }
        editor.tryChange(player, id, file -> {
            ConfigurationSection rewards = file.getConfigurationSection("rewards");
            if (rewards == null || !rewards.contains(rewardId)) {
                return "That reward no longer exists.";
            }
            // Another admin may have replaced it with a command reward since the check above.
            if ("command".equalsIgnoreCase(rewards.getString(rewardId + ".type"))
                    && !player.hasPermission(Editor.COMMANDS)) {
                return "Command rewards need the permission " + Editor.COMMANDS;
            }
            List<String> order = new ArrayList<>(rewards.getKeys(false));
            String copy = freeId(rewards, rewardId);
            order.add(order.indexOf(rewardId) + 1, copy);
            return rewrite(file, order, Map.of(copy, rewardId));
        }, () -> openReward(player, id, rewardId));
    }

    /** Puts the rewards in a new order; {@code copies} maps new reward ids to the ones they copy. */
    private static String rewrite(YamlConfiguration file, List<String> order, Map<String, String> copies) {
        YamlConfiguration before = new YamlConfiguration();
        YamlConfiguration copied = new YamlConfiguration();
        try {
            // Two separate reads, so a copy shares no objects with its original (YAML would write aliases).
            before.loadFromString(file.saveToString());
            copied.loadFromString(file.saveToString());
        } catch (InvalidConfigurationException e) {
            return "Not saved: " + e.getMessage();
        }
        ConfigurationSection rewards = file.getConfigurationSection("rewards");
        rewards.getKeys(false).forEach(key -> rewards.set(key, null));
        for (String key : order) {
            ConfigurationSection from = copies.containsKey(key)
                    ? copied.getConfigurationSection("rewards." + copies.get(key))
                    : before.getConfigurationSection("rewards." + key);
            copy(from, rewards.createSection(key));
            String source = "rewards." + copies.getOrDefault(key, key);
            rewards.setComments(key, before.getComments(source));
            rewards.setInlineComments(key, before.getInlineComments(source));
        }
        return null;
    }

    private static void copy(ConfigurationSection from, ConfigurationSection to) {
        for (String key : from.getKeys(false)) {
            if (from.isConfigurationSection(key)) {
                copy(from.getConfigurationSection(key), to.createSection(key));
            } else {
                to.set(key, from.get(key));
            }
            to.setComments(key, from.getComments(key));
            to.setInlineComments(key, from.getInlineComments(key));
        }
    }

    private static String freeId(ConfigurationSection rewards, String base) {
        String stem = base.substring(0, Math.min(base.length(), 56));
        String id = stem;
        for (int i = 2; rewards.contains(id); i++) {
            id = stem + i;
        }
        return id;
    }

    private boolean addItem(Player player, String id, ItemStack item) {
        // The whole item is stored, so enchantments and data from other plugins survive the save.
        String data = Base64.getEncoder().encodeToString(item.serializeAsBytes());
        String base = item.getType().name().toLowerCase(Locale.ROOT);
        return addReward(player, id, base, Map.of("type", "item", "items", List.of(Map.of("data", data))));
    }

    private void addMoney(Player player, String id, String text) {
        double amount = amount(player, text);
        if (amount > 0) {
            addReward(player, id, "money", Map.of("type", "money", "amount", amount));
        } else {
            open(player, id, 0);
        }
    }

    private void setAmount(Player player, String id, String rewardId, String text) {
        double amount = amount(player, text);
        if (amount > 0) {
            changeReward(player, id, rewardId, r -> r.set("amount", amount), () -> openReward(player, id, rewardId));
        } else {
            openReward(player, id, rewardId);
        }
    }

    /** The typed amount of money, or -1 after telling the player it is not one. */
    private static double amount(Player player, String text) {
        try {
            double amount = Double.parseDouble(text);
            if (amount > 0 && !Double.isInfinite(amount)) {
                return amount;
            }
        } catch (NumberFormatException e) {
            // reported below
        }
        Messages.error(player, "The amount must be a number above 0.");
        return -1;
    }

    private void addCommand(Player player, String id, String text) {
        String command = text.startsWith("/") ? text.substring(1) : text;
        if (!editor.allowedCommands(player) || command.isBlank()) {
            open(player, id, 0);
            return;
        }
        addReward(player, id, "command",
                Map.of("type", "command", "name", "/" + command.split(" ")[0], "commands", List.of(command)));
    }

    private boolean addReward(Player player, String id, String base, Map<String, Object> values) {
        return editor.change(player, id, file -> {
            ConfigurationSection rewards = file.getConfigurationSection("rewards");
            if (rewards == null) {
                rewards = file.createSection("rewards");
            }
            Map<String, Object> reward = new HashMap<>(values);
            reward.put("weight", 10);
            rewards.createSection(freeId(rewards, base), reward);
        }, () -> open(player, id, 0));
    }

    private static Reward find(CrateConfig config, String rewardId) {
        return config == null ? null : config.crate().rewards().stream()
                .filter(r -> r.id().equals(rewardId)).findFirst().orElse(null);
    }

    private static net.kyori.adventure.text.Component chance(CrateConfig config, Reward reward) {
        return EditorMenu.line("Chance: " + PreviewMenu.odds(config.crate(), reward)
                + "  (weight " + reward.weight() + ")", NamedTextColor.YELLOW);
    }
}
