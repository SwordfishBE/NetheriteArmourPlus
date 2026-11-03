package net.netheritearmourplus.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.Version;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.TitleScreen;

/** This entrypoint deliberately has no references to optional Cloth Config classes. */
public final class ClothConfigNoticeClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try {
            for (String version : new String[]{"26.3.159", "26.1.154", "unknown"}) {
                if (NetheriteArmourPlusModMenuIntegration.isCompatibleClothConfigVersion(Version.parse(version))) {
                    throw new AssertionError("Unsupported Cloth Config version accepted: " + version);
                }
            }
            for (String version : new String[]{"26.4.0", "26.4.1", "26.4.0-alpha.1"}) {
                if (!NetheriteArmourPlusModMenuIntegration.isCompatibleClothConfigVersion(Version.parse(version))) {
                    throw new AssertionError("Compatible Cloth Config version rejected: " + version);
                }
            }
        } catch (net.fabricmc.loader.api.VersionParsingException exception) {
            throw new AssertionError(exception);
        }
        context.runOnClient(client -> {
            if (NetheriteArmourPlusModMenuIntegration.hasCompatibleClothConfig()) {
                throw new AssertionError("Run this notice test with old Cloth Config or -PwithoutCloth");
            }
            var parent = new TitleScreen();
            var screen = new NetheriteArmourPlusModMenuIntegration().getModConfigScreenFactory().create(parent);
            if (!(screen instanceof AlertScreen)) {
                throw new AssertionError("Missing or unsupported Cloth Config must show an AlertScreen");
            }
            client.setScreenAndShow(screen);
        });
        context.waitTicks(3);
        context.takeScreenshot("cloth-config-notice");
        context.setScreen(TitleScreen::new);
    }
}
