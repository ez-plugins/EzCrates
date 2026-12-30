package com.skyblockexp.ezcrates.bukkit;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Reading and writing crate files for the editor. A file is only replaced by one that loads,
 * so an edit can never leave a crate broken on disk.
 */
final class CrateFiles {
    /** Checks a file the way the plugin will load it. */
    @FunctionalInterface
    interface Validator {
        void check(File file) throws Exception;
    }

    private final File folder;
    private final Validator validator;

    CrateFiles(File folder, Validator validator) {
        this.folder = folder;
        this.validator = validator;
    }

    File file(String id) {
        return new File(folder, id + ".yml");
    }

    /** Every crate file, including ones that do not load. */
    List<String> ids() {
        List<String> ids = new ArrayList<>();
        String[] names = folder.list();
        for (String name : names == null ? new String[0] : names) {
            if (name.matches("[a-z0-9_-]{1,64}\\.yml")) {
                ids.add(name.substring(0, name.length() - ".yml".length()));
            }
        }
        ids.sort(null);
        return ids;
    }

    /** Why this file does not load, or null if it does. */
    String problem(String id) {
        try {
            validator.check(file(id));
            return null;
        } catch (Exception e) {
            return String.valueOf(e.getMessage());
        }
    }

    /** Moves the file to {@code .trash}, where it is not loaded and can be taken back by hand. */
    void delete(String id) throws IOException {
        File trash = new File(folder, ".trash");
        Files.createDirectories(trash.toPath());
        Files.move(file(id).toPath(), new File(trash, id + "-" + System.currentTimeMillis() + ".yml").toPath());
    }

    /** Whether a crate with this id was deleted before; its keys work for a new crate with the same id. */
    boolean deleted(String id) {
        String[] names = new File(folder, ".trash").list();
        for (String name : names == null ? new String[0] : names) {
            if (name.matches(java.util.regex.Pattern.quote(id) + "-\\d{10,}\\.yml")) {
                return true;
            }
        }
        return false;
    }

    YamlConfiguration read(String id) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file(id));
        return yaml;
    }

    /** @throws Exception describing why the new content is not a valid crate; the old file is then kept */
    void write(String id, YamlConfiguration yaml) throws Exception {
        // A subfolder, so a half-written file is never picked up as a crate.
        File draft = new File(new File(folder, ".tmp"), id + ".yml");
        yaml.save(draft);
        try {
            validator.check(draft);
            try {
                Files.move(draft.toPath(), file(id).toPath(), StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicMoveRefused) {
                Files.move(draft.toPath(), file(id).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(draft.toPath());
        }
    }
}
