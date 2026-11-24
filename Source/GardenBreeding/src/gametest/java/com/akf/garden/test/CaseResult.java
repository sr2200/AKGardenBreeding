package com.akf.garden.test;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of one automated check (the same form as AK Trade Expansion's test mod).
 *
 * @param name        short English name of the case
 * @param ok          whether the case passed
 * @param message     failure reason, or {@code null}
 * @param screenshots screenshot files taken by the case (paths relative to build/autotest)
 */
public record CaseResult(String name, boolean ok, String message, List<String> screenshots) {
	public CaseResult {
		screenshots = List.copyOf(screenshots);
	}

	/** Mutable builder used while a case runs. */
	public static final class Builder {
		private final String name;
		private final List<String> screenshots = new ArrayList<>();

		public Builder(String name) {
			this.name = name;
		}

		public String name() {
			return name;
		}

		public void screenshot(String path) {
			screenshots.add(path);
		}

		public CaseResult pass() {
			return new CaseResult(name, true, null, screenshots);
		}

		public CaseResult fail(Throwable error) {
			String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
			return new CaseResult(name, false, message, screenshots);
		}
	}
}
