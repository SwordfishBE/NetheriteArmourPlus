package net.netheritearmourplus.permission;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionEvents;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.netheritearmourplus.NetheriteArmourPlus;
import net.netheritearmourplus.effect.NapEffectType;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public final class NapPermissionGameTests {
    @GameTest
    public void restrictedCommandsKeepTheirAccessRules(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var players = helper.getLevel().getServer().getPlayerList();
        var config = NetheriteArmourPlus.getConfig();
        var preferences = NetheriteArmourPlus.getPreferenceManager();
        var playerId = player.getUUID();
        try {
            var source = player.createCommandSourceStack();
            helper.assertTrue(run(source, "reload") == 0, "Non-operator must not reload");
            helper.assertTrue(NetheriteArmourPlus.getConfig() == config, "Denied reload must leave config intact");
            helper.assertTrue(run(source, "speed1 true") == 0, "Non-operator must not enable effects");
            helper.assertTrue(preferences.getEnabledEffects(playerId).isEmpty(), "Denied command must not save preferences");

            players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.MODERATOR), Optional.empty());
            source = player.createCommandSourceStack();
            helper.assertTrue(run(source, "reload") == 0, "Moderator alone must not reload");
            helper.assertTrue(run(source, "speed1 true") == 0, "Moderator alone must not enable effects");

            players.op(player.nameAndId(), Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
            source = player.createCommandSourceStack();
            helper.assertTrue(run(source, "reload") == 1, "Gamemaster must be able to reload");
            helper.assertTrue(NetheriteArmourPlus.getConfig() != config, "Allowed reload must load config");
            helper.assertTrue(run(source, "speed1 true") == 1, "Gamemaster must be able to enable effects");
            helper.assertTrue(preferences.getEnabledEffects(playerId).contains(NapEffectType.SPEED_1), "Enable must save preference");
            helper.assertTrue(run(source, "speed1 false") == 1, "Gamemaster must be able to disable effects");
            helper.assertTrue(preferences.getEnabledEffects(playerId).isEmpty(), "Disable must clear preference");
            helper.assertTrue(run(source, "speed1 invalid") == 0, "Invalid boolean must be rejected");

            run(source, "speed1 true");
            players.deop(player.nameAndId());
            source = player.createCommandSourceStack();
            helper.assertTrue(run(source, "list") == 1, "List must remain public");
            helper.assertTrue(run(source, "clear") == 1, "Clear must remain public");
            helper.assertTrue(preferences.getEnabledEffects(playerId).isEmpty(), "Clear must remove preferences");
        } finally {
            players.deop(player.nameAndId());
            preferences.clear(playerId);
        }
        helper.succeed();
    }

    @GameTest
    public void fabricProviderKeepsExistingNodesAndDeniesByDefault(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var playerId = player.getUUID();
        var expectedNode = new AtomicReference<String>();
        var decision = new AtomicReference<Boolean>();
        PermissionEvents.ON_REQUEST.register(new PermissionEvents.OnRequest() {
            @Override
            public <T> T handlePermissionRequest(PermissionContext context, PermissionNode<T> node) {
                Boolean value = decision.get();
                return value != null && playerId.equals(context.uuid()) && node.key().toString().equals(expectedNode.get())
                        ? node.cast(value) : null;
            }
        });
        try {
            for (NapEffectType effect : NapEffectType.values()) {
                String name = "effect." + effect.commandName();
                helper.assertTrue(effect.permissionNode().equals("netheritearmourplus." + name), "LuckPerms node changed: " + effect);
                expectedNode.set("netheritearmourplus:" + name);
                decision.set(null);
                helper.assertTrue(!PermissionHelper.hasEffectPermission(player, effect), "Undefined permission must deny: " + effect);
                decision.set(true);
                helper.assertTrue(PermissionHelper.hasEffectPermission(player, effect), "Provider grant must allow: " + effect);
                decision.set(false);
                helper.assertTrue(!PermissionHelper.hasEffectPermission(player, effect), "Provider denial must deny: " + effect);
            }
        } finally {
            expectedNode.set(null);
            decision.set(null);
        }
        helper.succeed();
    }

    private static int run(CommandSourceStack source, String command) {
        int[] result = {0};
        source.getServer().getCommands().performPrefixedCommand(source.withCallback((success, value) -> {
            if (success) {
                result[0] = value;
            }
        }), "nap " + command);
        return result[0];
    }
}
