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
import vn.kaiz.tutien.element.ElementData;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.race.RaceData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class GuiManager implements Listener {

    private final TuTienCore plugin;

    public GuiManager(TuTienCore plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    // ── Menu chính ────────────────────────────────────────────────────────────

    public void openMainMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) { plugin.getMessageManager().send(player, "player.not-initialized"); return; }

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.main-title"));
        fillBorder(inv);

        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        String realmName = realm != null ? realm.getDisplayName() : pd.getRealmId();

        // Slot 13 — tóm tắt nhân vật
        setItem(inv, 13, Material.PLAYER_HEAD, "&b" + player.getName(),
                List.of(
                        "&7Cảnh Giới: &b" + realmName,
                        "&7Tu Vi: &6" + pd.getCultivation() + "&8/&e" + pd.getCultivationMax(),
                        "&7Huyết Mạch: &d" + raceDisplay(pd),
                        "&7Linh Căn: &a" + elementDisplay(pd),
                        "&7Phi Thăng: &b" + (pd.isAscended() ? "&aĐã phi thăng" : "&cChưa phi thăng")
                ));

        setItem(inv, 20, Material.EXPERIENCE_BOTTLE, "&aTu Luyện",
                List.of("&7Nhập định hấp thu linh khí thiên địa.", "&eClick để bắt đầu/dừng tu luyện."));
        setItem(inv, 21, Material.BEACON, "&bCảnh Giới",
                List.of("&7Xem tất cả cảnh giới tu tiên.", "&eClick để xem."));
        setItem(inv, 22, Material.COMPARATOR, "&dĐột Phá",
                List.of("&7Phá vỡ giới hạn, bước lên cảnh giới cao hơn.", "&eClick để đột phá."));
        setItem(inv, 23, Material.SPAWNER, "&6Huyết Mạch",
                List.of("&7Thức tỉnh sức mạnh huyết thống.", "&eClick để chọn huyết mạch."));
        setItem(inv, 24, Material.AMETHYST_SHARD, "&9Linh Căn",
                List.of("&7Giác ngộ nguyên tố thiên phú.", "&eClick để chọn linh căn."));
        setItem(inv, 30, Material.NETHERITE_SWORD, "&cPháp Khí",
                List.of("&7Kho vũ khí pháp bảo.", "&eClick để xem."));
        setItem(inv, 32, Material.LIGHTNING_ROD, "&5Thiên Kiếp",
                List.of("&7Độ Kiếp Phi Thăng — chỉ dành cho Độ Kiếp Kỳ.", "&eClick để bắt đầu."));

        setItem(inv, 49, Material.BARRIER, "&cĐóng", List.of("&7Đóng bảng thông tin."));

        player.openInventory(inv);
        player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_ENDER_CHEST_OPEN, 0.5f, 1.2f);
    }

    // ── Danh sách cảnh giới ───────────────────────────────────────────────────

    public void openRealmMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.realm-title"));
        fillBorder(inv);

        int slot = 10;
        for (RealmData r : plugin.getRealmManager().getAllOrdered()) {
            if (slot >= 44) break;
            boolean isCurrent  = r.getId().equals(pd.getRealmId());
            boolean isUnlocked = r.getOrder() <= plugin.getRealmManager().getById(pd.getRealmId()).getOrder();
            Material mat = isCurrent ? Material.GOLD_BLOCK : (isUnlocked ? Material.IRON_BLOCK : Material.COAL_BLOCK);

            List<String> lore = new ArrayList<>();
            lore.add("&7" + r.getDescription());
            lore.add("");
            lore.add("&7Tu Vi: &b" + r.getCultivationRequired() + " → " + r.getCultivationMax());
            lore.add("&7Máu: &a+" + r.getMaxHealthBonus() + "  &7Sát thương: &c+" + r.getAttackDamageBonus());
            if (isCurrent)      lore.add("&a✔ Cảnh giới hiện tại");
            else if (!isUnlocked) lore.add("&c✘ Chưa đạt tới");

            setItem(inv, slot, mat, r.getDisplayName(), lore);
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2;
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Chọn huyết mạch ──────────────────────────────────────────────────────

    public void openRaceSelectMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.race-title"));
        fillBorder(inv);

        int slot = 10;
        for (RaceData race : plugin.getRaceManager().getAll()) {
            if (slot >= 44) break;
            boolean isCurrent = race.getId().equals(pd.getRaceId());
            Material mat = race.getIcon() != null ? race.getIcon() : Material.STONE;

            List<String> lore = new ArrayList<>(race.getDescription());
            lore.add("");
            lore.add("&7Nội tại: &e" + race.getPassiveName());
            lore.add("&7Kỹ năng: &b" + race.getActiveSkillName());
            lore.add("&7Hồi chiêu: &f" + race.getActiveSkillCooldown() + "s");
            lore.add("");
            if (isCurrent) lore.add("&a✔ Huyết mạch hiện tại");
            else lore.add("&eClick để thức tỉnh huyết mạch này!");

            setItem(inv, slot, mat, (isCurrent ? "&a" : "&6") + race.getDisplayName(), lore);
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2;
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Chọn linh căn ────────────────────────────────────────────────────────

    public void openElementSelectMenu(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;

        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.element-title"));
        fillBorder(inv);

        int slot = 10;
        for (ElementData elem : plugin.getElementManager().getAll()) {
            if (slot >= 44) break;
            boolean isCurrent = elem.getId().equals(pd.getElementId());
            Material mat = Material.AMETHYST_SHARD;

            List<String> lore = new ArrayList<>();
            lore.add("&7" + elem.getDescription());
            lore.add("");
            if (elem.getDamageBonus() > 0)
                lore.add("&7Sát thương: &a+" + (int)(elem.getDamageBonus()*100) + "%");
            if (elem.getDamageReduction() > 0)
                lore.add("&7Giảm sát thương: &a+" + (int)(elem.getDamageReduction()*100) + "%");
            if (elem.getIgniteChance() > 0)
                lore.add("&7Đốt cháy: &c" + (int)(elem.getIgniteChance()*100) + "%");
            lore.add("");
            if (isCurrent) lore.add("&a✔ Linh căn hiện tại");
            else lore.add("&eClick để giác ngộ linh căn này!");

            setItem(inv, slot, mat, (isCurrent ? "&a" : "&9") + elem.getDisplayName(), lore);
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2;
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Danh sách pháp khí ────────────────────────────────────────────────────

    public void openWeaponMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54,
                plugin.getMessageManager().get("gui.weapon-title"));
        fillBorder(inv);

        int slot = 10;
        for (var weapon : plugin.getWeaponManager().getAllWeapons()) {
            if (slot >= 44) break;
            inv.setItem(slot, plugin.getWeaponManager().buildItem(weapon));
            slot++;
            if (slot == 17 || slot == 26 || slot == 35) slot += 2;
        }

        setItem(inv, 49, Material.ARROW, plugin.getMessageManager().get("gui.back"), List.of());
        player.openInventory(inv);
    }

    // ── Xử lý click ──────────────────────────────────────────────────────────

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(event.getView().title());
        if (!isTuTienGui(title)) return;
        event.setCancelled(true);
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) return;

        int slot = event.getRawSlot();
        String mainTitle  = stripColor(plugin.getMessageManager().get("gui.main-title"));
        String realmTitle = stripColor(plugin.getMessageManager().get("gui.realm-title"));
        String raceTitle  = stripColor(plugin.getMessageManager().get("gui.race-title"));
        String elemTitle  = stripColor(plugin.getMessageManager().get("gui.element-title"));
        String weapTitle  = stripColor(plugin.getMessageManager().get("gui.weapon-title"));

        if (title.contains(mainTitle))  handleMainClick(player, slot);
        else if (title.contains(realmTitle)) { if (slot == 49) openMainMenu(player); }
        else if (title.contains(raceTitle))  handleRaceSelect(player, event, slot);
        else if (title.contains(elemTitle))  handleElementSelect(player, event, slot);
        else if (title.contains(weapTitle))  { if (slot == 49) openMainMenu(player); }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        String dragTitle = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(event.getView().title()); if (isTuTienGui(dragTitle)) event.setCancelled(true);
    }

    private void handleMainClick(Player player, int slot) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;
        switch (slot) {
            case 20 -> {
                player.closeInventory();
                if (plugin.getCultivationManager().isCultivating(player.getUniqueId()))
                    plugin.getCultivationManager().stopCultivation(player);
                else
                    plugin.getCultivationManager().startCultivation(player);
            }
            case 21 -> openRealmMenu(player);
            case 22 -> {
                player.closeInventory();
                String error = plugin.getRealmManager().canBreakthrough(pd);
                if (error != null) {
                    plugin.getMessageManager().send(player, error, Map.of(
                            "needed", String.valueOf(plugin.getRealmManager().getById(pd.getRealmId()).getCultivationNeeded()),
                            "realm",  pd.getRealmId(),
                            "time",   String.valueOf(plugin.getRealmManager().getRemainingCooldownSeconds(pd))));
                } else {
                    plugin.getRealmManager().doBreakthrough(player, pd);
                }
            }
            case 23 -> openRaceSelectMenu(player);
            case 24 -> openElementSelectMenu(player);
            case 30 -> openWeaponMenu(player);
            case 32 -> {
                player.closeInventory();
                plugin.getTribulationManager().startTribulation(player);
            }
            case 49 -> player.closeInventory();
        }
    }

    private void handleRaceSelect(Player player, InventoryClickEvent event, int slot) {
        if (slot == 49) { openMainMenu(player); return; }
        // Xác định tộc từ slot
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) return;

        String clickedName = stripColor(clicked.getItemMeta().getDisplayName());
        for (RaceData race : plugin.getRaceManager().getAll()) {
            if (stripColor(race.getDisplayName()).equalsIgnoreCase(clickedName)) {
                PlayerData pd = plugin.getPlayerDataManager().getData(player);
                if (pd == null) return;
                pd.setRaceId(race.getId());
                plugin.getRaceManager().applyRaceAttributes(player, pd);
                plugin.getMessageManager().send(player, "race.set-success",
                        Map.of("race", race.getDisplayName()));
                player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                openRaceSelectMenu(player); // Refresh
                return;
            }
        }
    }

    private void handleElementSelect(Player player, InventoryClickEvent event, int slot) {
        if (slot == 49) { openMainMenu(player); return; }
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) return;

        String clickedName = stripColor(clicked.getItemMeta().getDisplayName());
        for (ElementData elem : plugin.getElementManager().getAll()) {
            if (stripColor(elem.getDisplayName()).equalsIgnoreCase(clickedName)) {
                PlayerData pd = plugin.getPlayerDataManager().getData(player);
                if (pd == null) return;
                pd.setElementId(elem.getId());
                plugin.getMessageManager().send(player, "element.set-success",
                        Map.of("element", elem.getDisplayName()));
                player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
                openElementSelectMenu(player);
                return;
            }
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
            if (row == 0 || row == size / 9 - 1 || col == 0 || col == 8) inv.setItem(i, pane);
        }
    }

    private boolean isTuTienGui(String title) {
        return title.contains("Tu Tiên") || title.contains("Cảnh Giới")
                || title.contains("Huyết Mạch") || title.contains("Linh Căn")
                || title.contains("Pháp Khí") || title.contains("Tiên Đạo")
                || title.contains("Thiên Kiếp");
    }

    private String stripColor(String s) {
        return org.bukkit.ChatColor.stripColor(
                org.bukkit.ChatColor.translateAlternateColorCodes('&', s));
    }

    private String raceDisplay(PlayerData pd) {
        if (pd.getRaceId() == null) return "Chưa thức tỉnh";
        var r = plugin.getRaceManager().getById(pd.getRaceId());
        return r != null ? r.getDisplayName() : pd.getRaceId();
    }

    private String elementDisplay(PlayerData pd) {
        if (pd.getElementId() == null) return "Chưa giác ngộ";
        var e = plugin.getElementManager().getById(pd.getElementId());
        return e != null ? e.getDisplayName() : pd.getElementId();
    }
}
