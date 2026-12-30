package com.skyblockexp.ezcrates.core;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** JDBC storage for SQLite and MySQL. Not thread safe: {@link CrateService} calls it from one thread. */
public final class Storage implements AutoCloseable {
    public static final String PENDING = "PENDING";
    public static final String DELIVERING = "DELIVERING";
    public static final String DELIVERED = "DELIVERED";

    public record Location(String world, int x, int y, int z) {
    }

    private final String url;
    private final String user;
    private final String password;
    private Connection connection;

    public Storage(String url, String user, String password) throws SQLException {
        this.url = url;
        this.user = user;
        this.password = password;
        try (Statement statement = connection().createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS ezcrates_keys (player VARCHAR(36) NOT NULL, "
                    + "crate VARCHAR(64) NOT NULL, amount INTEGER NOT NULL, PRIMARY KEY (player, crate))");
            statement.execute("CREATE TABLE IF NOT EXISTS ezcrates_claims (id VARCHAR(36) PRIMARY KEY, "
                    + "player VARCHAR(36) NOT NULL, crate VARCHAR(64) NOT NULL, reward VARCHAR(64) NOT NULL, "
                    + "type VARCHAR(16) NOT NULL, data MEDIUMTEXT NOT NULL, state VARCHAR(16) NOT NULL, "
                    + "created BIGINT NOT NULL)");
            statement.execute("CREATE TABLE IF NOT EXISTS ezcrates_blocks (world VARCHAR(128) NOT NULL, "
                    + "x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL, crate VARCHAR(64) NOT NULL, "
                    + "PRIMARY KEY (world, x, y, z))");
            statement.execute("CREATE TABLE IF NOT EXISTS ezcrates_serials (serial VARCHAR(36) PRIMARY KEY, "
                    + "crate VARCHAR(64) NOT NULL, issued_to VARCHAR(36) NOT NULL, issued_at BIGINT NOT NULL, "
                    + "used_by VARCHAR(36), used_at BIGINT)");
        }
        // The claims table is also the opening log, so it keeps growing.
        index("ezcrates_claims_player", "player, state");
        index("ezcrates_claims_created", "created");
    }

    private void index(String name, String columns) throws SQLException {
        try (Statement statement = connection().createStatement()) {
            statement.execute("CREATE INDEX " + name + " ON ezcrates_claims (" + columns + ")");
        } catch (SQLException e) {
            // MySQL has no IF NOT EXISTS for indexes; both databases say so in the message.
            String message = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
            if (!message.contains("already exists") && !message.contains("duplicate key name")) {
                throw e;
            }
        }
    }

