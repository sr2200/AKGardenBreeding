package com.akf.garden.data;

import com.akf.garden.breeding.WildFlowers;
import com.akf.garden.core.appearance.ColorMap;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.genome.GeneKind;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 設計書 4.4.3・9章：Mod に入れて配るデータパック（{@code data/ak_garden/ak_garden/{variety,theme,wild}}）。
 * 全部のファイルが読めるか、名前の言語ファイルのキーがあるか、野生の花が名前付き品種の見た目にならないか
 * （{@code tools/data/wildcheck.js} と同じ確かめ。ビルドのたびに見る）。
 */
class BundledDataTest {
	private static final String DATA = "/data/ak_garden/ak_garden/";

	@BeforeAll
	static void boot() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	/** フォルダの JSON をファイル名（拡張子なし）の順に読む。 */
	private static <T> Map<String, T> readAll(String folder, Codec<T> codec) throws IOException, URISyntaxException {
		URL url = BundledDataTest.class.getResource(DATA + folder);
		assertNotNull(url, folder + " is missing");
		Map<String, T> out = new LinkedHashMap<>();
		List<String> errors = new ArrayList<>();
		try (Stream<Path> files = Files.list(Path.of(url.toURI()))) {
			for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
				String id = file.getFileName().toString().replaceFirst("\\.json$", "");
				DataResult<T> result = codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(file)));
				result.result().ifPresentOrElse(v -> out.put(id, v),
						() -> errors.add(folder + "/" + id + ": " + result.error().map(Object::toString).orElse("")));
			}
		}
		assertTrue(errors.isEmpty(), String.join("\n", errors));
		assertFalse(out.isEmpty(), folder + " has no files");
		return out;
	}

	@Test
	void everyVarietyFileReads() throws Exception {
		readAll("variety", NamedVarieties.Definition.CODEC);
	}

	@Test
	void everyThemeFileReads() throws Exception {
		Map<String, ShowThemes.Definition> themes = readAll("theme", ShowThemes.Definition.CODEC);
		for (Map.Entry<String, ShowThemes.Definition> e : themes.entrySet()) {
			int d = e.getValue().difficulty();
			assertTrue(d >= 1 && d <= 3, e.getKey() + ": difficulty " + d);
		}
		// 第1回から選べるお題（難しさ 1）が2つ以上ある（前の回と同じお題は避けるので）
		assertTrue(themes.values().stream().filter(t -> t.difficulty() <= 1).count() >= 2, "too few easy themes");
	}

	@Test
	void everyWildFileReads() throws Exception {
		Map<String, WildFlowers.Definition> wild = readAll("wild", WildFlowers.Definition.CODEC);
		Map<String, String> blockOwner = new HashMap<>();
		for (Map.Entry<String, WildFlowers.Definition> e : wild.entrySet()) {
			assertFalse(e.getValue().blocks().isEmpty(), e.getKey() + " has no blocks");
			for (var block : e.getValue().blocks()) {
				String before = blockOwner.put(block.toString(), e.getKey());
				assertNull(before, block + " is in both " + before + " and " + e.getKey());
			}
		}
	}

	/** 名前付き品種のキーは重ならない（重なると、どちらの名前になるかが読む順で変わる）。 */
	@Test
	void varietyKeysAreUnique() throws Exception {
		Map<String, String> seen = new HashMap<>();
		for (Map.Entry<String, NamedVarieties.Definition> e : readAll("variety", NamedVarieties.Definition.CODEC).entrySet()) {
			String key = e.getValue().key().toString() + " " + e.getValue().condition();
			String before = seen.put(key, e.getKey());
			assertNull(before, e.getKey() + " has the same key and condition as " + before + ": " + key);
		}
	}

	/** 名前の {@code translate} のキーが、ja_jp と en_us の両方にある。 */
	@Test
	void namesAreTranslated() throws Exception {
		JsonObject ja = LanguageFilesTest.lang("ja_jp");
		JsonObject en = LanguageFilesTest.lang("en_us");
		List<String> missing = new ArrayList<>();
		Map<String, Component> names = new LinkedHashMap<>();
		readAll("variety", NamedVarieties.Definition.CODEC).forEach((id, d) -> names.put("variety/" + id, d.name()));
		readAll("theme", ShowThemes.Definition.CODEC).forEach((id, d) -> names.put("theme/" + id, d.name()));
		for (Map.Entry<String, Component> e : names.entrySet()) {
			if (!(e.getValue().getContents() instanceof TranslatableContents t)) continue;
			if (!ja.has(t.getKey()) || !en.has(t.getKey())) missing.add(e.getKey() + " → " + t.getKey());
		}
		assertTrue(missing.isEmpty(), "translation keys missing: " + missing);
	}

	/**
	 * 野生の花を掘って咲かせた時になりうる見た目（もう1組の強い遺伝子は弱いものに替わりうる、大きさは半々で決まる、
	 * 咲いた時の適合度で大きさが1段上下する）が、名前付き品種のキーに当てはまらない（設計書 4.4.3）。
	 */
	@Test
	void noWildFlowerLooksLikeANamedVariety() throws Exception {
		Map<String, NamedVarieties.Definition> varieties = readAll("variety", NamedVarieties.Definition.CODEC);
		List<String> overlaps = new ArrayList<>();
		for (Map.Entry<String, WildFlowers.Definition> w : readAll("wild", WildFlowers.Definition.CODEC).entrySet()) {
			for (VarietyKey look : wildLooks(w.getValue())) {
				for (Map.Entry<String, NamedVarieties.Definition> v : varieties.entrySet()) {
					if (v.getValue().key().matches(look)) overlaps.add("wild " + w.getKey() + " can look like " + v.getKey() + ": " + look);
				}
			}
		}
		assertTrue(overlaps.isEmpty(), String.join("\n", overlaps));
	}

	/** 野生の花がなりうる見た目の全部（{@link com.akf.garden.core.genome.WildGenes} の見た目の決め方）。 */
	static Set<VarietyKey> wildLooks(WildFlowers.Definition wild) {
		Haplotype base = wild.genes();
		List<List<Integer>> choices = new ArrayList<>();
		List<Locus> loci = new ArrayList<>();
		for (Locus locus : Locus.values()) {
			if (locus == Locus.SIZE1 || locus == Locus.SIZE2) {
				loci.add(locus);
				choices.add(List.of(0, 1));
			} else if (locus.kind() == GeneKind.BINARY && locus != Locus.DEPTH && base.get(locus) == 1) {
				loci.add(locus);
				choices.add(List.of(1, 0));
			}
		}
		Set<VarietyKey> looks = new LinkedHashSet<>();
		int combos = 1 << loci.size();
		for (int mask = 0; mask < combos; mask++) {
			Haplotype.Builder other = new Haplotype.Builder(base);
			for (int i = 0; i < loci.size(); i++) other.set(loci.get(i), choices.get(i).get(mask >> i & 1));
			Phenotype look = Phenotype.of(new Genome(base, other.build()));
			int size = look.size().ordinal();
			for (int step = -1; step <= 1; step++) {
				Size s = Size.values()[Math.max(0, Math.min(Size.values().length - 1, size + step))];
				looks.add(VarietyKey.of(wild.strain(), look.withSize(s), ColorMap.DEFAULT));
			}
		}
		return looks;
	}
}
