package com.akf.garden.test.client;

import com.akf.garden.AkGarden;
import com.akf.garden.test.AutotestReport;
import com.akf.garden.test.CaseResult;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.List;

/**
 * Client game test (runClientGameTest, entrypoint "fabric-client-gametest"): a real client window. Fabric stops at the
 * first failing test, so this one test runs every case itself, records each result
 * (build/autotest/client-results.json) and fails at the end if any case failed.
 * System property {@code ak.autotest.variant=minimal} (runClientGameTestMinimal): the client without Mod Menu and YACL.
 * System property {@code ak.autotest.shots} (runClientGameTestShots, shots.bat): the download page screenshots instead
 * ({@link PostScreenshots}).
 */
public class ClientChecklistTests implements FabricClientGameTest {
	@FunctionalInterface
	interface Body {
		void run(ClientGameTestContext context, TestSingleplayerContext world, CaseResult.Builder result) throws Exception;
	}

	record ClientCase(String name, Body body) {
	}

	private static List<ClientCase> cases() {
		return List.of(
				new ClientCase("startup", (context, world, result) -> {
					if (!FabricLoader.getInstance().isModLoaded(AkGarden.MOD_ID)) throw new AssertionError("ak_garden is not loaded");
				}),
				// 設計書 8.3：YACL がある時は設定画面が開き、無い時（minimal）は Mod Menu のボタンが出ない
				new ClientCase("config-screen", (context, world, result) -> {
					boolean yacl = FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3");
					if (!yacl) return;
					context.setScreen(() -> com.akf.garden.client.config.ConfigScreen.create(null));
					context.waitTicks(2);
					String name = context.computeOnClient(client -> client.gui.screen() == null ? "none" : client.gui.screen().getClass().getName());
					if (name.equals("none")) throw new AssertionError("the config screen did not open");
					ClientScreenCases.configScreenshot(context, result);
				}),
				new ClientCase("almanac-screen-fits", (context, world, result) -> ClientScreenCases.almanac(context, result)),
				new ClientCase("almanac-scroll-bar", (context, world, result) -> ClientScreenCases.almanacScrollBar(context, result)),
				new ClientCase("other-screens-fit", (context, world, result) -> ClientScreenCases.otherScreens(context, world, result)),
				new ClientCase("block-screens-fit", (context, world, result) -> ClientScreenCases.blockScreens(context, world, result)));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		// shots.bat (runClientGameTestShots): only the screenshots for the download page, no cases.
		if (Boolean.getBoolean("ak.autotest.shots")) {
			PostScreenshots.run(context);
			return;
		}
		String variant = System.getProperty("ak.autotest.variant", "");
		List<CaseResult> results = new ArrayList<>();
		List<ClientCase> run = cases().stream().filter(c -> AutotestReport.selected(c.name())).toList();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			for (ClientCase c : run) {
				CaseResult.Builder result = new CaseResult.Builder(c.name());
				try {
					c.body().run(context, world, result);
					results.add(result.pass());
				} catch (Throwable t) {
					AutotestReport.LOGGER.error("Case {} failed", c.name(), t);
					results.add(result.fail(t));
				}
				context.setScreen(() -> null);
			}
		}
		AutotestReport.write(variant.isEmpty() ? "client" : "client-" + variant, results);
		long failed = results.stream().filter(r -> !r.ok()).count();
		if (failed > 0) throw new AssertionError(failed + " of " + results.size() + " client cases failed (see build/autotest/client-results.json)");
	}
}
