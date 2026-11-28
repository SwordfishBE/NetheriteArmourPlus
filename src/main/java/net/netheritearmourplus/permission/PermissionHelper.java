package net.netheritearmourplus.permission;

import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.netheritearmourplus.config.NapConfig;
import net.netheritearmourplus.effect.NapEffectType;

/**
 * Resolves whether a player is allowed to use a specific effect.
 */
public final class PermissionHelper {

    public static final PermissionCheck GAMEMASTER_ACCESS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER);
    private static final boolean LUCKPERMS_AVAILABLE = FabricLoader.getInstance().isModLoaded("luckperms");

    private PermissionHelper() {
    }

    public static boolean isLuckPermsAvailable() {
        return LUCKPERMS_AVAILABLE;
    }

    public static boolean isUsingLuckPerms(NapConfig config) {
        return config.isUseLuckPerms() && LUCKPERMS_AVAILABLE;
    }

    public static boolean canUseEffect(ServerPlayer player, NapConfig config, NapEffectType effect) {
        if (isUsingLuckPerms(config)) {
            return hasEffectPermission(player, effect);
        }

        return GAMEMASTER_ACCESS.check(player.permissions());
    }

    static boolean hasEffectPermission(ServerPlayer player, NapEffectType effect) {
        // LuckPerms maps namespace:path to the existing namespace.path node.
        return ((PermissionContextOwner) player).checkPermission(effect.permissionId(), false);
    }
}