    private Connection connection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(2)) {
            connection = DriverManager.getConnection(url, user, password);
        }
        return connection;
    }

    /**
     * Records an opening, spending its key in the same transaction.
     *
     * @param takeKey take one of the player's virtual keys
     * @param serial the physical key being spent, or null
     * @return false if the virtual key is missing, or the physical key is unknown or already used
     */
    public boolean recordOpening(Claim claim, boolean takeKey, UUID serial) throws SQLException {
        Connection db = connection();
        db.setAutoCommit(false);
        try {
            if (takeKey && update("UPDATE ezcrates_keys SET amount = amount - 1 "
                    + "WHERE player = ? AND crate = ? AND amount > 0", claim.player(), claim.crate()) == 0) {
                db.rollback();
                return false;
            }
            if (serial != null && update("UPDATE ezcrates_serials SET used_by = ?, used_at = ? "
                    + "WHERE serial = ? AND crate = ? AND used_by IS NULL",
                    claim.player(), System.currentTimeMillis(), serial, claim.crate()) == 0) {
                db.rollback();
                return false;
            }
            update("INSERT INTO ezcrates_claims (id, player, crate, reward, type, data, state, created) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    claim.id(), claim.player(), claim.crate(), claim.rewardId(), claim.type().name(),
                    String.join("\n", claim.data()), PENDING, System.currentTimeMillis());
            db.commit();
            return true;
        } catch (SQLException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
        }
    }

    /** Registers new physical keys. Only registered, unused serials open a crate. */
    public List<UUID> issueKeys(UUID player, String crate, int amount) throws SQLException {
        List<UUID> serials = new ArrayList<>(amount);
        Connection db = connection();
        db.setAutoCommit(false);
        try {
            for (int i = 0; i < amount; i++) {
                UUID serial = UUID.randomUUID();
                update("INSERT INTO ezcrates_serials (serial, crate, issued_to, issued_at) VALUES (?, ?, ?, ?)",
                        serial, crate, player, System.currentTimeMillis());
                serials.add(serial);
            }
            db.commit();
            return serials;
        } catch (SQLException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
        }
    }

    /** Swaps keys that were never handed out for virtual keys, in one step. */
    public void revokeToVirtual(List<UUID> serials, UUID player, String crate) throws SQLException {
        Connection db = connection();
        db.setAutoCommit(false);
        try {
            int revoked = 0;
            for (UUID serial : serials) {
                revoked += update("DELETE FROM ezcrates_serials WHERE serial = ? AND used_by IS NULL", serial);
            }
            if (revoked > 0 && update("UPDATE ezcrates_keys SET amount = amount + ? WHERE player = ? AND crate = ?",
                    revoked, player, crate) == 0) {
                update("INSERT INTO ezcrates_keys (player, crate, amount) VALUES (?, ?, ?)", player, crate, revoked);
            }
            db.commit();
        } catch (SQLException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
        }
    }

    /** The record of a physical key, or null if this server never issued it. */
    public IssuedKey key(UUID serial) throws SQLException {
        try (PreparedStatement statement = prepare(
                "SELECT crate, issued_to, used_by, used_at FROM ezcrates_serials WHERE serial = ?", serial);
             ResultSet rows = statement.executeQuery()) {
            if (!rows.next()) {
                return null;
            }
            String usedBy = rows.getString(3);
            return new IssuedKey(serial, rows.getString(1), UUID.fromString(rows.getString(2)),
                    usedBy == null ? null : UUID.fromString(usedBy), rows.getLong(4));
        }
    }

    public void addKeys(UUID player, String crate, int amount) throws SQLException {
        Connection db = connection();
        db.setAutoCommit(false);
        try {
            if (update("UPDATE ezcrates_keys SET amount = amount + ? WHERE player = ? AND crate = ?",
                    amount, player, crate) == 0) {
                update("INSERT INTO ezcrates_keys (player, crate, amount) VALUES (?, ?, ?)", player, crate, amount);
            }
            db.commit();
        } catch (SQLException | RuntimeException e) {
            db.rollback();
            throw e;
        } finally {
            db.setAutoCommit(true);
        }
    }

    public Map<String, Integer> keys(UUID player) throws SQLException {
        Map<String, Integer> keys = new HashMap<>();
        try (PreparedStatement statement = prepare(
                "SELECT crate, amount FROM ezcrates_keys WHERE player = ? AND amount > 0", player);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                keys.put(rows.getString(1), rows.getInt(2));
            }
        }
        return keys;
    }

    /** How many openings a player has had, per crate. */
    public Map<String, Integer> opened(UUID player) throws SQLException {
        Map<String, Integer> opened = new HashMap<>();
        try (PreparedStatement statement = prepare(
                "SELECT crate, COUNT(*) FROM ezcrates_claims WHERE player = ? GROUP BY crate", player);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                opened.put(rows.getString(1), rows.getInt(2));
            }
        }
        return opened;
    }

    /** Moves a claim between states. Returns false if it was not in {@code from}. */
    public boolean transition(UUID claim, String from, String to) throws SQLException {
        return update("UPDATE ezcrates_claims SET state = ? WHERE id = ? AND state = ?", to, claim, from) == 1;
    }

    public Claim claim(UUID id) throws SQLException {
        List<Claim> found = claims("id = ?", id);
        return found.isEmpty() ? null : found.get(0);
    }

    public List<Claim> pending(UUID player) throws SQLException {
        return claims("player = ? AND state = ?", player, PENDING);
    }

    public List<Claim> delivering() throws SQLException {
        return claims("state = ?", DELIVERING);
    }

    /** Openings, newest first. A null player means everyone. */
    public List<LogEntry> log(UUID player, int offset, int limit) throws SQLException {
        String where = player == null ? "" : "WHERE player = ? ";
        String sql = "SELECT id, player, crate, reward, type, data, state, created FROM ezcrates_claims " + where
                + "ORDER BY created DESC, id LIMIT " + limit + " OFFSET " + offset;
        List<LogEntry> entries = new ArrayList<>();
        try (PreparedStatement statement = player == null ? prepare(sql) : prepare(sql, player);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                entries.add(new LogEntry(read(rows), rows.getString(7), rows.getLong(8)));
            }
        }
        return entries;
    }

    private static Claim read(ResultSet rows) throws SQLException {
        return new Claim(UUID.fromString(rows.getString(1)), UUID.fromString(rows.getString(2)),
                rows.getString(3), rows.getString(4), Reward.Type.valueOf(rows.getString(5)),
                List.of(rows.getString(6).split("\n")));
    }

    private List<Claim> claims(String where, Object... args) throws SQLException {
        List<Claim> claims = new ArrayList<>();
        try (PreparedStatement statement = prepare("SELECT id, player, crate, reward, type, data "
                + "FROM ezcrates_claims WHERE " + where + " ORDER BY created", args);
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                claims.add(read(rows));
            }
        }
        return claims;
    }

    public void setBlock(Location at, String crate) throws SQLException {
        removeBlock(at);
        update("INSERT INTO ezcrates_blocks (world, x, y, z, crate) VALUES (?, ?, ?, ?, ?)",
                at.world(), at.x(), at.y(), at.z(), crate);
    }

    public void removeBlock(Location at) throws SQLException {
        update("DELETE FROM ezcrates_blocks WHERE world = ? AND x = ? AND y = ? AND z = ?",
                at.world(), at.x(), at.y(), at.z());
    }

    public Map<Location, String> blocks() throws SQLException {
        Map<Location, String> blocks = new HashMap<>();
        try (PreparedStatement statement = prepare("SELECT world, x, y, z, crate FROM ezcrates_blocks");
             ResultSet rows = statement.executeQuery()) {
            while (rows.next()) {
                blocks.put(new Location(rows.getString(1), rows.getInt(2), rows.getInt(3), rows.getInt(4)),
                        rows.getString(5));
            }
        }
        return blocks;
    }

    private PreparedStatement prepare(String sql, Object... args) throws SQLException {
        PreparedStatement statement = connection().prepareStatement(sql);
        for (int i = 0; i < args.length; i++) {
            statement.setObject(i + 1, args[i] instanceof UUID id ? id.toString() : args[i]);
        }
        return statement;
    }

    private int update(String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = prepare(sql, args)) {
            return statement.executeUpdate();
        }
    }

    @Override
    public void close() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }
}
