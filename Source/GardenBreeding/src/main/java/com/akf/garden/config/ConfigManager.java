package com.akf.garden.config;

import com.akf.garden.AkGarden;
import com.akf.garden.breeding.GardenRules;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * {@code config/ak_garden.json}（設計書 8.1）の読み書きと、遊びの決まり（{@link GardenRules}）への反映。
 */
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private static volatile GardenConfig current = GardenConfig.defaults();

	private ConfigManager() {
	}

	/** 使っている設定（ファイルから読んだもの。ほかの人のサーバーにつないでいる時は、送られてきた値を重ねたもの）。 */
	public static GardenConfig get() {
		return current;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(AkGarden.MOD_ID + ".json");
	}

	/** ファイルを読み（無ければ既定の値で作る）、使う設定にする。 */
	public static GardenConfig load() {
		GardenConfig config = read(path());
		apply(config);
		return config;
	}

	/** 設定ファイルを読んで範囲を直す。無い・壊れている時は既定の値。 */
	public static GardenConfig read(Path file) {
		if (!Files.exists(file)) {
			GardenConfig defaults = GardenConfig.defaults();
			write(file, defaults);
			AkGarden.LOGGER.info("Created {}", file);
			return defaults;
		}
		try {
			JsonElement json = JsonParser.parseString(Files.readString(file));
			return parse(json, file.toString());
		} catch (IOException | RuntimeException e) {
			AkGarden.LOGGER.error("Could not read {}, using defaults", file, e);
			return GardenConfig.defaults();
		}
	}

	/** JSON から設定を作る（読めない部分は既定の値。範囲は直す）。 */
	public static GardenConfig parse(JsonElement json, String source) {
		return GardenConfig.CODEC.parse(JsonOps.INSTANCE, json)
				.resultOrPartial(error -> AkGarden.LOGGER.error("config: {} in {}", error, source))
				.orElseGet(GardenConfig::defaults)
				.clamp();
	}

	public static JsonElement toJson(GardenConfig config) {
		return GardenConfig.CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow();
	}

	public static void write(Path file, GardenConfig config) {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(toJson(config)));
		} catch (IOException | RuntimeException e) {
			AkGarden.LOGGER.error("Could not write {}", file, e);
		}
	}

	/** 範囲を直して保存し、使う設定にする（設定画面）。 */
	public static void save(GardenConfig config) {
		config.clamp();
		write(path(), config);
		apply(config);
	}

	/** {@code config} を使う設定にし、遊びの決まりに移す。 */
	public static void apply(GardenConfig config) {
		current = config;
		GardenRules.apply(config);
	}

	/** Codec を通した写し（設定画面は写しを書きかえる）。 */
	public static GardenConfig copy(GardenConfig config) {
		return GardenConfig.CODEC.parse(JsonOps.INSTANCE, toJson(config)).getOrThrow();
	}
}
