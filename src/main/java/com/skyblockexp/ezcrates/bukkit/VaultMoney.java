package com.skyblockexp.ezcrates.bukkit;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Any economy through Vault. Only loaded when Vault is installed.
 *
 * <p>Vault itself has no notion of currencies, so a named currency needs EzEconomy, whose Vault provider
 * has an extra {@code depositPlayer(player, amount, currency)}. It is called by reflection so EzCrates
 * does not depend on EzEconomy.
 */
final class VaultMoney implements Money {
    private static Economy economy() {
        RegisteredServiceProvider<Economy> provider = Bukkit.getServicesManager().getRegistration(Economy.class);
        return provider == null ? null : provider.getProvider();
    }

    @Override
    public boolean available(String currency) {
        Economy economy = economy();
        return economy != null && (currency == null || currencyDeposit(economy) != null && known(currency));
    }

    @Override
    public boolean deposit(OfflinePlayer player, double amount, String currency) {
        // Never fall back to the default currency: that would pay out something else than was won.
        if (!available(currency)) {
            return false;
        }
        Economy economy = economy();
        if (currency == null) {
            return economy.depositPlayer(player, amount).transactionSuccess();
        }
        try {
            Object response = currencyDeposit(economy).invoke(economy, player, amount, currency);
            return ((EconomyResponse) response).transactionSuccess();
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException("EzEconomy could not pay in " + currency, e);
        }
    }

    private static Method currencyDeposit(Economy economy) {
        // Only EzEconomy: the third argument could mean something else in another economy.
        if (!economy.getClass().getName().startsWith("com.skyblockexp.ezeconomy.")) {
            return null;
        }
        try {
            return economy.getClass().getMethod("depositPlayer", OfflinePlayer.class, double.class, String.class);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    /** EzEconomy accepts any name, so check it against its configured currencies. */
    private static boolean known(String currency) {
        Plugin ezEconomy = Bukkit.getPluginManager().getPlugin("EzEconomy");
        if (ezEconomy == null || !ezEconomy.getConfig().getBoolean("multi-currency.enabled", false)) {
            return false;
        }
        ConfigurationSection currencies = ezEconomy.getConfig().getConfigurationSection("multi-currency.currencies");
        return currencies != null && currencies.getKeys(false).contains(currency);
    }
}
