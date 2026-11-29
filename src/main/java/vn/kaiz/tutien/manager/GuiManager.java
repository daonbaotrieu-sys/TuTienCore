package vn.kaiz.tutien.manager;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Owns all GUI inventory creation and handles click events.
 * Register this as a listener in onEnable.
 */
public class GuiManager implements Listener {

    private static final String OWNER_KEY = "tutiencore:gui_owner";
    private final TuTienCore plugin;

    public GuiManager(TuTienCore plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    // ── Main menu ─────────────────────────────────────────────────────────────

    public void openMainMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) { plugin.getMessageManager().send(player, "player.not-initialized"); return; }

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.main-title"));

        // Fill border with glass panes
        fillBorder(inv);

        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        String realmName = realm != null ? realm.getDisplayName() : pd.getRealmId();

        // Slot 13 — character summary
        setItem(inv, 13, Material.PLAYER_HEAD, player.getName(),
                List.of(
                        "&7Cảnh Giới: &b" + realmName,
                        "&7Tu Vi: &b" + pd.getCultivation() + "&7/&b" + pd.getCultivationMax(),
                        "&7Chủng Tộc: &b" + raceDisplay(pd),
                        "&7Nguyên Tố: &b" + elementDisplay(pd),
                        "&7Phi Thăng: &b" + (pd.isAscended() ? "&aĐã phi thăng" : "&cChưa")
                ));

        // Navigation buttons
        setItem(inv, 20, Material.EXPERIENCE_BOTTLE, "&aTu Luyện",
                List.of("&7Bắt đầu hoặc dừng tu luyện", "&eClick để tu luyện"));
        setItem(inv, 21, Material.BEACON, "&bCảnh Giới",
                List.of("&7Xem cảnh giới tu tiên", "&eClick để xem"));
        setItem(inv, 22, Material.COMPARATOR, "&dĐột Phá",
                List.of("&7Thực hiện đột phá cảnh giới", "&eClick để đột phá"));
        setItem(inv, 23, Material.SPAWNER, "&6Chủng Tộc",
                List.of("&7Xem thông tin chủng tộc", "&eClick để xem"));
        setItem(inv, 24, Material.AMETHYST_SHARD, "&9Nguyên Tố",
                List.of("&7Xem thông tin nguyên tố", "&eClick để xem"));
        setItem(inv, 30, Material.NETHERITE_SWORD, "&cVũ Khí",
                List.of("&7Xem kho vũ khí", "&eClick để xem"));
        setItem(inv, 32, Material.LIGHTNING_ROD, "&5Thiên Kiếp",
                List.of("&7Tiến hành Thiên Kiếp Độ Kiếp", "&eClick để bắt đầu"));

        // Close button
        setItem(inv, 49, Material.BARRIER, "&cĐóng", List.of("&7Đóng menu"));

