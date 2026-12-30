package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Claim;
import com.skyblockexp.ezcrates.core.Granter;
import com.skyblockexp.ezcrates.core.Outcome;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/** Gives rewards on the thread that owns the player. */
final class BukkitGranter implements Granter {
    private final Plugin plugin;
    private final Money money;

    private final Consumer<Player> save;

    BukkitGranter(Plugin plugin, Money money, Consumer<Player> save) {
        this.save = save;
        this.plugin = plugin;
        this.money = money;
    }

    @Override
    public CompletionStage<Outcome> grant(Claim claim, BooleanSupplier begin) {
        CompletableFuture<Outcome> result = new CompletableFuture<>();
        Player player = Bukkit.getPlayer(claim.player());
        Runnable gone = () -> result.complete(Outcome.NOT_DELIVERED);
        if (player == null || player.getScheduler().run(plugin, task -> give(player, claim, begin, result), gone) == null) {
            gone.run();
        }
        return result;
    }

    private void give(Player player, Claim claim, BooleanSupplier begin, CompletableFuture<Outcome> result) {
        // A dead or departing player's inventory is not a safe place for anything.
        if (!player.isOnline() || player.isDead()) {
            result.complete(Outcome.NOT_DELIVERED);
            return;
        }
        switch (claim.type()) {
            case ITEM -> run(claim, begin, result, () -> {
                List<ItemStack> items = claim.data().stream()
                        .map(data -> ItemStack.deserializeBytes(Base64.getDecoder().decode(data)))
                        .toList();
                if (!Inventories.fits(player.getInventory(), items)) {
                    return null;
                }
                return () -> {
                    items.forEach(item -> player.getInventory().addItem(item));
                    save.accept(player);
                    return Outcome.DELIVERED;
                };
            });
            case MONEY -> run(claim, begin, result, () -> {
                double amount = Double.parseDouble(claim.data().get(0));
                String currency = CrateConfig.currency(claim.data());
                if (!money.available(currency)) {
                    return null;
                }
                return () -> money.deposit(player, amount, currency) ? Outcome.DELIVERED : Outcome.NOT_DELIVERED;
            });
            case COMMAND -> {
                Runnable dispatch = () -> run(claim, begin, result, () -> () -> commands(player.getName(), claim));
                if (Bukkit.isGlobalTickThread()) {
                    dispatch.run();
                } else {
                    Bukkit.getGlobalRegionScheduler().execute(plugin, dispatch);
                }
            }
        }
    }

    private interface Step {
        Outcome give();
    }

    private interface Preparation {
        /** Returns null if the reward cannot be given now. Must not give anything itself. */
        Step prepare();
    }

    private void run(Claim claim, BooleanSupplier begin, CompletableFuture<Outcome> result, Preparation preparation) {
        Step step;
        try {
            step = preparation.prepare();
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Claim " + claim.id() + " cannot be prepared", e);
            step = null;
        }
        if (step == null || !begin.getAsBoolean()) {
            result.complete(Outcome.NOT_DELIVERED);
            return;
        }
        try {
            result.complete(step.give());
        } catch (RuntimeException e) {
            plugin.getLogger().log(Level.SEVERE, "Claim " + claim.id() + " failed while being given", e);
            result.complete(Outcome.UNCERTAIN);
        }
    }

    private Outcome commands(String player, Claim claim) {
        for (int i = 0; i < claim.data().size(); i++) {
            String command = claim.data().get(i).replace("%player%", player);
            if (!Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command)) {
                plugin.getLogger().severe("Unknown reward command: " + command);
                return i == 0 ? Outcome.NOT_DELIVERED : Outcome.UNCERTAIN;
            }
        }
        return Outcome.DELIVERED;
    }
}
