package vn.kaiz.tutien;

import org.bukkit.plugin.java.JavaPlugin;
import vn.kaiz.tutien.command.TuTienAdminCommand;
import vn.kaiz.tutien.command.TuTienCommand;
import vn.kaiz.tutien.database.DatabaseManager;
import vn.kaiz.tutien.listener.PlayerListener;
import vn.kaiz.tutien.listener.SkillListener;
import vn.kaiz.tutien.listener.WeaponListener;
import vn.kaiz.tutien.manager.*;

public class TuTienCore extends JavaPlugin {

    private static TuTienCore instance;

    // Managers
    private DatabaseManager databaseManager;
    private ConfigManager configManager;
    private MessageManager messageManager;
    private PlayerDataManager playerDataManager;
    private RealmManager realmManager;
    private RaceManager raceManager;
    private ElementManager elementManager;
    private WeaponManager weaponManager;
    private SkillManager skillManager;
    private CultivationManager cultivationManager;
    private TribulationManager tribulationManager;
    private GuiManager guiManager;

    @Override
    public void onEnable() {
        instance = this;

        // Config & Messages first
        saveDefaultConfigs();
        configManager = new ConfigManager(this);
        messageManager = new MessageManager(this);

        // Database
        databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            getLogger().severe("Database khởi tạo thất bại! Tắt plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Data managers (order matters)
        realmManager = new RealmManager(this);
        raceManager = new RaceManager(this);
        elementManager = new ElementManager(this);
        weaponManager = new WeaponManager(this);
        skillManager = new SkillManager(this);
        cultivationManager = new CultivationManager(this);
        tribulationManager = new TribulationManager(this);
        playerDataManager = new PlayerDataManager(this);
        guiManager = new GuiManager(this);

        // Load all online players (in case of /reload)
        getServer().getOnlinePlayers().forEach(p -> playerDataManager.loadPlayer(p.getUniqueId(), p.getName()));

        // Commands
        registerCommands();

        // Listeners
        registerListeners();

        // Auto-save task
        long saveInterval = configManager.getAutoSaveInterval() * 20L;
        getServer().getScheduler().runTaskTimerAsynchronously(this,
                () -> playerDataManager.saveAll(), saveInterval, saveInterval);

        getLogger().info("TuTienCore v" + getDescription().getVersion() + " đã khởi động thành công!");
    }

    @Override
    public void onDisable() {
        // Cancel tribulation tasks
        if (tribulationManager != null) tribulationManager.cancelAll();

        // Save all player data synchronously on shutdown
        if (playerDataManager != null) playerDataManager.saveAll();

        // Close database
        if (databaseManager != null) databaseManager.close();

        getServer().getScheduler().cancelTasks(this);
        getLogger().info("TuTienCore đã tắt. Dữ liệu đã được lưu.");
    }

    private void saveDefaultConfigs() {
        saveDefaultConfig();
        saveResource("weapons.yml", false);
        saveResource("races.yml", false);
        saveResource("elements.yml", false);
        saveResource("realms.yml", false);
        saveResource("messages.yml", false);
    }

    private void registerCommands() {
        TuTienCommand tutienCmd = new TuTienCommand(this);
        var cmd = getCommand("tutien");
        if (cmd != null) {
            cmd.setExecutor(tutienCmd);
            cmd.setTabCompleter(tutienCmd);
        }

        TuTienAdminCommand adminCmd = new TuTienAdminCommand(this);
        var adminCommand = getCommand("tutienadmin");
        if (adminCommand != null) {
            adminCommand.setExecutor(adminCmd);
            adminCommand.setTabCompleter(adminCmd);
        }
    }

    private void registerListeners() {
        var pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerListener(this), this);
        pm.registerEvents(new WeaponListener(this), this);
        pm.registerEvents(new SkillListener(this), this);
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public static TuTienCore getInstance() { return instance; }

    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public ConfigManager getConfigManager() { return configManager; }
    public MessageManager getMessageManager() { return messageManager; }
    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }
    public RealmManager getRealmManager() { return realmManager; }
    public RaceManager getRaceManager() { return raceManager; }
    public ElementManager getElementManager() { return elementManager; }
    public WeaponManager getWeaponManager() { return weaponManager; }
    public SkillManager getSkillManager() { return skillManager; }
    public CultivationManager getCultivationManager() { return cultivationManager; }
    public TribulationManager getTribulationManager() { return tribulationManager; }
    public GuiManager getGuiManager() { return guiManager; }

    /** Hot-reload all configs and re-read data managers. */
    public void reload() {
        reloadConfig();
        configManager.reload();
        messageManager.reload();
        realmManager.reload();
        raceManager.reload();
        elementManager.reload();
        weaponManager.reload();
        skillManager.reload();
    }
}
