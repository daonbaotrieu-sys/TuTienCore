package vn.kaiz.tutien.command;

import org.bukkit.command.*;
import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.List;
import java.util.Map;

public class TuTienCommand implements CommandExecutor, TabCompleter {

    private final TuTienCore plugin;

    public TuTienCommand(TuTienCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            plugin.getMessageManager().sendRaw(sender, "&cLệnh này chỉ dành cho người chơi!");
            return true;
        }

        if (!player.hasPermission("tutiencore.use")) {
            plugin.getMessageManager().send(player, "general.no-permission");
            return true;
        }

        if (args.length == 0) {
            plugin.getGuiManager().openMainMenu(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "info" -> showInfo(player);
            case "tu-luyen", "tuluyen", "meditate" -> toggleCultivation(player);
            case "dut-pha", "dotpha", "breakthrough" -> doBreakthrough(player);
            case "race", "toc" -> showRaceInfo(player);
            case "element", "nguyento" -> showElementInfo(player);
            case "skill", "kynang" -> showSkillInfo(player);
            case "thienkiem", "thienkiep" -> startTribulation(player);
            case "help", "giupdo" -> showHelp(player);
            default -> plugin.getMessageManager().send(player, "general.invalid-argument");
        }
        return true;
    }

    private void showInfo(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) { plugin.getMessageManager().send(player, "player.not-initialized"); return; }

        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        String realmName = realm != null ? realm.getDisplayName() : pd.getRealmId();

        plugin.getMessageManager().sendRaw(player, "&b&l━━━━━━ Thông Tin Tu Tiên ━━━━━━");
        plugin.getMessageManager().sendRaw(player, "&7Người Chơi: &f" + player.getName());
        plugin.getMessageManager().sendRaw(player, "&7Cảnh Giới: &b" + realmName);
        plugin.getMessageManager().sendRaw(player, "&7Tu Vi: &b" + pd.getCultivation() + "&7/&b" + pd.getCultivationMax());

        double progress = pd.getCultivationMax() > 0 ? (double) pd.getCultivation() / pd.getCultivationMax() * 100 : 100;
        plugin.getMessageManager().sendRaw(player, "&7Tiến Độ: &b" + String.format("%.1f", progress) + "%");

        if (pd.getRaceId() != null) {
            var race = plugin.getRaceManager().getById(pd.getRaceId());
            plugin.getMessageManager().sendRaw(player, "&7Chủng Tộc: &b" + (race != null ? race.getDisplayName() : pd.getRaceId()));
        } else {
            plugin.getMessageManager().sendRaw(player, "&7Chủng Tộc: &cChưa chọn");
        }

        if (pd.getElementId() != null) {
            var elem = plugin.getElementManager().getById(pd.getElementId());
            plugin.getMessageManager().sendRaw(player, "&7Nguyên Tố: &b" + (elem != null ? elem.getDisplayName() : pd.getElementId()));
        } else {
            plugin.getMessageManager().sendRaw(player, "&7Nguyên Tố: &cChưa chọn");
        }

        plugin.getMessageManager().sendRaw(player, "&7Phi Thăng: " + (pd.isAscended() ? "&aĐã phi thăng" : "&cChưa phi thăng"));
    }

    private void toggleCultivation(Player player) {
        if (plugin.getCultivationManager().isCultivating(player.getUniqueId()))
            plugin.getCultivationManager().stopCultivation(player);
        else
            plugin.getCultivationManager().startCultivation(player);
    }

    private void doBreakthrough(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) { plugin.getMessageManager().send(player, "player.not-initialized"); return; }

        String error = plugin.getRealmManager().canBreakthrough(pd);
        if (error != null) {
            RealmData current = plugin.getRealmManager().getById(pd.getRealmId());
            plugin.getMessageManager().send(player, error, Map.of(
                    "needed", current != null ? String.valueOf(current.getCultivationNeeded()) : "?",
                    "realm", pd.getRealmId(),
                    "time", String.valueOf(plugin.getRealmManager().getRemainingCooldownSeconds(pd))
            ));
            return;
        }
        plugin.getRealmManager().doBreakthrough(player, pd);
    }

    private void showRaceInfo(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;
        if (pd.getRaceId() == null) {
            plugin.getMessageManager().sendRaw(player, "&cBạn chưa chọn chủng tộc! Dùng /tutienadmin setrace để chọn.");
            return;
        }
        var race = plugin.getRaceManager().getById(pd.getRaceId());
        if (race == null) return;
        plugin.getMessageManager().sendRaw(player, "&6Chủng Tộc: &f" + race.getDisplayName());
        race.getDescription().forEach(player::sendMessage);
        plugin.getMessageManager().sendRaw(player, "&7Nội Tại: &f" + race.getPassiveName());
        plugin.getMessageManager().sendRaw(player, "&8  " + race.getPassiveDescription());
    }

    private void showElementInfo(Player player) {
        PlayerData pd = plugin.getPlayerDataManager().getData(player);
        if (pd == null) return;
        if (pd.getElementId() == null) {
            plugin.getMessageManager().sendRaw(player, "&cBạn chưa chọn nguyên tố! Dùng /tutienadmin setelement để chọn.");
            return;
        }
        var elem = plugin.getElementManager().getById(pd.getElementId());
        if (elem == null) return;
        plugin.getMessageManager().sendRaw(player, "&9Nguyên Tố: &f" + elem.getDisplayName());
        elem.getDescription().forEach(player::sendMessage);
        plugin.getMessageManager().sendRaw(player, "&7Kỹ Năng: &f" + elem.getSkillName()
                + " &8(Hồi chiêu: &e" + elem.getCooldown() + "s&8)");
        plugin.getMessageManager().sendRaw(player, "&8Kích hoạt: Sneak + Chuột Phải");
    }

    private void showSkillInfo(Player player) {
        var item = player.getInventory().getItemInMainHand();
        var weapon = plugin.getWeaponManager().getWeapon(item);
        if (weapon == null) {
            plugin.getMessageManager().sendRaw(player, "&cBạn không cầm vũ khí Tu Tiên nào.");
            return;
        }
        plugin.getMessageManager().sendRaw(player, "&bVũ Khí: &f" + weapon.getDisplayName());
        for (var skill : weapon.getSkills()) {
            plugin.getMessageManager().sendRaw(player, "&7- &f" + skill.getName()
                    + " &8[" + skill.getActivation() + "] &e" + skill.getCooldownSeconds() + "s");
        }
    }

    private void startTribulation(Player player) {
        plugin.getTribulationManager().startTribulation(player);
    }

    private void showHelp(Player player) {
        plugin.getMessageManager().sendList(player, "help.header", Map.of());
        plugin.getMessageManager().sendList(player, "help.commands", Map.of());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return List.of("info", "tu-luyen", "dut-pha", "race", "element", "skill", "help").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        return List.of();
    }
}
