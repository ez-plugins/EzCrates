package com.skyblockexp.ezcrates.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrateServiceTest {
    private static final Crate CRATE = new Crate("vote",
            List.of(new Reward("diamond", 1, Reward.Type.ITEM, List.of("a", "b"))));

    @TempDir
    Path folder;
    private CrateService service;
    private final UUID player = UUID.randomUUID();
    private final List<Claim> given = new ArrayList<>();

    /** Gives at once. */
    private final Granter online = (claim, begin) -> {
        if (!begin.getAsBoolean()) {
            return CompletableFuture.completedFuture(Outcome.NOT_DELIVERED);
        }
        given.add(claim);
        return CompletableFuture.completedFuture(Outcome.DELIVERED);
    };

    /** A grant that has been asked for but has not run yet. */
    private static final class Held implements Granter {
        final CompletableFuture<Outcome> result = new CompletableFuture<>();
        final CompletableFuture<BooleanSupplier> asked = new CompletableFuture<>();

        @Override
        public CompletionStage<Outcome> grant(Claim claim, BooleanSupplier begin) {
            asked.complete(begin);
            return result;
        }
    }

    @BeforeEach
    void start() throws Exception {
        Storage storage = new Storage("jdbc:sqlite:" + folder.resolve("data.db"), null, null);
        service = new CrateService(storage, new Random(1), Logger.getAnonymousLogger());
    }

    @AfterEach
    void stop() {
        service.close();
    }

    private void restart() throws Exception {
        service.close();
        start();
    }

    private Claim openWithKey() {
        service.addKeys(player, "vote", 1).join();
        return service.open(player, CRATE, true).join().orElseThrow();
    }

    @Test
    void oneKeyGivesOneOpeningHoweverOftenItIsAskedFor() {
        service.addKeys(player, "vote", 1).join();
        List<CompletableFuture<Optional<Claim>>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            attempts.add(service.open(player, CRATE, true));
        }
        assertEquals(1, attempts.stream().filter(a -> a.join().isPresent()).count());
        assertEquals(1, service.pending(player).join().size());
        assertTrue(service.keys(player).join().isEmpty());
    }

    @Test
    void aClaimIsGivenOnceHoweverOftenItIsAskedFor() {
        Claim claim = openWithKey();
        List<CompletableFuture<Outcome>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            attempts.add(service.deliver(claim, online));
        }
        attempts.forEach(CompletableFuture::join);
        assertEquals(1, given.size());
    }

    @Test
    void keysAndRewardsSurviveARestart() throws Exception {
        service.addKeys(player, "vote", 3).join();
        Claim claim = service.open(player, CRATE, true).join().orElseThrow();
        restart();
        assertEquals(2, service.keys(player).join().get("vote"));
        assertEquals(List.of(claim), service.pending(player).join());
        assertEquals(Outcome.DELIVERED, service.deliver(claim, online).join());
        restart();
        assertTrue(service.pending(player).join().isEmpty());
        service.deliver(claim, online).join();
        assertEquals(1, given.size());
    }

    @Test
    void aDisconnectBeforeTheGrantKeepsTheRewardQueued() {
        Claim claim = openWithKey();
        Granter gone = (c, begin) -> CompletableFuture.completedFuture(Outcome.NOT_DELIVERED);
        assertEquals(Outcome.NOT_DELIVERED, service.deliver(claim, gone).join());
        assertEquals(List.of(claim), service.pending(player).join());
    }

    @Test
    void shutdownBeforeTheGrantStartsRequeuesAndBlocksTheLateGrant() throws Exception {
        Claim claim = openWithKey();
        Held held = new Held();
        service.deliver(claim, held);
        BooleanSupplier begin = held.asked.join();
        restart();
        assertEquals(List.of(claim), service.pending(player).join());
        assertFalse(begin.getAsBoolean());
    }

    @Test
    void aCrashMidGrantIsNeverRepeatedWithoutAnAdmin() throws Exception {
        Claim claim = openWithKey();
        Held held = new Held();
        service.deliver(claim, held);
        assertTrue(held.asked.join().getAsBoolean());
        assertTrue(service.stuck().join().isEmpty(), "a running delivery is not stuck");
        assertFalse(service.settle(claim.id(), true).join());
        restart();
        assertTrue(service.pending(player).join().isEmpty());
        assertEquals(List.of(claim), service.stuck().join());
        assertTrue(service.settle(claim.id(), true).join());
        assertEquals(List.of(claim), service.pending(player).join());
    }

    @Test
    void shownOddsMatchThePicker() {
        Crate crate = new Crate("odds", List.of(new Reward("common", 3, Reward.Type.MONEY, List.of("1")),
                new Reward("rare", 1, Reward.Type.MONEY, List.of("2"))));
        Random random = new Random(7);
        int rare = 0;
        for (int i = 0; i < 100_000; i++) {
            rare += crate.pick(random).id().equals("rare") ? 1 : 0;
        }
        assertEquals(crate.chance(crate.rewards().get(1)), rare / 100_000.0, 0.01);
    }

    @Test
    void theLogListsOpeningsNewestFirstWithTheirState() throws Exception {
        Claim first = openWithKey();
        service.deliver(first, online).join();
        Thread.sleep(5);
        Claim second = openWithKey();
        restart();
        List<LogEntry> log = service.log(null, 0, 10).join();
        assertEquals(List.of(second, first), log.stream().map(LogEntry::claim).toList());
        assertEquals(List.of(Storage.PENDING, Storage.DELIVERED), log.stream().map(LogEntry::state).toList());
        assertEquals(List.of(first), service.log(player, 1, 1).join().stream().map(LogEntry::claim).toList());
        assertTrue(service.log(UUID.randomUUID(), 0, 10).join().isEmpty());
    }

    @Test
    void everyChangeIsReported() {
        List<UUID> changes = new ArrayList<>();
        service.onChange(changes::add);
        Claim claim = openWithKey();
        service.deliver(claim, online).join();
        assertEquals(List.of(player, player, player), changes);
    }

    @Test
    void aSerialOpensOnceAndOnlyItsOwnCrate() throws Exception {
        UUID serial = service.issueKeys(player, "vote", 1).join().get(0);
        Crate other = new Crate("other", CRATE.rewards());
        assertTrue(service.openWithKey(player, other, serial).join().isEmpty());
        List<CompletableFuture<Optional<Claim>>> attempts = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            attempts.add(service.openWithKey(UUID.randomUUID(), CRATE, serial));
        }
        assertEquals(1, attempts.stream().filter(a -> a.join().isPresent()).count());
        restart();
        assertTrue(service.openWithKey(player, CRATE, serial).join().isEmpty());
    }

    @Test
    void revokedKeysBecomeVirtualAndStopWorking() {
        List<UUID> serials = service.issueKeys(player, "vote", 2).join();
        service.revokeToVirtual(serials, player, "vote").join();
        service.revokeToVirtual(serials, player, "vote").join();
        assertEquals(2, service.keys(player).join().get("vote"));
        assertTrue(service.openWithKey(player, CRATE, serials.get(0)).join().isEmpty());
    }
}