        player.openInventory(inv);
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_ENDER_CHEST_OPEN, 0.5f, 1.2f);
    }

    // ── Realm list ────────────────────────────────────────────────────────────

    public void openRealmMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.realm-title"));
        fillBorder(inv);

        int slot = 10;
        for (RealmData realm : plugin.getRealmManager().getAllOrdered()) {
            if (slot >= 44) break;
            boolean isCurrent = realm.getId().equals(pd.getRealmId());
            boolean isUnlocked = realm.getOrder() <= plugin.getRealmManager().getById(pd.getRealmId()).getOrder();

            Material mat = isCurrent ? Material.GOLD_BLOCK : (isUnlocked ? Material.IRON_BLOCK : Material.COAL_BLOCK);
            List<String> lore = new ArrayList<>();
            lore.add("&7" + realm.getDescription());
            lore.add("");
            lore.add("&7Tu Vi: &b" + realm.getCultivationRequired() + " → " + realm.getCultivationMax());
            lore.add("&7Máu: &a+" + realm.getMaxHealthBonus() + " &7Sát thương: &c+" + realm.getAttackDamageBonus());
            if (isCurrent) lore.add("&a✔ Cảnh giới hiện tại");
            else if (!isUnlocked) lore.add("&c✘ Chưa mở khóa");

            setItem(inv, slot, mat, realm.getDisplayName(), lore);
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2; // skip borders
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Weapon list ───────────────────────────────────────────────────────────

    public void openWeaponMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.weapon-title"));
        fillBorder(inv);

        int slot = 10;
        for (var weapon : plugin.getWeaponManager().getAllWeapons()) {
            if (slot >= 44) break;
            ItemStack icon = plugin.getWeaponManager().buildItem(weapon);
            inv.setItem(slot, icon);
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2;
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Event handling ────────────────────────────────────────────────────────

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().title().toString();

        // Check if it's one of our GUIs by title prefix
        if (!isTuTienGui(title)) return;

        event.setCancelled(true); // prevent taking items

        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) return;

        int slot = event.getRawSlot();
        String mainTitle = plugin.getMessageManager().get("gui.main-title");

        // Main menu actions
        if (title.contains(stripColor(mainTitle))) {
            handleMainMenuClick(player, slot);
        } else if (title.contains(stripColor(plugin.getMessageManager().get("gui.realm-title")))) {
            if (slot == 49) openMainMenu(player); // back
        } else if (title.contains(stripColor(plugin.getMessageManager().get("gui.weapon-title")))) {
            if (slot == 49) openMainMenu(player); // back
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        String title = event.getView().title().toString();
        if (isTuTienGui(title)) event.setCancelled(true);
    }

    private void handleMainMenuClick(Player player, int slot) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        switch (slot) {
            case 20 -> { // Tu luyện
                player.closeInventory();
                if (plugin.getCultivationManager().isCultivating(player.getUniqueId()))
                    plugin.getCultivationManager().stopCultivation(player);
                else
                    plugin.getCultivationManager().startCultivation(player);
            }
            case 21 -> openRealmMenu(player); // Cảnh Giới
            case 22 -> { // Đột Phá
                player.closeInventory();
                String error = plugin.getRealmManager().canBreakthrough(pd);
                if (error != null) {
                    Map<String, String> placeholders = Map.of(
                            "needed", String.valueOf(plugin.getRealmManager().getById(pd.getRealmId()).getCultivationNeeded()),
                            "realm", pd.getRealmId(),
                            "time", String.valueOf(plugin.getRealmManager().getRemainingCooldownSeconds(pd))
                    );
                    plugin.getMessageManager().send(player, error, placeholders);
                } else {
                    plugin.getRealmManager().doBreakthrough(player, pd);
                }
            }
            case 23 -> { player.closeInventory(); player.performCommand("tutien race"); }
            case 24 -> { player.closeInventory(); player.performCommand("tutien element"); }
            case 30 -> openWeaponMenu(player);
            case 32 -> { // Thiên Kiếp
                player.closeInventory();
                plugin.getTribulationManager().startTribulation(player);
            }
            case 49 -> player.closeInventory();
        }
    }

    // ── Utilities ─────────────────────────────────────────────────────────────

    @SuppressWarnings("deprecation")
    private void setItem(Inventory inv, int slot, Material mat, String name, List<String> loreParts) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        meta.setDisplayName(MessageManager.color(name));
        meta.setLore(loreParts.stream().map(MessageManager::color).toList());
        item.setItemMeta(meta);
        inv.setItem(slot, item);
    }

    private void fillBorder(Inventory inv) {
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = pane.getItemMeta();
        if (meta != null) { meta.setDisplayName(" "); pane.setItemMeta(meta); }
        int size = inv.getSize();
        for (int i = 0; i < size; i++) {
            int row = i / 9, col = i % 9;
            if (row == 0 || row == size / 9 - 1 || col == 0 || col == 8)
                inv.setItem(i, pane);
        }
    }

    private boolean isTuTienGui(String title) {
        return title.contains("Tu Tiên") || title.contains("Cảnh Giới")
                || title.contains("Vũ Khí") || title.contains("Chủng Tộc")
                || title.contains("Nguyên Tố") || title.contains("Tiên Đạo")
                || title.contains("Thiên Kiếp");
    }

    private String stripColor(String s) {
        return org.bukkit.ChatColor.stripColor(s);
    }

    private String raceDisplay(PlayerData pd) {
        if (pd.getRaceId() == null) return "Chưa chọn";
        var r = plugin.getRaceManager().getById(pd.getRaceId());
        return r != null ? r.getDisplayName() : pd.getRaceId();
    }

    private String elementDisplay(PlayerData pd) {
        if (pd.getElementId() == null) return "Chưa chọn";
        var e = plugin.getElementManager().getById(pd.getElementId());
        return e != null ? e.getDisplayName() : pd.getElementId();
    }
}
