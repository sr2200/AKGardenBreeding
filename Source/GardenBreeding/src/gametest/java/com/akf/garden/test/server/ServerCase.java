package com.akf.garden.test.server;

import net.minecraft.gametest.framework.GameTestHelper;

/**
 * One server-side automated check.
 *
 * @param name short English name
 * @param body the check; throw to fail
 */
public record ServerCase(String name, Body body) {
	@FunctionalInterface
	public interface Body {
		void run(GameTestHelper helper) throws Exception;
	}
}
