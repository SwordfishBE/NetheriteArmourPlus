package net.netheritearmourplus.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.network.chat.Component;

/**
 * Optional Mod Menu integration. Cloth Config stays optional too.
 */
public final class NetheriteArmourPlusModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        if (!FabricLoader.getInstance().isModLoaded("cloth-config")) {
            return parent -> new AlertScreen(
                    () -> Minecraft.getInstance().setScreenAndShow(parent),
                    Component.literal("NetheriteArmourPlus Config"),
                    Component.literal("Install Cloth Config for Minecraft 26.4 to edit the configuration here. You can also edit config/netheritearmourplus.json and use /nap reload on the server."));
        }
        if (!hasCompatibleClothConfig()) {
            return parent -> new AlertScreen(
                    () -> Minecraft.getInstance().setScreenAndShow(parent),
                    Component.literal("NetheriteArmourPlus Config"),
                    Component.literal("The configuration menu requires Cloth Config for Minecraft 26.4. The installed older or unsupported version cannot render this screen safely. Until a compatible version is available, edit config/netheritearmourplus.json and use /nap reload on the server."));
        }

        return parent -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getCurrentServer() != null && !minecraft.hasSingleplayerServer()) {
                return new AlertScreen(
                        () -> minecraft.setScreenAndShow(parent),
                        Component.literal("NetheriteArmourPlus Config"),
                        Component.literal("NetheriteArmourPlus uses a server-side config. While connected to a multiplayer server, Mod Menu on your client cannot change the server's settings. Edit the server config directly or use this screen in singleplayer.")
                );
            }

            return NetheriteArmourPlusClothConfigScreen.create(parent);
        };
    }

    static boolean hasCompatibleClothConfig() {
        return FabricLoader.getInstance().getModContainer("cloth-config")
                .map(container -> isCompatibleClothConfigVersion(container.getMetadata().getVersion()))
                .orElse(false);
    }

    static boolean isCompatibleClothConfigVersion(Version version) {
        try {
            return VersionPredicate.parse(">=26.4-").test(version);
        } catch (VersionParsingException exception) {
            return false;
        }
    }
}
