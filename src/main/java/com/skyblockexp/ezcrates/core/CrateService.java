package com.skyblockexp.ezcrates.core;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.random.RandomGenerator;

/** Opening, keys and the claim queue. All storage work runs on one database thread. */
public final class CrateService implements AutoCloseable {
    /** A storage call. */
    @FunctionalInterface
    public interface Query<T> {
        T run(Storage storage) throws Exception;
    }

    private final Storage storage;
    private final RandomGenerator random;
    private final Logger logger;
    private final ExecutorService database = Executors.newSingleThreadExecutor(
            task -> new Thread(task, "EzCrates-database"));
    /** Claims this server is delivering right now. */
    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    /** Claims marked DELIVERING for which nothing has been given yet. */
    private final Set<UUID> notStarted = ConcurrentHashMap.newKeySet();

    /** Told, on the database thread, that a player's keys or waiting rewards changed. */
    private volatile Consumer<UUID> changed = player -> {
    };

    public CrateService(Storage storage, RandomGenerator random, Logger logger) {
        this.storage = storage;
        this.random = random;
        this.logger = logger;
    }

    public void onChange(Consumer<UUID> listener) {
        changed = listener;
    }

    public <T> CompletableFuture<T> query(Query<T> query) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return query.run(storage);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Database error", e);
                throw new IllegalStateException(e);
            }
        }, database);
    }

    /**
     * Picks a reward and records it, taking a virtual key in the same transaction if asked.
     *
     * @return empty if the player has no virtual key
     */
    public CompletableFuture<Optional<Claim>> open(UUID player, Crate crate, boolean takeVirtualKey) {
        return record(player, crate, takeVirtualKey, null);
    }

    /**
     * Like {@link #open}, spending a physical key. The caller removes the item first.
     *
     * @return empty if the key is unknown, for another crate, or already used
     */
    public CompletableFuture<Optional<Claim>> openWithKey(UUID player, Crate crate, UUID serial) {
        return record(player, crate, false, Objects.requireNonNull(serial));
    }

    private CompletableFuture<Optional<Claim>> record(UUID player, Crate crate, boolean takeVirtualKey,
            UUID serial) {
        Reward reward;
        synchronized (random) {
            reward = crate.pick(random);
        }
        Claim claim = new Claim(UUID.randomUUID(), player, crate.id(), reward.id(), reward.type(), reward.data());
        return query(db -> {
            if (!db.recordOpening(claim, takeVirtualKey, serial)) {
                return Optional.empty();
            }
            changed.accept(player);
            return Optional.of(claim);
        });
    }

    /** Delivers a pending claim. Only one caller can win the PENDING to DELIVERING step. */
    public CompletableFuture<Outcome> deliver(Claim claim, Granter granter) {
        UUID id = claim.id();
        return query(db -> {
            if (!db.transition(id, Storage.PENDING, Storage.DELIVERING)) {
                return false;
            }
            active.add(id);
            notStarted.add(id);
            return true;
        }).thenCompose(won -> {
            if (!won) {
                return CompletableFuture.completedFuture(Outcome.NOT_DELIVERED);
            }
            CompletableFuture<Outcome> granted;
            try {
                granted = granter.grant(claim, () -> notStarted.remove(id)).toCompletableFuture();
            } catch (RuntimeException e) {
                granted = CompletableFuture.failedFuture(e);
            }
            return granted.exceptionally(e -> {
                logger.log(Level.SEVERE, "Delivery of claim " + id + " failed", e);
                // Still in notStarted means nothing can have been given.
                return notStarted.contains(id) ? Outcome.NOT_DELIVERED : Outcome.UNCERTAIN;
            }).thenCompose(outcome -> finish(claim, outcome));
        });
    }

    private CompletableFuture<Outcome> finish(Claim claim, Outcome outcome) {
        UUID id = claim.id();
        return query(db -> {
            if (outcome == Outcome.DELIVERED) {
                db.transition(id, Storage.DELIVERING, Storage.DELIVERED);
            } else if (outcome == Outcome.NOT_DELIVERED) {
                db.transition(id, Storage.DELIVERING, Storage.PENDING);
            } else {
                logger.severe("Claim " + id + " may or may not have been delivered; see /ezcrates stuck");
            }
            notStarted.remove(id);
            active.remove(id);
            changed.accept(claim.player());
            return outcome;
        });
    }

    public CompletableFuture<List<Claim>> pending(UUID player) {
        return query(db -> db.pending(player));
    }

    public CompletableFuture<Map<String, Integer>> keys(UUID player) {
        return query(db -> db.keys(player));
    }

    public CompletableFuture<Void> addKeys(UUID player, String crate, int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be above 0");
        }
        return query(db -> {
            db.addKeys(player, crate, amount);
            changed.accept(player);
            return null;
        });
    }

    public CompletableFuture<List<LogEntry>> log(UUID player, int offset, int limit) {
        return query(db -> db.log(player, offset, limit));
    }

    /** Registers new physical keys and returns their serials. */
    public CompletableFuture<List<UUID>> issueKeys(UUID player, String crate, int amount) {
        return query(db -> db.issueKeys(player, crate, amount));
    }

    /** For keys that could not be handed out. */
    public CompletableFuture<Void> revokeToVirtual(List<UUID> serials, UUID player, String crate) {
        return query(db -> {
            db.revokeToVirtual(serials, player, crate);
            changed.accept(player);
            return null;
        });
    }

    public CompletableFuture<Optional<IssuedKey>> key(UUID serial) {
        return query(db -> Optional.ofNullable(db.key(serial)));
    }

    /** Claims cut off by a crash mid-delivery. Deliveries still running are not listed. */
    public CompletableFuture<List<Claim>> stuck() {
        return query(db -> db.delivering().stream().filter(c -> !active.contains(c.id())).toList());
    }

    /** Admin decision on a stuck claim: queue it again, or close it as delivered. */
    public CompletableFuture<Boolean> settle(UUID id, boolean retry) {
        return query(db -> {
            if (active.contains(id)
                    || !db.transition(id, Storage.DELIVERING, retry ? Storage.PENDING : Storage.DELIVERED)) {
                return false;
            }
            changed.accept(db.claim(id).player());
            return true;
        });
    }

    @Override
    public void close() {
        // Claims whose grant never started go back in the queue.
        database.execute(() -> notStarted.forEach(id -> {
            if (notStarted.remove(id)) {
                try {
                    storage.transition(id, Storage.DELIVERING, Storage.PENDING);
                } catch (Exception e) {
                    logger.log(Level.SEVERE, "Could not requeue claim " + id, e);
                }
            }
        }));
        database.shutdown();
        try {
            if (!database.awaitTermination(30, TimeUnit.SECONDS)) {
                logger.severe("Database work did not finish within 30 seconds");
            }
            storage.close();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Could not close the database", e);
        }
    }
}
