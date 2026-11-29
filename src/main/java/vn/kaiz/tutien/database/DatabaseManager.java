package vn.kaiz.tutien.database;

import org.bukkit.scheduler.BukkitRunnable;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;

import java.io.File;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public class DatabaseManager {

    private final TuTienCore plugin;
    private Connection connection;

    private static final String CREATE_TABLE = """
        CREATE TABLE IF NOT EXISTS player_data (
            uuid TEXT PRIMARY KEY,
            name TEXT NOT NULL,
            realm_id TEXT NOT NULL DEFAULT 'LUYEN_KHI',
            cultivation INTEGER NOT NULL DEFAULT 0,
            cultivation_max INTEGER NOT NULL DEFAULT 10000,
            ascended INTEGER NOT NULL DEFAULT 0,
            race_id TEXT,
            element_id TEXT,
            last_breakthrough INTEGER NOT NULL DEFAULT 0
        )
        """;

    public DatabaseManager(TuTienCore plugin) {
        this.plugin = plugin;
    }

    public boolean initialize() {
        try {
            File dbFile = new File(plugin.getDataFolder(), "tutien.db");
            plugin.getDataFolder().mkdirs();
            String url = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            connection = DriverManager.getConnection(url);

            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode=WAL");  // better concurrent writes
                stmt.execute(CREATE_TABLE);
            }
            plugin.getLogger().info("SQLite database đã khởi tạo thành công.");
            return true;
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Không thể kết nối SQLite!", e);
            return false;
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Lỗi đóng database", e);
        }
    }

    // ── Load ─────────────────────────────────────────────────────────────────

    /** Loads or creates PlayerData. Never call on the main thread. */
    public PlayerData loadSync(UUID uuid, String name) throws SQLException {
        String sql = "SELECT * FROM player_data WHERE uuid = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                PlayerData data = new PlayerData(uuid, rs.getString("name"));
                data.setRealmId(rs.getString("realm_id"));
                data.setCultivation(rs.getLong("cultivation"));
                data.setCultivationMax(rs.getLong("cultivation_max"));
                data.setAscended(rs.getInt("ascended") == 1);
                data.setRaceId(rs.getString("race_id"));
                data.setElementId(rs.getString("element_id"));
                data.setLastBreakthroughTime(rs.getLong("last_breakthrough"));
                return data;
            }
        }
        // First time player — insert row
        PlayerData fresh = new PlayerData(uuid, name);
        insertSync(fresh);
        return fresh;
    }

    public CompletableFuture<PlayerData> loadAsync(UUID uuid, String name) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return loadSync(uuid, name);
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Lỗi load dữ liệu " + uuid, e);
                return new PlayerData(uuid, name); // safe fallback
            }
        });
    }

    // ── Save ─────────────────────────────────────────────────────────────────

    private static final String UPSERT = """
        INSERT INTO player_data
            (uuid, name, realm_id, cultivation, cultivation_max, ascended, race_id, element_id, last_breakthrough)
        VALUES (?,?,?,?,?,?,?,?,?)
        ON CONFLICT(uuid) DO UPDATE SET
            name=excluded.name,
            realm_id=excluded.realm_id,
            cultivation=excluded.cultivation,
            cultivation_max=excluded.cultivation_max,
            ascended=excluded.ascended,
            race_id=excluded.race_id,
            element_id=excluded.element_id,
            last_breakthrough=excluded.last_breakthrough
        """;

    private void insertSync(PlayerData data) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(UPSERT)) {
            fillStatement(ps, data);
            ps.executeUpdate();
        }
    }

    public void saveSync(PlayerData data) {
        try (PreparedStatement ps = connection.prepareStatement(UPSERT)) {
            fillStatement(ps, data);
            ps.executeUpdate();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Lỗi lưu dữ liệu " + data.getUuid(), e);
        }
    }

    /** Fire-and-forget async save. */
    public void saveAsync(PlayerData data) {
        new BukkitRunnable() {
            @Override public void run() { saveSync(data); }
        }.runTaskAsynchronously(plugin);
    }

    private void fillStatement(PreparedStatement ps, PlayerData d) throws SQLException {
        ps.setString(1, d.getUuid().toString());
        ps.setString(2, d.getName());
        ps.setString(3, d.getRealmId());
        ps.setLong(4, d.getCultivation());
        ps.setLong(5, d.getCultivationMax());
        ps.setInt(6, d.isAscended() ? 1 : 0);
        ps.setString(7, d.getRaceId());
        ps.setString(8, d.getElementId());
        ps.setLong(9, d.getLastBreakthroughTime());
    }
}
