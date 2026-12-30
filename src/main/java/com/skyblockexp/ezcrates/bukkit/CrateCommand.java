package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import com.skyblockexp.ezcrates.core.Claim;
import com.skyblockexp.ezcrates.core.LogEntry;
import com.skyblockexp.ezcrates.core.Reward;
import com.skyblockexp.ezcrates.core.Storage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** /ezcrates. Replies from the database thread are safe: sending a message is thread safe. */
final class CrateCommand implements TabExecutor {
    private static final List<String> PLAYER = List.of("claim", "keys");
    private static final List<String> ADMIN =
            List.of("create", "edit", "give", "giveall", "set", "remove", "preview", "reload", "log", "stuck", "retry",
                    "resolve");

    private final EzCratesPlugin plugin;

    CrateCommand(EzCratesPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return false;
        }
        String action = args[0].toLowerCase();
        String permission = PLAYER.contains(action) ? "ezcrates.use" : "ezcrates.admin";
        if (!sender.hasPermission(permission)) {
            Messages.error(sender, "You do not have permission.");
            return true;
        }
        switch (action) {
            case "claim" -> {
                if (sender instanceof Player player) {
                    plugin.claimAll(player);
                }
            }
            case "keys" -> {
                if (sender instanceof Player player) {
                    plugin.service().keys(player.getUniqueId()).thenAccept(keys ->
                            Messages.info(player, keys.isEmpty() ? "You have no virtual keys." : "Virtual keys: " + keys));
                }
            }
            case "create", "edit" -> edit(sender, args, action.equals("create"));
            case "give" -> give(sender, args);
            case "giveall" -> giveAll(sender, args);
            case "set" -> set(sender, args);
            case "remove" -> remove(sender);
            case "preview" -> preview(sender, args);
            case "reload" -> {
                List<String> problems = plugin.reload();
                problems.forEach(problem -> Messages.error(sender, problem));
                Messages.info(sender, "Loaded " + plugin.crates().size() + " crate(s).");
            }
            case "log" -> log(sender, args);
            case "stuck" -> plugin.service().stuck().thenAccept(stuck -> {
                Messages.info(sender, stuck.size() + " claim(s) need a decision.");
                stuck.forEach(c -> Messages.info(sender, c.id() + " player=" + c.player() + " crate=" + c.crate()
                        + " reward=" + c.rewardId()));
            });
            case "retry", "resolve" -> settle(sender, args, action.equals("retry"));
            default -> {
                return false;
            }
        }
        return true;
    }

    /** create &lt;id&gt;, or edit [id] */
    private void edit(CommandSender sender, String[] args, boolean create) {
        if (!(sender instanceof Player player)) {
            Messages.error(sender, "The editor can only be used in game.");
        } else if (args.length >= 2) {
            String id = args[1].toLowerCase();
            if (create) {
                plugin.editor().create(player, id);
            } else if (plugin.editor().exists(id)) {
                plugin.editor().openHub(player, id);
            } else {
                Messages.error(sender, "Unknown crate: " + id);
            }
        } else if (create) {
            Messages.error(sender, "/ezcrates create <id>");
        } else {
            plugin.editor().openList(player);
        }
    }

    /** give &lt;player&gt; &lt;crate&gt; [amount] [virtual|physical] */
    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            Messages.error(sender, "/ezcrates give <player> <crate> [amount] [virtual|physical]");
            return;
        }
        OfflinePlayer target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            target = Bukkit.getOfflinePlayerIfCached(args[1]);
        }
        if (target == null) {
            Messages.error(sender, "Unknown player: " + args[1]);
            return;
        }
        CrateConfig config = crate(sender, args[2]);
        Integer amount = amount(sender, args.length > 3 ? args[3] : "1");
        if (config == null || amount == null) {
            return;
        }
        if (args.length > 4 && args[4].equalsIgnoreCase("physical")) {
            if (!(target instanceof Player player) || !player.isOnline()) {
                Messages.error(sender, "Physical keys need an online player.");
                return;
            }
            givePhysical(player, config, amount);
        } else {
            giveVirtual(sender, target.getUniqueId(), config, amount);
        }
        Messages.info(sender, "Gave " + amount + " " + config.crate().id() + " key(s) to " + args[1]);
    }

    /** giveall &lt;crate&gt; [amount] [virtual|physical], to everyone online */
    private void giveAll(CommandSender sender, String[] args) {
        CrateConfig config = args.length < 2 ? null : crate(sender, args[1]);
        Integer amount = amount(sender, args.length > 2 ? args[2] : "1");
        if (config == null || amount == null) {
            return;
        }
        boolean physical = args.length > 3 && args[3].equalsIgnoreCase("physical");
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (physical) {
                givePhysical(player, config, amount);
            } else {
                giveVirtual(sender, player.getUniqueId(), config, amount);
            }
        }
        Messages.info(sender, "Gave keys to " + Bukkit.getOnlinePlayers().size() + " player(s).");
    }

    private void giveVirtual(CommandSender sender, UUID player, CrateConfig config, int amount) {
        plugin.service().addKeys(player, config.crate().id(), amount).whenComplete((ignored, error) -> {
            if (error != null) {
                Messages.error(sender, "Could not save keys for " + player + "; see the console.");
            }
        });
    }

    /**
     * Registers one serial per key before handing any out. Keys that do not fit, or whose player left,
     * are swapped for virtual keys, so none are dropped or lost.
     */
    private void givePhysical(Player player, CrateConfig config, int amount) {
        UUID id = player.getUniqueId();
        String crate = config.crate().id();
        plugin.service().issueKeys(id, crate, amount).whenComplete((serials, error) -> {
            if (error != null) {
                plugin.getLogger().severe(amount + " physical " + crate + " key(s) were not given to " + id);
                return;
            }
            Runnable gone = () -> plugin.service().revokeToVirtual(serials, id, crate);
            Consumer<Player> hand = p -> {
                List<UUID> left = new ArrayList<>();
                for (UUID serial : serials) {
                    if (!p.getInventory().addItem(plugin.keys().create(config, serial)).isEmpty()) {
                        left.add(serial);
                    }
                }
                if (!left.isEmpty()) {
                    plugin.service().revokeToVirtual(left, id, crate);
                    Messages.info(p, left.size() + " key(s) did not fit and were added as virtual keys.");
                }
            };
            if (!plugin.isEnabled()
                    || player.getScheduler().run(plugin, task -> hand.accept(player), gone) == null) {
                gone.run();
            }
        });
    }

    private void set(CommandSender sender, String[] args) {
        CrateConfig config = args.length < 2 ? null : crate(sender, args[1]);
        Block block = sender instanceof Player player ? player.getTargetBlockExact(5) : null;
        if (config == null || block == null) {
            Messages.error(sender, "Look at a block and use /ezcrates set <crate>");
            return;
        }
        plugin.placeCrate(sender, block, config.crate().id());
    }

    private void remove(CommandSender sender) {
        Block block = sender instanceof Player player ? player.getTargetBlockExact(5) : null;
        if (block == null || !plugin.blocks().containsKey(EzCratesPlugin.location(block))) {
            Messages.error(sender, "Look at a crate block first.");
            return;
        }
        plugin.removeCrate(sender, EzCratesPlugin.location(block));
    }

    /** preview &lt;preset&gt;: plays particles around the block being looked at, giving nothing. */
    private void preview(CommandSender sender, String[] args) {
        Block block = sender instanceof Player player ? player.getTargetBlockExact(5) : null;
        var preset = args.length < 2 ? null : ParticlePreset.byId(args[1]).orElse(null);
        if (block == null || preset == null) {
            Messages.error(sender, "Look at a block and use /ezcrates preview <"
                    + String.join("|", presetIds()) + ">");
            return;
        }
        plugin.animations().playAround(block, List.of(preset));
    }

    private static List<String> presetIds() {
        return Arrays.stream(ParticlePreset.values()).map(ParticlePreset::id).toList();
    }

    private static final int LOG_PAGE = 10;
    private static final DateTimeFormatter LOG_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    /** log [player] [page], newest first. */
    private void log(CommandSender sender, String[] args) {
        // A lone number is a page; "*" means everyone, for a player whose name is a number.
        boolean onlyPage = args.length == 2 && args[1].matches("\\d{1,6}");
        String name = args.length < 2 || onlyPage || args[1].equals("*") ? null : args[1];
        String pageText = onlyPage ? args[1] : args.length > 2 ? args[2] : "1";
        if (!pageText.matches("\\d{1,6}") || Integer.parseInt(pageText) < 1) {
            Messages.error(sender, "/ezcrates log [player] [page]");
            return;
        }
        int page = Integer.parseInt(pageText);
        UUID player = null;
        if (name != null) {
            OfflinePlayer target = Bukkit.getPlayerExact(name);
            if (target == null) {
                target = Bukkit.getOfflinePlayerIfCached(name);
            }
            if (target == null) {
                Messages.error(sender, "Unknown player: " + name);
                return;
            }
            player = target.getUniqueId();
        }
        plugin.service().log(player, (page - 1) * LOG_PAGE, LOG_PAGE).whenComplete((entries, error) -> {
            if (error != null) {
                Messages.error(sender, "Could not read the log; see the console.");
                return;
            }
            Messages.info(sender, entries.isEmpty() ? "No openings on page " + page + "." : "Openings, page " + page);
            entries.forEach(entry -> Messages.info(sender, line(entry)));
        });
    }

    private static String line(LogEntry entry) {
        Claim claim = entry.claim();
        String name = Bukkit.getOfflinePlayer(claim.player()).getName();
        String state = switch (entry.state()) {
            case Storage.DELIVERED -> "given";
            case Storage.PENDING -> "waiting";
            default -> "unfinished";
        };
        return LOG_TIME.format(Instant.ofEpochMilli(entry.created())) + " "
                + (name == null ? claim.player() : name) + " " + claim.crate() + ": " + claim.rewardId()
                + (claim.type() == Reward.Type.MONEY ? " (" + String.join(" ", claim.data()) + ")" : "")
                + " [" + state + "]";
    }

    private void settle(CommandSender sender, String[] args, boolean retry) {
        UUID id;
        try {
            id = UUID.fromString(args[1]);
        } catch (RuntimeException e) {
            Messages.error(sender, "Give a claim id from /ezcrates stuck");
            return;
        }
        plugin.service().settle(id, retry).thenAccept(done -> {
            if (done) {
                Messages.info(sender, retry ? "Queued again." : "Closed as delivered.");
            } else {
                Messages.error(sender, "No stuck claim with that id.");
            }
        });
    }

    private CrateConfig crate(CommandSender sender, String id) {
        CrateConfig config = plugin.crates().get(id.toLowerCase());
        if (config == null) {
            Messages.error(sender, "Unknown crate: " + id);
        }
        return config;
    }

    private Integer amount(CommandSender sender, String text) {
        try {
            int amount = Integer.parseInt(text);
            if (amount >= 1 && amount <= 1000) {
                return amount;
            }
        } catch (NumberFormatException ignored) {
            // reported below
        }
        Messages.error(sender, "Amount must be 1-1000.");
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1) {
            return Arrays.asList((sender.hasPermission("ezcrates.admin")
                    ? java.util.stream.Stream.concat(PLAYER.stream(), ADMIN.stream()) : PLAYER.stream())
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toArray(String[]::new));
        }
        String action = args[0].toLowerCase();
        if (args.length == 2 && action.equals("preview")) {
            return presetIds().stream().filter(s -> s.startsWith(args[1].toLowerCase())).toList();
        }
        if ((args.length == 2 && (action.equals("set") || action.equals("giveall") || action.equals("edit")))
                || (args.length == 3 && action.equals("give"))) {
            return plugin.crates().keySet().stream().filter(s -> s.startsWith(args[args.length - 1])).toList();
        }
        return null;
    }
}
