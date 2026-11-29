package vn.kaiz.tutien.command;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import vn.kaiz.tutien.TuTienCore;
import vn.kaiz.tutien.player.PlayerData;
import vn.kaiz.tutien.realm.RealmData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class TuTienAdminCommand implements CommandExecutor, TabCompleter {

    private final TuTienCore plugin;

    public TuTienAdminCommand(TuTienCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("tutiencore.admin")) {
            plugin.getMessageManager().send(sender, "general.no-permission");
            return true;
        }

        if (args.length == 0) {
            sendAdminHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> doReload(sender);
            case "setrace" -> doSetRace(sender, args);
            case "setelement" -> doSetElement(sender, args);
            case "setrealm" -> doSetRealm(sender, args);
            case "addcultivation", "addcult" -> doAddCultivation(sender, args);
            case "removecultivation", "removecult" -> doRemoveCultivation(sender, args);
            case "reset" -> doReset(sender, args);
            case "giveweapon", "give" -> doGiveWeapon(sender, args);
            case "info" -> doInfo(sender, args);
            default -> plugin.getMessageManager().send(sender, "general.invalid-argument");
        }
        return true;
    }

    // ── Subcommands ───────────────────────────────────────────────────────────

    private void doReload(CommandSender sender) {
        plugin.reload();
        plugin.getMessageManager().send(sender, "general.reload-success");
    }

    private void doSetRace(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin setrace <player> <race>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        String raceId = args[2].toUpperCase();
        if (plugin.getRaceManager().getById(raceId) == null) {
            plugin.getMessageManager().sendRaw(sender, "&cTộc không tồn tại: &e" + raceId);
            return;
        }

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) { plugin.getMessageManager().send(sender, "player.not-initialized"); return; }

        pd.setRaceId(raceId);
        plugin.getRaceManager().applyRaceAttributes(target, pd);
        plugin.getMessageManager().send(sender, "race.admin-set",
                Map.of("player", target.getName(), "race", plugin.getRaceManager().getById(raceId).getDisplayName()));
        plugin.getMessageManager().send(target, "race.set-success",
                Map.of("race", plugin.getRaceManager().getById(raceId).getDisplayName()));
    }

    private void doSetElement(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin setelement <player> <element>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        String elemId = args[2].toUpperCase();
        if (plugin.getElementManager().getById(elemId) == null) {
            plugin.getMessageManager().sendRaw(sender, "&cNguyên tố không tồn tại: &e" + elemId);
            return;
        }

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) { plugin.getMessageManager().send(sender, "player.not-initialized"); return; }

        pd.setElementId(elemId);
        plugin.getMessageManager().send(sender, "element.admin-set",
                Map.of("player", target.getName(), "element", plugin.getElementManager().getById(elemId).getDisplayName()));
        plugin.getMessageManager().send(target, "element.set-success",
                Map.of("element", plugin.getElementManager().getById(elemId).getDisplayName()));
    }

    private void doSetRealm(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin setrealm <player> <realm>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        String realmId = args[2].toUpperCase();
        RealmData realm = plugin.getRealmManager().getById(realmId);
        if (realm == null) {
            plugin.getMessageManager().sendRaw(sender, "&cCảnh giới không tồn tại: &e" + realmId);
            return;
        }

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) { plugin.getMessageManager().send(sender, "player.not-initialized"); return; }

        pd.setRealmId(realmId);
        pd.setCultivation(0);
        pd.setCultivationMax(realm.getCultivationMax());
        plugin.getRealmManager().applyRealmAttributes(target, pd);

        plugin.getMessageManager().sendRaw(sender,
                "&aDã đặt cảnh giới của &e" + target.getName() + " &athành &b" + realm.getDisplayName());
        plugin.getMessageManager().send(target, "realm.current",
                Map.of("realm", realm.getDisplayName()));
    }

    private void doAddCultivation(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin addcultivation <player> <amount>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        long amount;
        try { amount = Long.parseLong(args[2]); }
        catch (NumberFormatException e) {
            plugin.getMessageManager().sendRaw(sender, "&cSố lượng không hợp lệ.");
            return;
        }

        plugin.getCultivationManager().addCultivation(target, amount);
        plugin.getMessageManager().sendRaw(sender,
                "&aDã thêm &b" + amount + " &atu vi cho &e" + target.getName());
    }

    private void doRemoveCultivation(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin removecultivation <player> <amount>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        long amount;
        try { amount = Long.parseLong(args[2]); }
        catch (NumberFormatException e) {
            plugin.getMessageManager().sendRaw(sender, "&cSố lượng không hợp lệ.");
            return;
        }

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) return;
        pd.setCultivation(Math.max(0, pd.getCultivation() - amount));
        plugin.getMessageManager().sendRaw(sender,
                "&aDã xóa &b" + amount + " &atu vi của &e" + target.getName());
    }

    private void doReset(CommandSender sender, String[] args) {
        if (args.length < 2) { usage(sender, "/tutienadmin reset <player>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) return;

        pd.setRealmId("LUYEN_KHI");
        pd.setCultivation(0);
        pd.setCultivationMax(10000);
        pd.setRaceId(null);
        pd.setElementId(null);
        pd.setAscended(false);
        pd.setLastBreakthroughTime(0);
        plugin.getRealmManager().applyRealmAttributes(target, pd);
        plugin.getRaceManager().applyRaceAttributes(target, pd);

        plugin.getMessageManager().sendRaw(sender, "&aDã reset dữ liệu của &e" + target.getName());
        plugin.getMessageManager().sendRaw(target, "&cDữ liệu tu tiên của bạn đã được reset bởi admin.");
    }

    private void doGiveWeapon(CommandSender sender, String[] args) {
        if (args.length < 3) { usage(sender, "/tutienadmin giveweapon <player> <weapon_id>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        String weaponId = args[2].toLowerCase();
        var weapon = plugin.getWeaponManager().getById(weaponId);
        if (weapon == null) {
            plugin.getMessageManager().sendRaw(sender, "&cVũ khí không tồn tại: &e" + weaponId);
            return;
        }

        var item = plugin.getWeaponManager().buildItem(weapon);
        target.getInventory().addItem(item);
        plugin.getMessageManager().send(sender, "weapon.admin-give",
                Map.of("weapon", weapon.getDisplayName(), "player", target.getName()));
        plugin.getMessageManager().send(target, "weapon.given",
                Map.of("weapon", weapon.getDisplayName()));
    }

    private void doInfo(CommandSender sender, String[] args) {
        if (args.length < 2) { usage(sender, "/tutienadmin info <player>"); return; }
        Player target = resolvePlayer(sender, args[1]);
        if (target == null) return;

        PlayerData pd = plugin.getPlayerDataManager().getData(target);
        if (pd == null) { plugin.getMessageManager().sendRaw(sender, "&cDữ liệu chưa được tải."); return; }

        RealmData realm = plugin.getRealmManager().getById(pd.getRealmId());
        plugin.getMessageManager().sendRaw(sender, "&b&l━━━ Admin Info: " + target.getName() + " ━━━");
        plugin.getMessageManager().sendRaw(sender, "&7UUID: &f" + pd.getUuid());
        plugin.getMessageManager().sendRaw(sender, "&7Cảnh Giới: &b" + (realm != null ? realm.getDisplayName() : pd.getRealmId()));
        plugin.getMessageManager().sendRaw(sender, "&7Tu Vi: &b" + pd.getCultivation() + "/" + pd.getCultivationMax());
        plugin.getMessageManager().sendRaw(sender, "&7Tộc: &b" + (pd.getRaceId() != null ? pd.getRaceId() : "Chưa chọn"));
        plugin.getMessageManager().sendRaw(sender, "&7Nguyên Tố: &b" + (pd.getElementId() != null ? pd.getElementId() : "Chưa chọn"));
        plugin.getMessageManager().sendRaw(sender, "&7Phi Thăng: &b" + (pd.isAscended() ? "Đã phi thăng" : "Chưa"));
        plugin.getMessageManager().sendRaw(sender, "&7Đang Tu Luyện: &b" + (pd.isCultivating() ? "Có" : "Không"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private Player resolvePlayer(CommandSender sender, String name) {
        Player target = Bukkit.getPlayer(name);
        if (target == null) {
            plugin.getMessageManager().send(sender, "general.player-not-found", Map.of("player", name));
        }
        return target;
    }

    private void usage(CommandSender sender, String usage) {
        plugin.getMessageManager().sendRaw(sender, "&cCách dùng: &e" + usage);
    }

    private void sendAdminHelp(CommandSender sender) {
        plugin.getMessageManager().sendRaw(sender, "&b&l━━━━━━ TuTienAdmin Help ━━━━━━");
        plugin.getMessageManager().sendRaw(sender, "&e/tta reload &7- Tải lại config");
        plugin.getMessageManager().sendRaw(sender, "&e/tta setrace <player> <race> &7- Đặt tộc");
        plugin.getMessageManager().sendRaw(sender, "&e/tta setelement <player> <element> &7- Đặt nguyên tố");
        plugin.getMessageManager().sendRaw(sender, "&e/tta setrealm <player> <realm> &7- Đặt cảnh giới");
        plugin.getMessageManager().sendRaw(sender, "&e/tta addcultivation <player> <amount> &7- Thêm tu vi");
        plugin.getMessageManager().sendRaw(sender, "&e/tta removecultivation <player> <amount> &7- Xóa tu vi");
        plugin.getMessageManager().sendRaw(sender, "&e/tta reset <player> &7- Reset dữ liệu");
        plugin.getMessageManager().sendRaw(sender, "&e/tta giveweapon <player> <id> &7- Trao vũ khí");
        plugin.getMessageManager().sendRaw(sender, "&e/tta info <player> &7- Xem thông tin");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("tutiencore.admin")) return List.of();

        if (args.length == 1) {
            return List.of("reload","setrace","setelement","setrealm",
                    "addcultivation","removecultivation","reset","giveweapon","info").stream()
                    .filter(s -> s.startsWith(args[0].toLowerCase())).collect(Collectors.toList());
        }

        if (args.length == 2) {
            // All subcommands that need a player name
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase()))
                    .collect(Collectors.toList());
        }

        if (args.length == 3) {
            switch (args[0].toLowerCase()) {
                case "setrace" -> {
                    return new ArrayList<>(plugin.getRaceManager().getAll()).stream()
                            .map(r -> r.getId())
                            .filter(r -> r.toLowerCase().startsWith(args[2].toLowerCase()))
                            .collect(Collectors.toList());
                }
                case "setelement" -> {
                    return new ArrayList<>(plugin.getElementManager().getAll()).stream()
                            .map(e -> e.getId())
                            .filter(e -> e.toLowerCase().startsWith(args[2].toLowerCase()))
                            .collect(Collectors.toList());
                }
                case "setrealm" -> {
                    return plugin.getRealmManager().getAllOrdered().stream()
                            .map(RealmData::getId)
                            .filter(r -> r.toLowerCase().startsWith(args[2].toLowerCase()))
                            .collect(Collectors.toList());
                }
                case "giveweapon", "give" -> {
                    return new ArrayList<>(plugin.getWeaponManager().getAllWeapons()).stream()
                            .map(w -> w.getId())
                            .filter(w -> w.toLowerCase().startsWith(args[2].toLowerCase()))
                            .collect(Collectors.toList());
                }
            }
        }

        return List.of();
    }
}
