package com.skyblockexp.ezcrates.bukkit;

import org.bukkit.OfflinePlayer;

/** The server economy. A null currency means the economy's default one. */
interface Money {
    boolean available(String currency);

    boolean deposit(OfflinePlayer player, double amount, String currency);
}
