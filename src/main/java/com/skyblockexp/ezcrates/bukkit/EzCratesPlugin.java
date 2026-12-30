package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.bukkit.animation.AnimationSettings;
import com.skyblockexp.ezcrates.bukkit.animation.Animations;
import com.skyblockexp.ezcrates.bukkit.animation.GuiStyle;
import com.skyblockexp.ezcrates.core.Claim;
import com.skyblockexp.ezcrates.core.CrateService;
import com.skyblockexp.ezcrates.core.Outcome;
import com.skyblockexp.ezcrates.core.Reward;
import com.skyblockexp.ezcrates.core.Storage;
import java.io.File;
import java.security.SecureRandom;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public class EzCratesPlugin extends JavaPlugin {
    private volatile Map<String, CrateConfig> crates = Map.of();
    private final Map<Storage.Location, String> blocks = new ConcurrentHashMap<>();
    /** Players with an opening or claim in progress; further clicks are ignored. */
    private final Set<UUID> busy = ConcurrentHashMap.newKeySet();
    private CrateService service;
    private BukkitGranter granter;
    private Money money;
    private Keys keys;
    private Animations animations;
    private Holograms holograms;
    private Editor editor;
    /** What opens the admin hub on a crate block; {@code editor.open-on} in config.yml. */
    private volatile String editorOpenOn = "right-click";
    private PlayerStats stats;
    private DupeAlerts alerts;
    /** How the last reload read crate files; the editor validates with the same settings. */
    private volatile CrateFiles.Validator validator;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "crates").exists()) {
            saveResource("crates/example.yml", false);
        }
        try {
            service = new CrateService(openStorage(), new SecureRandom(), getLogger());
            // Startup only: wait, so crate blocks are protected before anyone can join.
            blocks.putAll(service.query(Storage::blocks).join());
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not open the database", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        stats = new PlayerStats(service);
        getServer().getOnlinePlayers().forEach(player -> stats.track(player.getUniqueId()));
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new Placeholders(getPluginMeta().getVersion(), stats, this::crates).register();
        }
        money = createMoney();
        granter = new BukkitGranter(this, money, this::save);
        keys = new Keys(this);
        alerts = new DupeAlerts(this);
        animations = new Animations(this);
        holograms = new Holograms(this, getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")
                ? Placeholders::apply : null);
        editor = new Editor(this, new CrateFiles(new File(getDataFolder(), "crates"),
                file -> validator.check(file)));
        reload().forEach(problem -> getLogger().severe(problem));
        getServer().getPluginManager().registerEvents(new CrateListener(this), this);
        getServer().getPluginManager().registerEvents(animations, this);
        getServer().getPluginManager().registerEvents(editor, this);
        holograms.start();
        getCommand("ezcrates").setExecutor(new CrateCommand(this));
        getLogger().info("Ready. Loaded " + crates.size() + " crate(s).");
        service.stuck().thenAccept(stuck -> {
            if (!stuck.isEmpty()) {
                getLogger().warning(stuck.size() + " claim(s) were cut off mid-delivery. Check /ezcrates stuck");
            }
        });
    }

    @Override
    public void onDisable() {
        if (animations != null) {
            animations.shutdown();
        }
        if (holograms != null) {
            holograms.shutdown();
        }
        closeMenus();
        busy.clear();
        if (service != null) {
            service.close();
            service = null;
        }
    }

    /** An open menu would become takeable once this plugin's listeners are gone. */
    private void closeMenus() {
        for (Player player : getServer().getOnlinePlayers()) {
            try {
                Object holder = player.getOpenInventory().getTopInventory().getHolder();
                if (holder instanceof PreviewMenu || holder instanceof EditorMenu) {
                    player.closeInventory();
                }
            } catch (RuntimeException e) {
                // Folia may refuse this during shutdown; the player is about to be disconnected anyway.
                getLogger().fine("Could not close a menu: " + e.getMessage());
            }
        }
    }

    private Storage openStorage() throws Exception {
        if (getConfig().getString("storage.type", "sqlite").equalsIgnoreCase("mysql")) {
            Class.forName("com.mysql.cj.jdbc.Driver");
            String url = "jdbc:mysql://" + getConfig().getString("storage.mysql.host") + ":"
                    + getConfig().getInt("storage.mysql.port") + "/" + getConfig().getString("storage.mysql.database");
            return new Storage(url, getConfig().getString("storage.mysql.username"),
                    getConfig().getString("storage.mysql.password"));
        }
        Class.forName("org.sqlite.JDBC");
        getDataFolder().mkdirs();
        return new Storage("jdbc:sqlite:" + new File(getDataFolder(), "data.db"), null, null);
    }

    /** Writes the player's inventory to disk. */
    void save(Player player) {
        player.saveData();
    }

    Money createMoney() {
        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            return new VaultMoney();
        }
        return new Money() {
            @Override
            public boolean available(String currency) {
                return false;
            }

            @Override
            public boolean deposit(org.bukkit.OfflinePlayer player, double amount, String currency) {
                return false;
            }
        };
    }

    /**
     * Reads all crate files. A broken file disables only that crate; its keys are kept. Synchronized,
     * because on Folia admins on different region threads can save at the same moment.
     */
    synchronized List<String> reload() {
        reloadConfig(); // for animation and economy settings; storage is only read at startup
        String currency = getConfig().getString("economy.currency", "").trim();
        if (currency.contains("\n")) {
            currency = "";
        }
        Map<String, CrateConfig> loaded = new TreeMap<>();
        List<String> problems = new java.util.ArrayList<>();
        AnimationSettings animation = AnimationSettings.DEFAULTS;
        try {
            animation = AnimationSettings.read(getConfig().getConfigurationSection("animation"), animation);
        } catch (IllegalArgumentException e) {
            problems.add("config.yml: " + e.getMessage());
        }
        AnimationSettings defaults = animation;
        HologramSettings floating = HologramSettings.DEFAULTS;
        try {
            floating = HologramSettings.read(getConfig().getConfigurationSection("hologram"), floating);
        } catch (IllegalArgumentException e) {
            problems.add("config.yml: " + e.getMessage());
        }
        HologramSettings hologram = floating;
        // YAML reads a bare off as false.
        String openOn = getConfig().getString("editor.open-on", "right-click").toLowerCase(java.util.Locale.ROOT);
        openOn = openOn.equals("false") ? "off" : openOn;
        if (!List.of("right-click", "sneak-right-click", "off").contains(openOn)) {
            problems.add("config.yml: editor.open-on must be right-click, sneak-right-click or off");
            openOn = "right-click";
        }
        editorOpenOn = openOn;
        String paidIn = currency.isEmpty() ? null : currency;
        validator = file -> CrateConfig.load(file, defaults, hologram, paidIn);
        File[] files = new File(getDataFolder(), "crates").listFiles((dir, name) -> name.endsWith(".yml"));
        for (File file : files == null ? new File[0] : files) {
            try {
                CrateConfig config = CrateConfig.load(file, defaults, hologram, paidIn);
                loaded.put(config.crate().id(), config);
            } catch (Exception e) {
                problems.add(file.getName() + ": " + e.getMessage());
            }
        }
        crates = loaded;
        if (!currency.isEmpty() && !money.available(currency)) {
            problems.add("config.yml: currency '" + currency + "' is not available. It needs EzEconomy with "
                    + "multi-currency enabled; crates with money rewards stay closed until then");
        }
        return problems;
    }

    /** Shows the rewards and odds. Must run on the player's thread. */
    void preview(Player player, String crateId) {
        CrateConfig config = crates.get(crateId);
        if (config == null) {
            Messages.error(player, "This crate is unavailable.");
            return;
        }
        PreviewMenu.open(player, config);
    }

    /** Opens a crate for a click on its block. Must run on the player's thread. */
    void open(Player player, String crateId, Block block) {
        CrateConfig config = crates.get(crateId);
        if (config == null) {
            Messages.error(player, "This crate is unavailable. Your key was not used.");
            return;
        }
        if (config.crate().rewards().stream().anyMatch(
                r -> r.type() == Reward.Type.MONEY && !money.available(CrateConfig.currency(r.data())))) {
            Messages.error(player, "The economy is not available for this crate. Your key was not used.");
            return;
        }
        UUID id = player.getUniqueId();
        if (!busy.add(id)) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        boolean physical = crateId.equals(keys.crateOf(hand));
        UUID serial = physical ? keys.serialOf(hand) : null;
        ItemStack spent = null;
        if (physical) {
            alerts.scan(player); // before removal, so both copies are still there to count
            if (serial == null) {
                busy.remove(id);
                alerts.refused(player, crateId, null);
                Messages.error(player, "This key is not valid.");
                return;
            }
            spent = hand.clone();
            spent.setAmount(1);
            // Removed now, on this thread, so the same item cannot be spent twice.
            ItemStack rest = hand.clone();
            rest.setAmount(hand.getAmount() - 1);
            player.getInventory().setItemInMainHand(rest.getAmount() == 0 ? null : rest);
        }
        ItemStack original = spent;
        (physical ? service.openWithKey(id, config.crate(), serial) : service.open(id, config.crate(), true))
                .whenComplete((claim, error) -> {
            if (error != null) {
                busy.remove(id);
                onPlayer(player, p -> {
                    if (physical) {
                        giveBack(p, original);
                    }
                    Messages.error(p, "Could not open the crate. Your key was not used.");
                }, physical ? "a physical " + crateId + " key was not returned to " + id : null);
                return;
            }
            if (claim.isEmpty()) {
                busy.remove(id);
                onPlayer(player, p -> {
                    if (physical) {
                        // Refused keys are not taken away: staff decide what happens to them.
                        giveBack(p, original);
                        alerts.refused(p, crateId, serial);
                        Messages.error(p, "This key has already been used or is not valid.");
                    } else {
                        Messages.error(p, "You have no key for this crate.");
                    }
                }, physical ? "a refused " + crateId + " key was not returned to " + id : null);
                return;
            }
            if (physical) {
                // Persist the spent key so a crash does not bring it back next to the recorded reward.
                onPlayer(player, this::save, null);
            }
            reveal(player, config, claim.get(), block);
        });
    }

    /** Puts a key taken from the hand back, unchanged. */
    private static void giveBack(Player player, ItemStack key) {
        if (player.getInventory().getItemInMainHand().getType().isAir()) {
            player.getInventory().setItemInMainHand(key);
        } else {
            player.getInventory().addItem(key).values()
                    .forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
        }
    }

    /**
     * Shows the recorded claim, then delivers it. The claim stays PENDING until the animation is over,
     * so leaving or stopping the server part way through loses nothing.
     */
    private void reveal(Player player, CrateConfig config, Claim claim, Block block) {
        AnimationSettings animation = config.animation();
        Runnable finish = () -> {
            animations.playAround(block, animation.particles());
            deliver(player, claim);
        };
        if (animation.gui() == GuiStyle.NONE) {
            finish.run();
            return;
        }
        Runnable abandon = () -> busy.remove(claim.player());
        Consumer<Player> show = p -> animations.openMenu(p, config.name(), animation, config.icon(claim.rewardId()),
                () -> config.icon(config.crate().pick(ThreadLocalRandom.current()).id()), finish, abandon);
        if (!isEnabled() || player.getScheduler().run(this, task -> show.accept(player), abandon) == null) {
            abandon.run();
        }
    }

    private void deliver(Player player, Claim claim) {
        service.deliver(claim, granter).whenComplete((outcome, failure) -> {
            busy.remove(claim.player());
            onPlayer(player, p -> report(p, claim, outcome), null);
        });
    }

    /** Delivers everything in the player's queue, one after another. */
    void claimAll(Player player) {
        UUID id = player.getUniqueId();
        if (!busy.add(id)) {
            return;
        }
        service.pending(id).thenCompose(pending -> {
            if (pending.isEmpty()) {
                onPlayer(player, p -> Messages.info(p, "You have nothing to claim."), null);
            }
            CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
            for (Claim claim : pending) {
                chain = chain.thenCompose(ignored -> service.deliver(claim, granter))
                        .thenAccept(outcome -> onPlayer(player, p -> report(p, claim, outcome), null));
            }
            return chain;
        }).whenComplete((ignored, error) -> busy.remove(id));
    }

    private void report(Player player, Claim claim, Outcome outcome) {
        if (outcome == Outcome.DELIVERED) {
            Messages.info(player, "You received: " + claim.rewardId());
        } else if (outcome == Outcome.NOT_DELIVERED) {
            Messages.error(player, "Your reward " + claim.rewardId() + " is waiting. Make room, then use /crates claim");
        } else {
            Messages.error(player, "Something went wrong with your reward. Please tell an admin.");
        }
    }

    /**
     * Runs on the player's thread if they are still here.
     *
     * @param lost what to log if they are not, or null
     */
    void onPlayer(Player player, Consumer<Player> action, String lost) {
        Runnable gone = () -> {
            if (lost != null) {
                getLogger().severe(lost);
            }
        };
        if (!isEnabled() || player.getScheduler().run(this, task -> action.accept(player), gone) == null) {
            gone.run();
        }
    }

    /** Makes a block a crate and saves it. */
    void placeCrate(CommandSender sender, Block block, String id) {
        placeCrate(sender, location(block), id);
    }

    void placeCrate(CommandSender sender, Storage.Location at, String id) {
        blocks.put(at, id);
        service.query(db -> {
            db.setBlock(at, id);
            return null;
        }).whenComplete((ignored, error) -> {
            if (error == null) {
                Messages.info(sender, "Placed crate " + id);
            } else {
                Messages.error(sender, "Placed, but not saved: it will be gone after a restart.");
            }
        });
    }

    /** Makes a crate block an ordinary block again and saves that. */
    void removeCrate(CommandSender sender, Storage.Location at) {
        blocks.remove(at);
        service.query(db -> {
            db.removeBlock(at);
            return null;
        }).whenComplete((ignored, error) -> {
            if (error == null) {
                Messages.info(sender, "Crate removed.");
            } else {
                Messages.error(sender, "Removed, but not saved: it will be back after a restart.");
            }
        });
    }

    String editorOpenOn() {
        return editorOpenOn;
    }

    PlayerStats stats() {
        return stats;
    }

    Editor editor() {
        return editor;
    }

    static Storage.Location location(Block block) {
        return new Storage.Location(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    Map<String, CrateConfig> crates() {
        return crates;
    }

    Map<Storage.Location, String> blocks() {
        return blocks;
    }

    Holograms holograms() {
        return holograms;
    }

    Animations animations() {
        return animations;
    }

    CrateService service() {
        return service;
    }

    DupeAlerts alerts() {
        return alerts;
    }

    Keys keys() {
        return keys;
    }
}
