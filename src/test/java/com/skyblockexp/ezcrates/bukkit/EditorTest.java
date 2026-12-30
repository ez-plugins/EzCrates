package com.skyblockexp.ezcrates.bukkit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class EditorTest {
    private ServerMock server;
    private EzCratesPluginTest.TestPlugin plugin;
    private PlayerMock admin;
    private Path file;

    @BeforeEach
    void start() {
        server = MockBukkit.mock();
        plugin = MockBukkit.loadWith(EzCratesPluginTest.TestPlugin.class,
                getClass().getResourceAsStream("/plugin.yml"));
        file = plugin.getDataFolder().toPath().resolve("crates/vote.yml");
        admin = server.addPlayer();
        for (String permission : new String[] {"ezcrates.use", "ezcrates.admin", Editor.COMMANDS}) {
            admin.addAttachment(plugin, permission, true);
        }
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    /** Lets scheduled work, chat events and the database thread finish. */
    private void settle() throws InterruptedException {
        for (int i = 0; i < 40; i++) {
            plugin.service().query(db -> null).join();
            server.getScheduler().waitAsyncEventsFinished();
            server.getScheduler().performTicks(1);
            Thread.sleep(1);
        }
    }

    private Inventory menu() {
        return admin.getOpenInventory().getTopInventory();
    }

    private void click(int slot, ClickType type) throws InterruptedException {
        assertTrue(admin.simulateInventoryClick(admin.getOpenInventory(), type, slot).isCancelled());
        settle();
    }

    private void click(int slot) throws InterruptedException {
        click(slot, ClickType.LEFT);
    }

    /** Clicks an item the admin has in their own inventory. */
    private void clickOwn(ItemStack item) throws InterruptedException {
        admin.getInventory().setItem(9, item);
        // MockBukkit does not resolve slots below the menu, so the event carries the item itself.
        InventoryClickEvent event = new InventoryClickEvent(admin.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, menu().getSize(), ClickType.LEFT, InventoryAction.PICKUP_ALL) {
            @Override
            public ItemStack getCurrentItem() {
                return admin.getInventory().getItem(9);
            }
        };
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        settle();
    }

    private void say(String text) throws InterruptedException {
        admin.chat(text);
        settle();
    }

    private CrateConfig vote() {
        return plugin.crates().get("vote");
    }

    private void command(String line) throws InterruptedException {
        assertTrue(admin.performCommand(line));
        settle();
    }

    @Test
    void aNewCrateCanBeBuiltAndUsedWithoutTouchingFiles() throws Exception {
        command("ezcrates create vote");
        assertFalse(Files.exists(file), "an empty crate is not written");
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 7);
        clickOwn(sword);
        assertEquals(1, vote().crate().rewards().size());
        assertEquals(sword, admin.getInventory().getItem(9), "the admin keeps the item");

        click(46);
        say("250");
        click(47);
        say("say %player% won");
        assertEquals(3, vote().crate().rewards().size());

        click(50);
        assertEquals(1, plugin.service().keys(admin.getUniqueId()).join().get("vote"));

        click(51);
        Block block = server.addSimpleWorld("world").getBlockAt(0, 70, 0);
        block.setType(Material.CHEST);
        server.getPluginManager().callEvent(new PlayerInteractEvent(admin, Action.RIGHT_CLICK_BLOCK, null, block,
                BlockFace.UP, EquipmentSlot.HAND));
        settle();
        assertEquals("vote", plugin.blocks().get(EzCratesPlugin.location(block)));
        assertEquals(1, plugin.service().keys(admin.getUniqueId()).join().get("vote"), "placing opens nothing");
        assertEquals("vote", plugin.service().query(db -> db.blocks()).join().get(EzCratesPlugin.location(block)));
    }

    @Test
    void itemRewardsSurviveSavingAndReloadingExactly() throws Exception {
        command("ezcrates create vote");
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        sword.addUnsafeEnchantment(Enchantment.SHARPNESS, 7);
        clickOwn(sword);
        byte[] stored = Base64.getDecoder().decode(vote().crate().rewards().get(0).data().get(0));
        assertArrayEquals(sword.serializeAsBytes(), stored);
        // Another edit rewrites the whole file, then everything is read again.
        click(48);
        click(10);
        say("<red>Voting");
        assertTrue(plugin.reload().isEmpty());
        stored = Base64.getDecoder().decode(vote().crate().rewards().get(0).data().get(0));
        assertEquals(sword, ItemStack.deserializeBytes(stored));
    }

    @Test
    void weightsNamesAndDeletionAreSavedAtOnce() throws Exception {
        command("ezcrates create vote");
        clickOwn(new ItemStack(Material.DIAMOND));
        clickOwn(new ItemStack(Material.DIAMOND));
        assertEquals("diamond2", vote().crate().rewards().get(1).id());

        click(0);
        click(15);
        assertEquals(11, vote().crate().rewards().get(0).weight());
        click(10);
        assertEquals(1, vote().crate().rewards().get(0).weight());
        click(13);
        say("40");
        assertEquals(40, vote().crate().rewards().get(0).weight());
        click(13);
        say("lots");
        assertEquals(40, vote().crate().rewards().get(0).weight());

        click(35);
        assertEquals(2, vote().crate().rewards().size(), "a plain click does not delete");
        click(35, ClickType.SHIFT_LEFT);
        assertEquals(1, vote().crate().rewards().size());
        click(0);
        click(35, ClickType.SHIFT_LEFT);
        assertEquals(1, vote().crate().rewards().size(), "the last reward stays");
    }

    @Test
    void editingKeepsSettingsTheEditorDoesNotKnow() throws Exception {
        Files.writeString(file, """
                animation:
                  gui: none
                rewards:
                  gems:
                    weight: 5
                    type: item
                    items:
                      - material: EMERALD
                        amount: 2
                """);
        plugin.reload();
        command("ezcrates edit vote");
        click(10);
        clickOwn(new ItemStack(Material.DIAMOND));
        assertEquals(2, vote().crate().rewards().size());
        assertTrue(Files.readString(file).contains("gui: none"));
    }

    @Test
    void aBrokenCrateIsNotOverwritten() throws Exception {
        String broken = "rewards:\n  x:\n    weight: 1\n    type: item\n    items:\n      - material: NOPE\n";
        Files.writeString(file, broken);
        plugin.reload();
        command("ezcrates edit vote");
        assertNull(menu().getItem(10), "no way into the rewards of a broken crate");
        assertNull(menu().getItem(12));
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void commandRewardsNeedTheirOwnPermission() throws Exception {
        admin.addAttachment(plugin, Editor.COMMANDS, false);
        command("ezcrates create vote");
        clickOwn(new ItemStack(Material.DIAMOND));
        click(47);
        say("op someone");
        assertEquals(1, vote().crate().rewards().size());
    }

    @Test
    void losingAdminRightsStopsAnOpenEditor() throws Exception {
        command("ezcrates create vote");
        admin.addAttachment(plugin, "ezcrates.admin", false);
        clickOwn(new ItemStack(Material.DIAMOND));
        assertNull(vote());
    }

    @Test
    void quittingForgetsAPendingQuestion() throws Exception {
        command("ezcrates create vote");
        clickOwn(new ItemStack(Material.DIAMOND));
        click(46);
        admin.disconnect();
        admin.reconnect();
        say("250");
        assertEquals(1, vote().crate().rewards().size());
    }

    private Block crateBlock(String id) {
        Block block = server.addSimpleWorld("world").getBlockAt(0, 70, 0);
        block.setType(Material.CHEST);
        plugin.blocks().put(EzCratesPlugin.location(block), id);
        return block;
    }

    private void rightClick(Block block) throws InterruptedException {
        admin.closeInventory();
        server.getPluginManager().callEvent(new PlayerInteractEvent(admin, Action.RIGHT_CLICK_BLOCK,
                admin.getInventory().getItemInMainHand(), block, BlockFace.UP, EquipmentSlot.HAND));
        settle();
    }

    private boolean editorOpen() {
        return menu() != null && menu().getHolder() instanceof EditorMenu;
    }

    private int keys(String crate) {
        return plugin.service().keys(admin.getUniqueId()).join().getOrDefault(crate, 0);
    }

    private void writeCrate(String id, String yaml) throws Exception {
        Files.writeString(file.resolveSibling(id + ".yml"), yaml);
        plugin.reload();
    }

    private static final String TWO = """
            animation:
              gui: none
            rewards:
              # the common one
              gems:
                weight: 5
                type: item
                items:
                  - material: EMERALD
                    amount: 2
              cmd:
                weight: 1
                type: command
                commands:
                  - say one
            """;

    private void openOn(String value) {
        plugin.getConfig().set("editor.open-on", value);
        plugin.saveConfig();
        assertTrue(plugin.reload().isEmpty());
    }

    @Test
    void rightClickOpensTheHubForAdminsOnly() throws Exception {
        writeCrate("vote", TWO);
        Block block = crateBlock("vote");
        plugin.service().addKeys(admin.getUniqueId(), "vote", 5).join();
        rightClick(block);
        assertTrue(editorOpen());
        assertEquals(5, keys("vote"), "managing spends nothing");

        admin.setSneaking(true);
        rightClick(block);
        assertFalse(editorOpen());
        assertEquals(4, keys("vote"), "sneaking opens the crate");
        admin.setSneaking(false);

        admin.addAttachment(plugin, "ezcrates.admin", false);
        rightClick(block);
        assertFalse(editorOpen());
        assertEquals(3, keys("vote"));
    }

    @Test
    void whatOpensTheHubCanBeChanged() throws Exception {
        writeCrate("vote", TWO);
        Block block = crateBlock("vote");
        plugin.service().addKeys(admin.getUniqueId(), "vote", 5).join();
        openOn("sneak-right-click");
        rightClick(block);
        assertFalse(editorOpen());
        admin.setSneaking(true);
        rightClick(block);
        assertTrue(editorOpen());
        openOn("off");
        rightClick(block);
        assertFalse(editorOpen());
        assertEquals(3, keys("vote"));
    }

    @Test
    void holdingTheCratesKeyOpensItInsteadOfTheHub() throws Exception {
        writeCrate("vote", TWO);
        Block block = crateBlock("vote");
        var serial = plugin.service().issueKeys(admin.getUniqueId(), "vote", 1).join().get(0);
        admin.getInventory().setHeldItemSlot(8); // so the reward does not land in the hand
        admin.getInventory().setItemInMainHand(plugin.keys().create(vote(), serial));
        rightClick(block);
        assertFalse(editorOpen());
        assertTrue(admin.getInventory().getItemInMainHand().getType().isAir(), "the key was used");
    }

    @Test
    void weightStepsStartFromTheFileNotTheOpenScreen() throws Exception {
        writeCrate("vote", TWO);
        command("ezcrates edit vote");
        click(10);
        click(0);
        writeCrate("vote", TWO.replace("weight: 5", "weight: 50"));
        click(15);
        assertEquals(51, vote().crate().rewards().get(0).weight());
    }

    @Test
    void rewardsCanBeReorderedAndDuplicated() throws Exception {
        writeCrate("vote", TWO);
        command("ezcrates edit vote");
        click(10);
        click(0);
        click(25);
        assertEquals("cmd", vote().crate().rewards().get(0).id());
        click(20);
        assertEquals(java.util.List.of("cmd", "gems", "gems2"),
                vote().crate().rewards().stream().map(reward -> reward.id()).toList());
        assertEquals(vote().crate().rewards().get(1).data(), vote().crate().rewards().get(2).data());
        String saved = Files.readString(file);
        assertTrue(saved.contains("# the common one"), saved);
        assertFalse(saved.contains("&id"), "a copy is written out in full");
    }

    @Test
    void aRewardCanHoldSeveralItemsButNeverNone() throws Exception {
        writeCrate("vote", TWO);
        command("ezcrates edit vote");
        click(10);
        click(0);
        click(23);
        clickOwn(new ItemStack(Material.DIAMOND, 4));
        assertEquals(2, vote().crate().rewards().get(0).data().size());
        click(0, ClickType.SHIFT_LEFT);
        click(0, ClickType.SHIFT_LEFT);
        assertEquals(1, vote().crate().rewards().get(0).data().size());
        assertEquals(new ItemStack(Material.DIAMOND, 4), ItemStack.deserializeBytes(
                Base64.getDecoder().decode(vote().crate().rewards().get(0).data().get(0))));
    }

    @Test
    void changingCommandsNeedsTheCommandPermission() throws Exception {
        writeCrate("vote", TWO);
        command("ezcrates edit vote");
        click(10);
        click(1);
        click(23);
        click(49);
        say("/say two");
        click(0);
        say("say first");
        assertEquals(java.util.List.of("say first", "say two"), vote().crate().rewards().get(1).data());

        admin.addAttachment(plugin, Editor.COMMANDS, false);
        click(49);
        click(0, ClickType.SHIFT_LEFT);
        assertEquals(2, vote().crate().rewards().get(1).data().size());
        click(45);
        click(20);
        assertEquals(2, vote().crate().rewards().size(), "no copy of a command reward");
        command("ezcrates edit vote");
        click(16);
        click(11);
        say("copy");
        assertFalse(plugin.crates().containsKey("copy"), "no copy of a crate with commands");
    }

    @Test
    void appearanceSettingsAreSavedAndCanGoBackToTheDefault() throws Exception {
        writeCrate("vote", "rewards:\n  gem:\n    weight: 1\n    type: money\n    amount: 1\n");
        command("ezcrates edit vote");
        click(12);
        click(20);
        assertTrue(Files.readString(file).contains("gui: roulette"));
        click(24);
        assertEquals(110, vote().animation().duration());
        click(24, ClickType.SHIFT_LEFT);
        click(22);
        click(1);
        assertTrue(vote().animation().particles().isEmpty());
        click(29);
        click(29);
        assertFalse(vote().hologram().enabled());
        click(31);
        assertEquals(1.4, vote().hologram().height());
        click(33);
        click(49);
        say("<red>Extra");
        assertEquals(4, vote().hologram().lines().size(), "added to the default lines");
        click(0, ClickType.SHIFT_LEFT);
        assertEquals(3, vote().hologram().lines().size());
        click(53, ClickType.SHIFT_LEFT);
        assertFalse(Files.readString(file).contains("lines"));
    }

    @Test
    void theHubRemovesOrChangesACrateBlock() throws Exception {
        writeCrate("vote", TWO);
        writeCrate("other", TWO);
        Block block = crateBlock("vote");
        var at = EzCratesPlugin.location(block);
        rightClick(block);
        click(14);
        click(11);
        click(1); // after the example crate
        assertEquals("other", plugin.blocks().get(at));
        click(14);
        click(15);
        assertEquals("other", plugin.blocks().get(at), "a plain click does not remove");
        click(15, ClickType.SHIFT_LEFT);
        assertNull(plugin.blocks().get(at));
    }

    @Test
    void duplicatingAndDeletingCratesKeepsFilesAndKeys() throws Exception {
        writeCrate("vote", TWO);
        Block block = crateBlock("vote");
        plugin.service().addKeys(admin.getUniqueId(), "vote", 2).join();
        command("ezcrates edit vote");
        click(16);
        click(11);
        say("copy");
        assertEquals(2, plugin.crates().get("copy").crate().rewards().size());
        command("ezcrates edit vote");
        click(16);
        click(11);
        say("copy");
        assertEquals(3, plugin.crates().size(), "an existing crate is not replaced");

        click(15);
        click(15);
        assertTrue(Files.exists(file), "a plain click does not delete");
        click(15, ClickType.SHIFT_LEFT);
        assertFalse(Files.exists(file));
        assertNull(vote());
        try (var trash = Files.list(file.resolveSibling(".trash"))) {
            assertEquals(1, trash.count());
        }
        assertEquals(2, keys("vote"));

        // The block left behind still opens a hub, from which it can be removed.
        rightClick(block);
        assertTrue(editorOpen());
        assertNull(menu().getItem(10));
        click(14);
        click(15, ClickType.SHIFT_LEFT);
        assertNull(plugin.blocks().get(EzCratesPlugin.location(block)));
    }

    @Test
    void theCrateListHasPages() throws Exception {
        for (int i = 10; i < 60; i++) {
            writeCrate("c" + i, TWO);
        }
        command("ezcrates edit");
        click(53);
        assertEquals(Material.CHEST, menu().getItem(5).getType(), "50 crates and the example one");
        assertNull(menu().getItem(6));
    }
}
