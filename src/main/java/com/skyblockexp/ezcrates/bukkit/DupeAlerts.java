package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.IssuedKey;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Tells the console and staff about copied, used or unknown keys. */
final class DupeAlerts {
    static final String PERMISSION = "ezcrates.notify.dupe";
    /** The same finding about the same player and key is reported at most this often, so clicking cannot flood chat. */
    private static final long QUIET_MILLIS = 60_000;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private final EzCratesPlugin plugin;
    private final Map<String, Long> reported = new ConcurrentHashMap<>();

    DupeAlerts(EzCratesPlugin plugin) {
        this.plugin = plugin;
    }

    /** A key that was refused when used. Safe from any thread. */
    void refused(Player player, String crate, UUID serial) {
        if (serial == null) {
            report(player, "unmarked " + crate, "tried a " + crate + " key without a serial");
            return;
        }
        plugin.service().key(serial).thenAccept(found -> report(player, "refused " + serial,
                "tried a " + crate + " key " + found.map(DupeAlerts::history).orElse("this server never issued")
                        + " [key " + serial + "]"));
    }

    private static String history(IssuedKey key) {
        String given = "given to " + name(key.issuedTo());
        return key.usedBy() == null ? "made for the " + key.crate() + " crate, " + given
                : "already used by " + name(key.usedBy()) + " at " + TIME.format(Instant.ofEpochMilli(key.usedAt()))
                        + ", " + given;
    }

    private static String name(UUID player) {
        String name = Bukkit.getOfflinePlayer(player).getName();
        return name == null ? player.toString() : name;
    }

    /** Looks for several items with one serial. Must run on the player's thread. */
    void scan(Player player) {
        Map<UUID, Integer> counts = new HashMap<>();
        for (ItemStack[] contents : new ItemStack[][] {
                player.getInventory().getContents(), player.getEnderChest().getContents()}) {
            for (ItemStack item : contents) {
                UUID serial = plugin.keys().serialOf(item);
                if (serial != null) {
                    counts.merge(serial, item.getAmount(), Integer::sum);
                }
            }
        }
        counts.forEach((serial, count) -> {
            if (count > 1) {
                report(player, "copies " + serial, "holds " + count + " copies of one key [key " + serial + "]");
            }
        });
    }

    private void report(Player player, String subject, String what) {
        long now = System.currentTimeMillis();
        reported.values().removeIf(last -> now - last > QUIET_MILLIS);
        if (reported.putIfAbsent(player.getUniqueId() + " " + subject, now) != null) {
            return;
        }
        String message = "Possible key dupe: " + player.getName() + " " + what;
        plugin.getLogger().warning(message);
        if (!plugin.isEnabled()) {
            return;
        }
        Bukkit.getGlobalRegionScheduler().execute(plugin, () -> {
            for (Player staff : Bukkit.getOnlinePlayers()) {
                plugin.onPlayer(staff, p -> {
                    if (p.hasPermission(PERMISSION)) {
                        Messages.error(p, "[EzCrates] " + message);
                    }
                }, null);
            }
        });
    }
}
