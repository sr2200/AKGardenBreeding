package com.akf.garden.test.server;

import com.akf.garden.test.AutotestReport;
import com.akf.garden.test.CaseResult;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Server game test (runGameTest, entrypoint "fabric-gametest"). One game test runs every {@link ServerCases} case in
 * turn and writes the results to build/autotest/server-results.json.
 */
public class ServerChecklistTests {
	@GameTest(maxTicks = 20000, skyAccess = true)
	public void checklist(GameTestHelper helper) {
		List<ServerCase> cases = ServerCases.all().stream().filter(c -> AutotestReport.selected(c.name())).toList();
		new Runner(helper, cases).next();
	}

	private static final class Runner {
		private final GameTestHelper helper;
		private final List<ServerCase> cases;
		private final List<CaseResult> results = new ArrayList<>();
		private int index;

		Runner(GameTestHelper helper, List<ServerCase> cases) {
			this.helper = helper;
			this.cases = cases;
		}

		void next() {
			if (index >= cases.size()) {
				finish();
				return;
			}
			ServerCase c = cases.get(index++);
			CaseResult.Builder result = new CaseResult.Builder(c.name());
			helper.runAfterDelay(1, () -> {
				try {
					c.body().run(helper);
					results.add(result.pass());
				} catch (Throwable t) {
					AutotestReport.LOGGER.error("Case {} failed", c.name(), t);
					results.add(result.fail(t));
				}
				helper.runAfterDelay(2, this::next);
			});
		}

		private void finish() {
			AutotestReport.write("server", results);
			long failed = results.stream().filter(r -> !r.ok()).count();
			if (failed > 0) {
				helper.fail(failed + " of " + results.size() + " cases failed (see build/autotest/server-results.json)");
			} else {
				helper.succeed();
			}
		}
	}
}
