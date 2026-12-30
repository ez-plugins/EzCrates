package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.bukkit.animation.AnimationSettings;
import com.skyblockexp.ezcrates.core.Crate;
import com.skyblockexp.ezcrates.core.Reward;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

/** A crate as read from its YAML file. */
record CrateConfig(Crate crate, Component name, Material keyMaterial, Component keyName,
        AnimationSettings animation, Map<String, ItemStack> icons, HologramSettings hologram) {

    /** A copy of what the opening menu shows for a reward. */
    ItemStack icon(String rewardId) {
        return icons.get(rewardId).clone();
    }

    /** The currency stored with money reward data, or null for the economy's default. */
    static String currency(List<String> data) {
        return data.size() > 1 ? data.get(1) : null;
    }

    /** @throws IllegalArgumentException describing what is wrong with the file */
    static CrateConfig load(File file, AnimationSettings defaults, HologramSettings hologram, String currency)
            throws IOException, InvalidConfigurationException {
        String id = file.getName().substring(0, file.getName().length() - ".yml".length());
        if (!id.matches("[a-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("file name may only use a-z, 0-9, _ and -");
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);

        ConfigurationSection section = yaml.getConfigurationSection("rewards");
        if (section == null) {
            throw new IllegalArgumentException("no rewards section");
        }
        List<Reward> rewards = new ArrayList<>();
        Map<String, ItemStack> icons = new HashMap<>();
        for (String rewardId : section.getKeys(false)) {
            Reward reward = reward(rewardId, section.getConfigurationSection(rewardId), currency);
            rewards.add(reward);
            icons.put(rewardId, icon(reward, section.getConfigurationSection(rewardId)));
        }
        MiniMessage text = MiniMessage.miniMessage();
        return new CrateConfig(new Crate(id, rewards),
                text.deserialize(yaml.getString("display-name", id)),
                material(yaml.getString("key.material", "TRIPWIRE_HOOK")),
                text.deserialize(yaml.getString("key.name", id + " key")),
                AnimationSettings.read(yaml.getConfigurationSection("animation"), defaults),
                Map.copyOf(icons),
                HologramSettings.read(yaml.getConfigurationSection("hologram"), hologram));
    }

    /** The optional {@code icon} and {@code name} of a reward, with sensible defaults by type. */
    private static ItemStack icon(Reward reward, ConfigurationSection section) {
        String material = section.getString("icon");
        ItemStack icon;
        if (material != null) {
            icon = new ItemStack(material(material));
        } else {
            icon = switch (reward.type()) {
                case ITEM -> ItemStack.deserializeBytes(Base64.getDecoder().decode(reward.data().get(0)));
                case MONEY -> new ItemStack(Material.GOLD_INGOT);
                case COMMAND -> new ItemStack(Material.PAPER);
            };
        }
        String name = section.getString("name");
        if (name != null) {
            icon.editMeta(meta -> meta.displayName(MiniMessage.miniMessage().deserialize(name)));
        } else if (reward.type() != Reward.Type.ITEM) {
            String label = reward.type() == Reward.Type.MONEY ? "Money: " + String.join(" ", reward.data()) : reward.id();
            icon.editMeta(meta -> meta.displayName(Component.text(label)));
        }
        return icon;
    }

    private static Reward reward(String id, ConfigurationSection section, String currency) {
        if (section == null || id.length() > 64) {
            throw new IllegalArgumentException("reward '" + id + "' is not valid");
        }
        Reward.Type type = Reward.Type.valueOf(section.getString("type", "").toUpperCase());
        List<String> data = switch (type) {
            case ITEM -> section.getMapList("items").stream().map(CrateConfig::item).toList();
            case COMMAND -> section.getStringList("commands");
            case MONEY -> {
                double amount = section.getDouble("amount");
                if (!(amount > 0) || Double.isInfinite(amount)) {
                    throw new IllegalArgumentException("reward '" + id + "': amount must be above 0");
                }
                // Stored with the claim, so a config change never alters what was already won.
                yield currency == null ? List.of(Double.toString(amount))
                        : List.of(Double.toString(amount), currency);
            }
        };
        if (data.stream().anyMatch(line -> line.isBlank() || line.contains("\n"))) {
            throw new IllegalArgumentException("reward '" + id + "' has an empty or multi-line entry");
        }
        return new Reward(id, section.getInt("weight"), type, data);
    }

    /** Turns a YAML item into the full serialized item, so nothing about it can be dropped later. */
    private static String item(Map<?, ?> map) {
        Object data = map.get("data");
        if (data != null) {
            ItemStack.deserializeBytes(Base64.getDecoder().decode(data.toString())); // validate
            return data.toString();
        }
        ItemStack item = new ItemStack(material(String.valueOf(map.get("material"))));
        int amount = map.get("amount") instanceof Number number ? number.intValue() : 1;
        if (amount < 1 || amount > item.getMaxStackSize()) {
            throw new IllegalArgumentException(item.getType() + ": amount must be 1-" + item.getMaxStackSize()
                    + " (add more entries for more)");
        }
        item.setAmount(amount);
        if (map.get("name") != null) {
            item.editMeta(meta -> meta.displayName(MiniMessage.miniMessage().deserialize(map.get("name").toString())));
        }
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    private static Material material(String name) {
        Material material = Material.matchMaterial(name);
        if (material == null || material.isAir() || !material.isItem()) {
            throw new IllegalArgumentException("unknown item '" + name + "'");
        }
        return material;
    }
}
