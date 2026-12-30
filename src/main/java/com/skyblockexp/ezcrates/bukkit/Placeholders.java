package com.skyblockexp.ezcrates.bukkit;

import java.util.Map;
import java.util.function.Supplier;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** The %ezcrates_...% placeholders. Only loaded when PlaceholderAPI is installed. */
final class Placeholders extends PlaceholderExpansion {
    private final String version;
    private final PlayerStats stats;
    private final Supplier<Map<String, CrateConfig>> crates;

    Placeholders(String version, PlayerStats stats, Supplier<Map<String, CrateConfig>> crates) {
        this.version = version;
        this.stats = stats;
        this.crates = crates;
    }

    /** Fills in any plugin's placeholders for a player. */
    static String apply(Player player, String text) {
        return PlaceholderAPI.setPlaceholders(player, text);
    }

    @Override
    public String getIdentifier() {
        return "ezcrates";
    }

    @Override
    public String getAuthor() {
        return "EzPlugins";
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public boolean persist() {
        return true; // registered by the plugin itself, so it must survive /papi reload
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        return value(stats, crates.get(), player, params);
    }

    /**
     * Crate placeholders work without a player. Player placeholders are empty for a player who is not
     * online or not loaded yet. Null for an unknown placeholder or crate.
     */
    static String value(PlayerStats stats, Map<String, CrateConfig> crates, OfflinePlayer player, String params) {
        if (params.equals("crates")) {
            return Integer.toString(crates.size());
        }
        if (params.startsWith("name_") || params.startsWith("rewards_")) {
            CrateConfig config = crates.get(params.substring(params.indexOf('_') + 1));
            if (config == null) {
                return null;
            }
            return params.startsWith("name_") ? LegacyComponentSerializer.legacySection().serialize(config.name())
                    : Integer.toString(config.crate().rewards().size());
        }
        boolean keys = params.equals("keys") || params.startsWith("keys_");
        boolean opened = params.equals("opened") || params.startsWith("opened_");
        if (!keys && !opened && !params.equals("pending")) {
            return null;
        }
        PlayerStats.Snapshot snapshot = player == null ? null : stats.of(player.getUniqueId());
        if (snapshot == null) {
            return "";
        }
        if (params.equals("pending")) {
            return Integer.toString(snapshot.pending());
        }
        Map<String, Integer> counts = keys ? snapshot.keys() : snapshot.opened();
        int split = params.indexOf('_');
        return Integer.toString(split < 0 ? counts.values().stream().mapToInt(Integer::intValue).sum()
                : counts.getOrDefault(params.substring(split + 1), 0));
    }
}
