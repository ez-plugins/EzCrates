package com.skyblockexp.ezcrates.bukkit;

import com.skyblockexp.ezcrates.core.Storage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;

/**
 * Floating text above crate blocks. The displays are never saved with the world, so none are left
 * behind after a crash; a repeating task puts them back when their chunk loads.
 *
 * <p>One display is shared by everyone, unless a line holds a PlaceholderAPI placeholder. Then each
 * nearby player gets their own, which only they can see.
 */
final class Holograms {
    private static final Pattern PLACEHOLDER = Pattern.compile("%[^%\\s]+%");
    private static final UUID SHARED = new UUID(0, 0);
    private static final int VIEW_RANGE = 32;

    private final EzCratesPlugin plugin;
    /** PlaceholderAPI, or null when it is not installed. */
    private final BiFunction<Player, String, String> placeholders;
    /** Displays by crate block, then by viewer. Each inner map is only used by the block's thread. */
    private final Map<Storage.Location, Map<UUID, TextDisplay>> shown = new ConcurrentHashMap<>();

    Holograms(EzCratesPlugin plugin, BiFunction<Player, String, String> placeholders) {
        this.plugin = plugin;
        this.placeholders = placeholders;
    }

    void start() {
        plugin.getServer().getGlobalRegionScheduler().runAtFixedRate(plugin, task -> refresh(), 1, 20);
    }

    /** Has every crate block, and every block that stopped being one, updated on its own thread. */
    private void refresh() {
        plugin.blocks().keySet().forEach(this::schedule);
        shown.keySet().stream().filter(at -> !plugin.blocks().containsKey(at)).forEach(this::schedule);
    }

    private void schedule(Storage.Location at) {
        World world = plugin.getServer().getWorld(at.world());
        if (world == null) {
            shown.remove(at);
            return;
        }
        plugin.getServer().getRegionScheduler().execute(plugin, world, at.x() >> 4, at.z() >> 4,
                () -> update(world, at));
    }

    private void update(World world, Storage.Location at) {
        String id = plugin.blocks().get(at);
        CrateConfig config = id == null ? null : plugin.crates().get(id);
        if (config == null || !config.hologram().enabled() || config.hologram().lines().isEmpty()
                || !world.isChunkLoaded(at.x() >> 4, at.z() >> 4)) {
            Map<UUID, TextDisplay> old = shown.remove(at);
            if (old != null) {
                old.values().forEach(TextDisplay::remove);
            }
            return;
        }
        HologramSettings settings = config.hologram();
        Location spot = new Location(world, at.x() + 0.5, at.y() + settings.height(), at.z() + 0.5);
        Map<UUID, TextDisplay> displays = shown.computeIfAbsent(at, key -> new ConcurrentHashMap<>());
        boolean personal = placeholders != null
                && settings.lines().stream().anyMatch(line -> PLACEHOLDER.matcher(line).find());
        Map<UUID, Player> viewers = new ConcurrentHashMap<>();
        if (personal) {
            world.getNearbyPlayers(spot, VIEW_RANGE).forEach(player -> viewers.put(player.getUniqueId(), player));
        }
        displays.entrySet().removeIf(entry -> {
            boolean wanted = personal ? viewers.containsKey(entry.getKey()) : entry.getKey().equals(SHARED);
            if (!wanted || !entry.getValue().isValid()) {
                entry.getValue().remove();
                return true;
            }
            return false;
        });
        if (personal) {
            viewers.forEach((viewer, player) -> {
                TextDisplay display = displays.computeIfAbsent(viewer, key -> spawn(spot, false));
                show(display, spot, text(config, player));
                player.showEntity(plugin, display);
            });
        } else {
            show(displays.computeIfAbsent(SHARED, key -> spawn(spot, true)), spot, text(config, null));
        }
    }

    private static TextDisplay spawn(Location spot, boolean everyone) {
        return spot.getWorld().spawn(spot, TextDisplay.class, display -> {
            display.setPersistent(false);
            display.setVisibleByDefault(everyone);
            display.setBillboard(Display.Billboard.CENTER);
            display.setBackgroundColor(Color.fromARGB(170, 12, 10, 24));
            display.setShadowed(true);
            display.setBrightness(new Display.Brightness(15, 15));
        });
    }

    private static void show(TextDisplay display, Location spot, Component text) {
        if (!text.equals(display.text())) {
            display.text(text);
        }
        if (display.getLocation().getY() != spot.getY()) {
            display.teleportAsync(spot); // the height changed in a reload
        }
    }

    /** The lines for one viewer, or for everyone if the viewer is null. */
    Component text(CrateConfig config, Player viewer) {
        List<Component> lines = new ArrayList<>();
        for (String line : config.hologram().lines()) {
            List<TagResolver> tags = new ArrayList<>();
            tags.add(Placeholder.component("crate", config.name()));
            tags.add(Placeholder.unparsed("rewards", Integer.toString(config.crate().rewards().size())));
            if (viewer != null && placeholders != null) {
                // Values are inserted as finished text, so nothing in them is read as MiniMessage.
                Matcher found = PLACEHOLDER.matcher(line);
                StringBuilder replaced = new StringBuilder();
                for (int i = 0; found.find(); i++) {
                    String value = placeholders.apply(viewer, found.group());
                    tags.add(Placeholder.component("papi_" + i,
                            LegacyComponentSerializer.legacySection().deserialize(value)));
                    found.appendReplacement(replaced, "<papi_" + i + ">");
                }
                line = found.appendTail(replaced).toString();
            }
            lines.add(MiniMessage.miniMessage().deserialize(line, TagResolver.resolver(tags)));
        }
        return Component.join(JoinConfiguration.newlines(), lines);
    }

    /** Removes every display, so a plugin reload leaves no second copy. */
    void shutdown() {
        for (Map<UUID, TextDisplay> displays : shown.values()) {
            for (TextDisplay display : displays.values()) {
                try {
                    display.remove();
                } catch (RuntimeException e) {
                    // Folia may refuse this during shutdown; the display is not saved anyway.
                    plugin.getLogger().fine("Could not remove a crate display: " + e.getMessage());
                }
            }
        }
        shown.clear();
    }
}
