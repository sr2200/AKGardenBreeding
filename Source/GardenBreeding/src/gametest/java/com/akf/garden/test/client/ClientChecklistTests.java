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
 */
public class ClientChecklistTests implements FabricClientGameTest {
	@FunctionalInterface
	interface Body {
		void run(ClientGameTestContext context, TestSingleplayerContext world) throws Exception;
	}

	record ClientCase(String name, Body body) {
	}

	private static List<ClientCase> cases() {
		return List.of(
				new ClientCase("startup", (context, world) -> {
					if (!FabricLoader.getInstance().isModLoaded(AkGarden.MOD_ID)) throw new AssertionError("ak_garden is not loaded");
				}));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		String variant = System.getProperty("ak.autotest.variant", "");
		List<CaseResult> results = new ArrayList<>();
		List<ClientCase> run = cases().stream().filter(c -> AutotestReport.selected(c.name())).toList();
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			for (ClientCase c : run) {
				CaseResult.Builder result = new CaseResult.Builder(c.name());
				try {
					c.body().run(context, world);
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
