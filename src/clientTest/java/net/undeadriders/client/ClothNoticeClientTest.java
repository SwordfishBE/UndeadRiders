package net.undeadriders.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.TitleScreen;

/** Deliberately contains no Cloth imports so the missing-library path loads independently. */
public class ClothNoticeClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        boolean installed = FabricLoader.getInstance().isModLoaded("cloth-config");
        context.runOnClient(client -> {
            if (UndeadRidersModMenuIntegration.hasCompatibleClothConfig()) {
                throw new AssertionError("This fixture requires missing or older Cloth Config");
            }
            var parent = new TitleScreen();
            var screen = new UndeadRidersModMenuIntegration().getModConfigScreenFactory().create(parent);
            if (!(screen instanceof AlertScreen)) throw new AssertionError("Expected a safe Cloth Config notice");
            client.setScreenAndShow(screen);
        });
        context.waitTicks(5);
        context.takeScreenshot(installed ? "undeadriders-cloth-outdated" : "undeadriders-cloth-missing");
        context.runOnClient(client -> {
            client.gui.screen().onClose();
            if (!(client.gui.screen() instanceof TitleScreen)) throw new AssertionError("Notice must return to its parent");
        });
        context.waitTicks(2);
    }
}
