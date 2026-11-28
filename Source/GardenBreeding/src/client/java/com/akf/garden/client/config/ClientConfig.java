package com.akf.garden.client.config;

import com.akf.garden.AkGarden;
import com.akf.garden.network.ClientPrefsC2S;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * クライアントだけの設定（設計書 8.4）：{@code config/ak_garden-client.json}。自分の画面だけに効くので、ほかの人のサーバーに
 * つないでいても変えられる。虫めがねの出し先と遺伝子の見せ方はサーバーが文を作るので、つないだ時と変えた時に送る（{@link ClientPrefsC2S}）。
 */
public final class ClientConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** 知らせ（{@code notify}）。 */
	public boolean overlay = true;
	public boolean chat = true;
	public boolean sound = true;
	/** 表示（{@code display}）。 */
	public boolean shelfCloseness = true;
	/** 虫めがねの結果を画面の下に短く出す（{@code magnifier_output: overlay}）。{@code false} なら会話の欄（{@code chat}）。 */
	public boolean magnifierOverlay = false;
	/** 遺伝子を言葉で見せる（{@code gene_notation: words}）。{@code false} なら記号（{@code symbols}）。 */
	public boolean geneWords = false;

	private static volatile ClientConfig current = new ClientConfig();

	private record Notify(boolean overlay, boolean chat, boolean sound) {
		static final Codec<Notify> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.fieldOf("overlay").orElse(true).forGetter(Notify::overlay),
				Codec.BOOL.fieldOf("chat").orElse(true).forGetter(Notify::chat),
				Codec.BOOL.fieldOf("sound").orElse(true).forGetter(Notify::sound)
		).apply(i, Notify::new));
	}

	private static Codec<Boolean> choice(String whenFalse, String whenTrue) {
		return Codec.STRING.comapFlatMap(s -> s.equals(whenTrue) ? DataResult.success(true)
				: s.equals(whenFalse) ? DataResult.success(false) : DataResult.error(() -> "Expected " + whenFalse + " or " + whenTrue + ": " + s),
				b -> b ? whenTrue : whenFalse);
	}

	private record Display(boolean shelfCloseness, boolean magnifierOverlay, boolean geneWords) {
		static final Codec<Display> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.fieldOf("shelf_closeness").orElse(true).forGetter(Display::shelfCloseness),
				choice("chat", "overlay").fieldOf("magnifier_output").orElse(false).forGetter(Display::magnifierOverlay),
				choice("symbols", "words").fieldOf("gene_notation").orElse(false).forGetter(Display::geneWords)
		).apply(i, Display::new));
	}

	public static final Codec<ClientConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
			Notify.CODEC.fieldOf("notify").orElse(new Notify(true, true, true)).forGetter(c -> new Notify(c.overlay, c.chat, c.sound)),
			Display.CODEC.fieldOf("display").orElse(new Display(true, false, false))
					.forGetter(c -> new Display(c.shelfCloseness, c.magnifierOverlay, c.geneWords))
	).apply(i, (n, d) -> {
		ClientConfig c = new ClientConfig();
		c.overlay = n.overlay();
		c.chat = n.chat();
		c.sound = n.sound();
		c.shelfCloseness = d.shelfCloseness();
		c.magnifierOverlay = d.magnifierOverlay();
		c.geneWords = d.geneWords();
		return c;
	}));

	public static ClientConfig get() {
		return current;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(AkGarden.MOD_ID + "-client.json");
	}

	/** ファイルを読む（無ければ既定の値で作る。壊れていれば既定の値）。 */
	public static ClientConfig load() {
		Path file = path();
		ClientConfig config = new ClientConfig();
		if (Files.exists(file)) {
			try {
				config = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)))
						.resultOrPartial(e -> AkGarden.LOGGER.error("client config: {} in {}", e, file)).orElseGet(ClientConfig::new);
			} catch (IOException | RuntimeException e) {
				AkGarden.LOGGER.error("Could not read {}, using defaults", file, e);
			}
		} else {
			write(config);
		}
		current = config;
		return config;
	}

	/** 写し（設定画面は写しを書きかえる）。 */
	public ClientConfig copy() {
		return CODEC.parse(JsonOps.INSTANCE, CODEC.encodeStart(JsonOps.INSTANCE, this).getOrThrow()).getOrThrow();
	}

	/** 保存して使い、つないでいればサーバーに伝える。 */
	public static void save(ClientConfig config) {
		write(config);
		current = config;
		sendPrefs();
	}

	private static void write(ClientConfig config) {
		Path file = path();
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(CODEC.encodeStart(JsonOps.INSTANCE, config).getOrThrow()));
		} catch (IOException | RuntimeException e) {
			AkGarden.LOGGER.error("Could not write {}", file, e);
		}
	}

	/** サーバーが文を作るのに要る分を送る（この Mod の入ったサーバーにつないでいる時だけ）。 */
	public static void sendPrefs() {
		if (ClientPlayNetworking.canSend(ClientPrefsC2S.TYPE)) {
			ClientConfig c = current;
			ClientPlayNetworking.send(new ClientPrefsC2S(c.magnifierOverlay, c.geneWords));
		}
	}
}
