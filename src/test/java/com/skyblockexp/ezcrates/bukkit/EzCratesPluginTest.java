package com.skyblockexp.ezcrates.bukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezcrates.bukkit.animation.GuiStyle;
import com.skyblockexp.ezcrates.core.animation.ParticlePreset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.text.Component;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class EzCratesPluginTest {
    /** MockBukkit cannot write player files, so saving is only counted. */
    public static class TestPlugin extends EzCratesPlugin {
        int saves;
        double paid;
        String paidCurrency;
        /** Currencies the fake economy knows besides its default. */
        java.util.Set<String> currencies = new java.util.HashSet<>(java.util.Set.of("gem"));

        @Override
        Money createMoney() {
            return new Money() {
                @Override
                public boolean available(String currency) {
                    return currency == null || currencies.contains(currency);
                }

                @Override
                public boolean deposit(org.bukkit.OfflinePlayer to, double amount, String currency) {
                    paidCurrency = currency;
                    paid += amount;
                    return true;
                }
            };
        }

        @Override
        void save(org.bukkit.entity.Player player) {
            saves++;
        }
    }

    private static final String CRATE = """
            rewards:
              diamonds:
                weight: 1
                type: item
                items:
                  - material: DIAMOND
                    amount: 3
            """;

    private ServerMock server;
    private TestPlugin plugin;
    private PlayerMock player;
    private Block block;

    @BeforeEach
    void start() throws Exception {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(TestPlugin.class, getClass().getResourceAsStream("/plugin.yml"));
        Path crates = plugin.getDataFolder().toPath().resolve("crates");
        Files.writeString(crates.resolve("test.yml"), CRATE);
        // Most tests are about delivery, so they run without animations; the ones below turn them on.
        animation("none", "none");
        assertEquals(java.util.List.of(), plugin.reload().stream().filter(p -> p.startsWith("test")).toList());
        player = server.addPlayer();
        player.addAttachment(plugin, "ezcrates.use", true); // loadWith does not register plugin.yml defaults
        player.getInventory().setHeldItemSlot(8); // so rewards never land under the next key a test holds
        block = server.addSimpleWorld("world").getBlockAt(0, 70, 0);
        block.setType(Material.CHEST);
        plugin.blocks().put(EzCratesPlugin.location(block), "test");
    }

    private void animation(String gui, String particles) {
        plugin.getConfig().set("animation.gui", gui);
        plugin.getConfig().set("animation.particles", particles);
        plugin.saveConfig();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    private void click() {
        server.getPluginManager().callEvent(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND));
    }

    private int count(Material material) {
        return Arrays.stream(player.getInventory().getStorageContents()).filter(Objects::nonNull)
                .filter(item -> item.getType() == material).mapToInt(ItemStack::getAmount).sum();
    }

    private int pending() {
        return plugin.service().pending(player.getUniqueId()).join().size();
    }

    /** Lets the database thread and the server ticks take turns. */
    private void settle(BooleanSupplier done) throws InterruptedException {
        for (int i = 0; i < 500; i++) {
            plugin.service().query(db -> null).join();
            server.getScheduler().performTicks(1);
            if (done.getAsBoolean()) {
                break;
            }
            Thread.sleep(2);
        }
        for (int i = 0; i < 20; i++) {
            plugin.service().query(db -> null).join();
            server.getScheduler().performTicks(1);
        }
        assertTrue(done.getAsBoolean(), "timed out");
    }

    private void virtualKeys(int amount) {
        plugin.service().addKeys(player.getUniqueId(), "test", amount).join();
    }

    private int virtualKeys() {
        return plugin.service().keys(player.getUniqueId()).join().getOrDefault("test", 0);
    }

    @Test
    void spamClickingWithOneVirtualKeyGivesOneReward() throws Exception {
        virtualKeys(1);
        for (int i = 0; i < 20; i++) {
            click();
        }
        settle(() -> count(Material.DIAMOND) == 3);
        for (int i = 0; i < 20; i++) {
            click();
        }
        settle(() -> true);
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(0, virtualKeys());
        assertEquals(0, pending());
    }

    @Test
    void spamClickingWithPhysicalKeysSpendsOnePerOpening() throws Exception {
        ItemStack second = issuedKey();
        player.getInventory().setItemInMainHand(issuedKey());
        player.getInventory().setItem(20, second);
        for (int i = 0; i < 10; i++) {
            click();
        }
        settle(() -> count(Material.DIAMOND) == 3);
        assertEquals(2, plugin.saves, "after spending the key and after giving the reward");
        assertEquals(1, count(Material.TRIPWIRE_HOOK));
        player.getInventory().setItemInMainHand(second);
        player.getInventory().setItem(20, null);
        click();
        settle(() -> count(Material.DIAMOND) == 6);
        assertEquals(0, count(Material.TRIPWIRE_HOOK));
        assertEquals(0, pending());
    }

    @Test
    void anItemThatOnlyLooksLikeAKeyOpensNothing() throws Exception {
        ItemStack fake = new ItemStack(Material.TRIPWIRE_HOOK);
        fake.editMeta(meta -> meta.displayName(plugin.crates().get("test").keyName()));
        player.getInventory().setItemInMainHand(fake);
        click();
        settle(() -> true);
        assertEquals(0, count(Material.DIAMOND));
        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    void aFullInventoryKeepsTheRewardUntilThereIsRoom() throws Exception {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        virtualKeys(1);
        click();
        settle(() -> pending() == 1);
        assertEquals(0, count(Material.DIAMOND));
        player.getInventory().setItem(5, null);
        plugin.claimAll(player);
        settle(() -> count(Material.DIAMOND) == 3);
        plugin.claimAll(player);
        settle(() -> true);
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(0, pending());
    }

    @Test
    void aDisconnectRightAfterClickingKeepsTheRewardForLater() throws Exception {
        virtualKeys(1);
        click();
        player.disconnect();
        settle(() -> pending() == 1);
        assertEquals(0, count(Material.DIAMOND));
        player.reconnect();
        plugin.claimAll(player);
        settle(() -> count(Material.DIAMOND) == 3);
        assertEquals(0, pending());
    }

    @Test
    void aPluginRestartKeepsBlocksKeysAndRewards() throws Exception {
        virtualKeys(2);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        click();
        settle(() -> pending() == 1);
        var at = EzCratesPlugin.location(block);
        plugin.service().query(db -> {
            db.setBlock(at, "test");
            return null;
        }).join();
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
        assertEquals("test", plugin.blocks().get(at));
        assertEquals(1, virtualKeys());
        assertEquals(1, pending());
    }

    @Test
    void aBrokenCrateKeepsTheKey() throws Exception {
        virtualKeys(1);
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"),
                CRATE.replace("DIAMOND", "NOT_AN_ITEM"));
        plugin.reload();
        assertNull(plugin.crates().get("test"));
        click();
        settle(() -> true);
        assertEquals(1, virtualKeys());
    }

    private void useReward(String reward) throws Exception {
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"),
                "rewards:\n  one:\n    weight: 1\n" + reward);
        plugin.reload();
    }

    @Test
    void moneyIsPaidOnce() throws Exception {
        useReward("    type: money\n    amount: 250\n");
        virtualKeys(1);
        click();
        click();
        settle(() -> plugin.paid > 0);
        plugin.claimAll(player);
        settle(() -> true);
        assertEquals(250.0, plugin.paid);
        assertEquals(0, pending());
    }

    @Test
    void anUnknownCommandKeepsTheRewardQueued() throws Exception {
        useReward("    type: command\n    commands: ['no-such-command %player%']\n");
        virtualKeys(1);
        click();
        settle(() -> pending() == 1);
        assertTrue(plugin.service().stuck().join().isEmpty());
    }

    private void animated(String gui, String particles) {
        animation(gui, particles);
        assertEquals(java.util.List.of(), plugin.reload().stream().filter(p -> !p.startsWith("example")).toList());
    }

    private Inventory menu() {
        return player.getOpenInventory().getTopInventory();
    }

    private boolean menuOpen() {
        return menu() != null && menu().getSize() == 27;
    }

    @ParameterizedTest
    @EnumSource(value = GuiStyle.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void theMenuRevealsTheWonRewardAndThenDeliversIt(GuiStyle style) throws Exception {
        animated(style.name(), "helix");
        virtualKeys(2);
        click();
        settle(this::menuOpen);
        click();
        assertEquals(1, virtualKeys(), "clicks during the animation open nothing");
        assertEquals(1, pending(), "nothing is delivered while the menu spins");
        server.getScheduler().performTicks(100);
        assertEquals(Material.DIAMOND, menu().getItem(13).getType());
        settle(() -> count(Material.DIAMOND) == 3);
        assertEquals(0, pending());
    }

    @Test
    void closingTheMenuEarlyDeliversOnce() throws Exception {
        animated("roulette", "nova");
        virtualKeys(1);
        click();
        settle(this::menuOpen);
        player.closeInventory();
        settle(() -> count(Material.DIAMOND) == 3);
        server.getScheduler().performTicks(200);
        plugin.claimAll(player);
        settle(() -> true);
        assertEquals(3, count(Material.DIAMOND));
    }

    @Test
    void leavingDuringTheMenuKeepsTheRewardQueued() throws Exception {
        animated("reels", "none");
        virtualKeys(1);
        click();
        settle(this::menuOpen);
        player.disconnect();
        server.getScheduler().performTicks(200);
        assertEquals(1, pending());
        player.reconnect();
        plugin.claimAll(player);
        settle(() -> count(Material.DIAMOND) == 3);
        assertEquals(0, pending());
    }

    @Test
    void stoppingThePluginClosesTheMenuAndKeepsTheReward() throws Exception {
        animated("shuffle", "star");
        virtualKeys(1);
        click();
        settle(this::menuOpen);
        server.getPluginManager().disablePlugin(plugin);
        assertFalse(menuOpen());
        assertEquals(0, count(Material.DIAMOND));
        server.getPluginManager().enablePlugin(plugin);
        assertEquals(1, pending());
    }

    @Test
    void nothingCanBeTakenFromTheMenu() throws Exception {
        animated("roulette", "none");
        virtualKeys(1);
        click();
        settle(this::menuOpen);
        InventoryClickEvent take = player.simulateInventoryClick(13);
        assertTrue(take.isCancelled());
    }

    @ParameterizedTest
    @EnumSource(ParticlePreset.class)
    void everyPresetPlaysAroundTheChest(ParticlePreset preset) {
        plugin.animations().playAround(block, java.util.List.of(preset));
        server.getScheduler().performTicks(preset.duration() + 5L);
    }

    @Test
    void aBadAnimationNameIsReported() throws Exception {
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"),
                CRATE + "animation:\n  particles: sparkles\n");
        assertTrue(plugin.reload().stream().anyMatch(p -> p.contains("unknown preset 'sparkles'")));
    }

    @ParameterizedTest
    @EnumSource(value = GuiStyle.class, mode = EnumSource.Mode.EXCLUDE, names = "NONE")
    void clickingEveryTickThroughTheAnimationSpendsOnePhysicalKey(GuiStyle style) throws Exception {
        animated(style.name(), "none");
        player.getInventory().setItemInMainHand(issuedKey());
        for (int slot = 20; slot < 24; slot++) {
            player.getInventory().setItem(slot, issuedKey());
        }
        click();
        settle(this::menuOpen);
        for (int tick = 0; tick < 100; tick++) {
            click();
            plugin.claimAll(player);
            server.getScheduler().performTicks(1);
        }
        settle(() -> count(Material.DIAMOND) == 3);
        assertEquals(4, count(Material.TRIPWIRE_HOOK));
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(0, pending());
    }

    @Test
    void closingAndReopeningRepeatedlyGivesOneRewardPerKey() throws Exception {
        animated("roulette", "none");
        virtualKeys(5);
        for (int opening = 1; opening <= 5; opening++) {
            int expected = opening * 3;
            click();
            settle(this::menuOpen);
            click();
            player.closeInventory();
            settle(() -> count(Material.DIAMOND) == expected);
        }
        click();
        settle(() -> true);
        assertEquals(15, count(Material.DIAMOND));
        assertEquals(0, virtualKeys());
        assertEquals(0, pending());
    }

    private void leftClick() {
        server.getPluginManager().callEvent(new PlayerInteractEvent(player, Action.LEFT_CLICK_BLOCK,
                player.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND));
    }

    private static String text(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private String chance(int slot) {
        var lore = menu().getItem(slot).lore();
        return text(lore.get(lore.size() - 1));
    }

    private void useRewards(int count) throws Exception {
        StringBuilder yaml = new StringBuilder("rewards:\n");
        for (int i = 0; i < count; i++) {
            yaml.append("  r").append(i).append(":\n    weight: ").append(i == 0 ? 3 : 1)
                    .append("\n    type: item\n    items:\n      - material: DIAMOND\n");
        }
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"), yaml.toString());
        plugin.reload();
    }

    @Test
    void leftClickShowsTheOddsAndCostsNothing() throws Exception {
        useRewards(2);
        virtualKeys(1);
        leftClick();
        assertEquals("Chance: 75%", chance(0));
        assertEquals("Chance: 25%", chance(1));
        assertEquals(1, virtualKeys());
        assertEquals(0, pending());
        for (ClickType click : ClickType.values()) {
            assertTrue(player.simulateInventoryClick(player.getOpenInventory(), click, 0).isCancelled(),
                    click.name());
        }
        settle(() -> true);
        assertEquals(0, count(Material.DIAMOND));
    }

    @Test
    void aLargeCrateIsPaged() throws Exception {
        useRewards(50);
        leftClick();
        assertEquals("Chance: 5.77%", chance(0));
        player.simulateInventoryClick(PreviewMenu.NEXT);
        settle(() -> menu().getItem(PreviewMenu.PREVIOUS) != null);
        assertEquals("Chance: 1.92%", chance(4));
        assertNull(menu().getItem(5));
        player.simulateInventoryClick(PreviewMenu.PREVIOUS);
        settle(() -> menu().getItem(PreviewMenu.NEXT) != null);
    }

    @Test
    void stoppingThePluginClosesThePreview() throws Exception {
        leftClick();
        assertTrue(menu().getHolder() instanceof PreviewMenu);
        server.getPluginManager().disablePlugin(plugin);
        assertFalse(menu() != null && menu().getHolder() instanceof PreviewMenu);
    }

    private static final String MONEY = "    type: money\n    amount: 250\n";

    private void currency(String currency) throws Exception {
        plugin.getConfig().set("economy.currency", currency);
        plugin.saveConfig();
        useReward(MONEY);
    }

    @Test
    void moneyIsPaidInTheDefaultCurrencyUnlessOneIsSet() throws Exception {
        currency("");
        virtualKeys(1);
        click();
        settle(() -> plugin.paid == 250);
        assertNull(plugin.paidCurrency);
    }

    @Test
    void moneyIsPaidInTheConfiguredCurrency() throws Exception {
        currency("gem");
        virtualKeys(1);
        click();
        settle(() -> plugin.paid == 250);
        assertEquals("gem", plugin.paidCurrency);
    }

    @Test
    void anUnknownCurrencyKeepsTheKey() throws Exception {
        currency("ruby");
        virtualKeys(1);
        click();
        settle(() -> true);
        assertEquals(1, virtualKeys());
        assertEquals(0, pending());
        assertTrue(plugin.reload().stream().anyMatch(p -> p.contains("currency 'ruby' is not available")));
    }

    @Test
    void aQueuedRewardKeepsItsCurrency() throws Exception {
        currency("gem");
        virtualKeys(1);
        click();
        player.disconnect();
        settle(() -> pending() == 1);
        currency("");
        player.reconnect();
        plugin.currencies.clear();
        plugin.claimAll(player);
        settle(() -> true);
        assertEquals(0.0, plugin.paid, "never paid in another currency");
        assertEquals(1, pending());
        plugin.currencies.add("gem");
        plugin.claimAll(player);
        settle(() -> plugin.paid == 250);
        assertEquals("gem", plugin.paidCurrency);
    }

    private String placeholder(String params) {
        return Placeholders.value(plugin.stats(), plugin.crates(), player, params);
    }

    @Test
    void placeholdersFollowKeysAndWaitingRewards() throws Exception {
        settle(() -> "0".equals(placeholder("keys")));
        virtualKeys(2);
        settle(() -> "2".equals(placeholder("keys_test")));
        assertEquals("0", placeholder("keys_other"));
        assertNull(placeholder("nonsense"));
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        click();
        settle(() -> "1".equals(placeholder("pending")) && "1".equals(placeholder("keys")));
        player.getInventory().clear();
        plugin.claimAll(player);
        settle(() -> "0".equals(placeholder("pending")));
        player.disconnect();
        assertEquals("", placeholder("keys"));
    }

    @Test
    void theLogCommandShowsOpenings() throws Exception {
        virtualKeys(1);
        click();
        settle(() -> count(Material.DIAMOND) == 3);
        // Granted after the click: an admin's right-click opens the editor instead of the crate.
        player.addAttachment(plugin, "ezcrates.admin", true);
        while (player.nextMessage() != null) {
            continue;
        }
        player.performCommand("ezcrates log " + player.getName());
        settle(() -> true);
        assertTrue(player.nextMessage().contains("page 1"));
        String line = player.nextMessage();
        assertTrue(line.contains("test: diamonds") && line.contains("[given]"), line);
    }

    /** A registered key item, as /ezcrates give would make it. */
    private ItemStack issuedKey() {
        var serial = plugin.service().issueKeys(player.getUniqueId(), "test", 1).join().get(0);
        return plugin.keys().create(plugin.crates().get("test"), serial);
    }

    private PlayerMock staff() {
        PlayerMock staff = server.addPlayer();
        staff.addAttachment(plugin, DupeAlerts.PERMISSION, true);
        return staff;
    }

    private static String messages(PlayerMock to) {
        StringBuilder all = new StringBuilder();
        for (String line = to.nextMessage(); line != null; line = to.nextMessage()) {
            all.append(line).append('\n');
        }
        return all.toString();
    }

    private void useKey(ItemStack key) throws InterruptedException {
        player.getInventory().setItemInMainHand(key);
        click();
        settle(() -> true);
    }

    @Test
    void aCopiedKeyOpensOnceAndStaffAreTold() throws Exception {
        PlayerMock staff = staff();
        PlayerMock other = server.addPlayer();
        ItemStack key = issuedKey();
        ItemStack copy = key.clone();
        useKey(key);
        assertEquals(3, count(Material.DIAMOND));
        assertEquals("", messages(staff));

        useKey(copy);
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(copy, player.getInventory().getItemInMainHand(), "the refused key is left in place");
        String alert = messages(staff);
        assertTrue(alert.contains("already used by " + player.getName()), alert);
        assertEquals("", messages(other), "only staff are told");

        click();
        settle(() -> true);
        assertEquals("", messages(staff), "repeat clicks do not flood staff");
        assertEquals(0, pending());
    }

    @Test
    void stackedCopiesOpenOnceAndAreReportedAtOnce() throws Exception {
        PlayerMock staff = staff();
        ItemStack copies = issuedKey();
        copies.setAmount(5);
        useKey(copies);
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(4, count(Material.TRIPWIRE_HOOK));
        assertTrue(messages(staff).contains("5 copies of one key"));
        click();
        settle(() -> true);
        assertTrue(messages(staff).contains("already used"), "the copies notice must not hide the refusal");
        assertEquals(3, count(Material.DIAMOND));
        assertEquals(4, count(Material.TRIPWIRE_HOOK));
    }

    @Test
    void aUsedKeyStaysUsedAfterARestart() throws Exception {
        ItemStack key = issuedKey();
        ItemStack copy = key.clone();
        useKey(key);
        server.getPluginManager().disablePlugin(plugin);
        server.getPluginManager().enablePlugin(plugin);
        plugin.blocks().put(EzCratesPlugin.location(block), "test");
        useKey(copy);
        assertEquals(3, count(Material.DIAMOND));
    }

    @Test
    void forgedAndUnmarkedKeysAreRefused() throws Exception {
        PlayerMock staff = staff();
        useKey(plugin.keys().create(plugin.crates().get("test"), java.util.UUID.randomUUID()));
        assertTrue(messages(staff).contains("never issued"));
        ItemStack unmarked = issuedKey();
        unmarked.editMeta(meta -> meta.getPersistentDataContainer()
                .remove(new org.bukkit.NamespacedKey(plugin, "serial")));
        useKey(unmarked);
        assertTrue(messages(staff).contains("without a serial"));
        assertEquals(0, count(Material.DIAMOND));
        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    void copiesAreNoticedWhenAPlayerJoins() throws Exception {
        PlayerMock staff = staff();
        ItemStack key = issuedKey();
        player.getInventory().setItem(3, key);
        player.getEnderChest().setItem(0, key.clone());
        player.disconnect();
        player.reconnect();
        settle(() -> true);
        assertTrue(messages(staff).contains("2 copies of one key"));
    }

    @Test
    void givenPhysicalKeysAreUniqueAndOverflowBecomesVirtual() throws Exception {
        player.addAttachment(plugin, "ezcrates.admin", true);
        for (int slot = 2; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        // Unlike a server, MockBukkit's addItem also fills the armour and off-hand slots.
        for (int slot = 36; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.DIRT, 64));
        }
        player.performCommand("ezcrates give " + player.getName() + " test 5 physical");
        settle(() -> virtualKeys() == 3);
        ItemStack first = player.getInventory().getItem(0);
        ItemStack second = player.getInventory().getItem(1);
        assertFalse(plugin.keys().serialOf(first).equals(plugin.keys().serialOf(second)));
        assertTrue(plugin.service().key(plugin.keys().serialOf(first)).join().isPresent());
    }

    private java.util.List<org.bukkit.entity.TextDisplay> displays() {
        // Displays look their world up by name, and the mock server already had a "world" of its own.
        return java.util.List.copyOf(server.getWorld("world").getEntitiesByClass(org.bukkit.entity.TextDisplay.class));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void aCrateBlockGetsOneDisplayAndLosesItWhenRemoved() throws Exception {
        server.getWorld("world").getChunkAt(0, 0).load();
        settle(() -> displays().size() == 1);
        server.getScheduler().performTicks(100);
        assertEquals(1, displays().size());
        assertFalse(displays().get(0).isPersistent());
        assertTrue(plain(displays().get(0).text()).contains("1 rewards to win"));
        plugin.blocks().clear();
        settle(() -> displays().isEmpty());
    }

    @Test
    void aCrateCanTurnItsDisplayOff() throws Exception {
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"),
                CRATE + "hologram:\n  enabled: false\n");
        plugin.reload();
        server.getScheduler().performTicks(100);
        assertTrue(displays().isEmpty());
    }

    @Test
    void displayPlaceholdersAreInsertedAsPlainText() throws Exception {
        Files.writeString(plugin.getDataFolder().toPath().resolve("crates/test.yml"),
                CRATE + "hologram:\n  lines: ['<crate>: %a% %b%']\n");
        plugin.reload();
        Holograms holograms = new Holograms(plugin, (viewer, text) -> text.equals("%a%") ? "\u00a7cred" : "<bold>");
        assertEquals("test: red <bold>", plain(holograms.text(plugin.crates().get("test"), player)));
    }

    @Test
    void placeholdersDescribeCratesAndCountOpenings() throws Exception {
        assertEquals("1", placeholder("rewards_test"));
        assertNull(placeholder("rewards_other"));
        settle(() -> "0".equals(placeholder("opened")));
        virtualKeys(1);
        click();
        settle(() -> "1".equals(placeholder("opened_test")) && "1".equals(placeholder("opened")));
    }
}
