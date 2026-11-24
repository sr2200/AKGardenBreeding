package com.akf.garden.test;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Writes the results of one run (server or client) to build/autotest/&lt;side&gt;-results.json. The run directories
 * are build/run/gameTest and build/run/clientGameTest.
 */
public final class AutotestReport {
	public static final Logger LOGGER = LoggerFactory.getLogger("AKGardenBreeding/autotest");

	private AutotestReport() {
	}

	/** build/autotest (the parent of the run directories is build/run). */
	public static Path directory() {
		return FabricLoader.getInstance().getGameDir().toAbsolutePath().normalize().getParent().getParent().resolve("autotest");
	}

	/** Cases whose name contains one of the words of system property {@code ak.autotest.only} (all when unset). */
	public static boolean selected(String name) {
		String only = System.getProperty("ak.autotest.only");
		if (only == null || only.isBlank()) return true;
		for (String word : only.split("[,+]")) {
			String w = word.trim();
			if (!w.isEmpty() && name.contains(w)) return true;
		}
		return false;
	}

	public static void write(String side, List<CaseResult> results) {
		JsonObject root = new JsonObject();
		root.addProperty("side", side);
		root.addProperty("version", FabricLoader.getInstance().getModContainer("ak_garden")
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?"));
		root.addProperty("finished", OffsetDateTime.now().toString());
		JsonArray cases = new JsonArray();
		for (CaseResult r : results) {
			JsonObject c = new JsonObject();
			c.addProperty("name", r.name());
			c.addProperty("ok", r.ok());
			if (r.message() != null) c.addProperty("message", r.message());
			JsonArray shots = new JsonArray();
			r.screenshots().forEach(shots::add);
			c.add("screenshots", shots);
			cases.add(c);
		}
		root.add("cases", cases);
		Path file = directory().resolve(side + "-results.json");
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new RuntimeException("Could not write " + file, e);
		}
		// The run directory is deleted by the next game test run: keep this run's log with its results.
		Path log = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("latest.log");
		try {
			if (Files.exists(log)) Files.copy(log, directory().resolve(side + ".log"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			LOGGER.warn("Could not copy {}", log, e);
		}
		long failed = results.stream().filter(r -> !r.ok()).count();
		LOGGER.info("Autotest {}: {} cases, {} failed. Results: {}", side, results.size(), failed, file);
		for (CaseResult r : results) {
			if (!r.ok()) LOGGER.error("FAILED {}: {}", r.name(), r.message());
		}
	}
}
