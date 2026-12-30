package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.CrateService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keys, waiting rewards and openings of online players, kept in memory because placeholders are asked for on
 * server threads, which may not wait for the database.
 */
final class PlayerStats {
    record Snapshot(Map<String, Integer> keys, int pending, Map<String, Integer> opened) {
    }

    private final CrateService service;
    private final Map<UUID, Snapshot> online = new ConcurrentHashMap<>();

    PlayerStats(CrateService service) {
        this.service = service;
        service.onChange(player -> {
            if (online.containsKey(player)) {
                load(player);
            }
        });
    }

    /** Starts keeping a player's numbers; call when they join. */
    void track(UUID player) {
        online.putIfAbsent(player, new Snapshot(Map.of(), -1, Map.of()));
        load(player);
    }

    void forget(UUID player) {
        online.remove(player);
    }

    /** Null until loaded, and for offline players. */
    Snapshot of(UUID player) {
        Snapshot snapshot = online.get(player);
        return snapshot == null || snapshot.pending() < 0 ? null : snapshot;
    }

    /** Reads on the database thread, so results are stored in the order the changes happened. */
    private void load(UUID player) {
        service.query(db -> {
            Snapshot snapshot = new Snapshot(Map.copyOf(db.keys(player)), db.pending(player).size(),
                    Map.copyOf(db.opened(player)));
            online.computeIfPresent(player, (id, old) -> snapshot);
            return null;
        });
    }
}
