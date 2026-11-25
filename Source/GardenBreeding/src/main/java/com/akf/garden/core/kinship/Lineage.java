package com.akf.garden.core.kinship;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 家系の印と割合（設計書 4.7.3）：どの野生の花から来たか。子は両親の家系を半分ずつ受け継ぎ、多い順に
 * {@link #MAX} まで覚える（それより少ない家系は落とすので、割合の合計は 1 より少ないことがある）。
 * 血の近さには使わない（家系図の表示と、進捗「砂漠の花を雪原で咲かせる」の判定に使う）。
 */
public record Lineage(List<Entry> entries) {
	public static final int MAX = 8;
	public static final Lineage NONE = new Lineage(List.of());

	/**
	 * 家系1つ。
	 *
	 * @param id    家系の印（野生の花を掘った時に付く数）
	 * @param biome もとの野生の花のバイオーム（例 {@code minecraft:desert}）
	 * @param share 割合（0〜1）
	 */
	public record Entry(long id, String biome, double share) {
		public Entry {
			if (biome == null) biome = "";
			share = Double.isNaN(share) ? 0 : Math.max(0, Math.min(1, share));
		}
	}

	public Lineage {
		entries = entries == null ? List.of() : List.copyOf(entries);
	}

	/** 野生の花から取った株の家系（1つだけ、割合 1）。 */
	public static Lineage wild(long id, String biome) {
		return new Lineage(List.of(new Entry(id, biome, 1.0)));
	}

	/** 子の家系：両親の割合を半分ずつ足し、多い順に {@link #MAX} まで残す。 */
	public static Lineage child(Lineage father, Lineage mother) {
		return mix(java.util.Arrays.asList(father, mother));
	}

	/** 何株かの家系を同じ割合で混ぜる（苗床に入れた親、設計書 5.1.3）。2株なら {@link #child} と同じ。 */
	public static Lineage mix(List<Lineage> parents) {
		Map<Long, Entry> merged = new LinkedHashMap<>();
		int n = parents.size();
		for (Lineage parent : parents) {
			if (parent == null) continue;
			for (Entry e : parent.entries) {
				merged.merge(e.id, new Entry(e.id, e.biome, e.share / n),
						(x, y) -> new Entry(x.id, x.biome, x.share + y.share));
			}
		}
		List<Entry> list = new ArrayList<>(merged.values());
		list.sort(Comparator.comparingDouble(Entry::share).reversed().thenComparingLong(Entry::id));
		return new Lineage(list.size() > MAX ? list.subList(0, MAX) : list);
	}

	public boolean isEmpty() {
		return entries.isEmpty();
	}

	/** そのバイオームから来た家系の割合の合計。 */
	public double shareOf(String biome) {
		double sum = 0;
		for (Entry e : entries) {
			if (e.biome.equals(biome)) sum += e.share;
		}
		return sum;
	}

	/** バイオームごとの割合（多い順）。家系図の「砂漠の野生の花 50%」の表示に使う。 */
	public Map<String, Double> byBiome() {
		Map<String, Double> out = new LinkedHashMap<>();
		for (Entry e : entries) out.merge(e.biome, e.share, Double::sum);
		List<Map.Entry<String, Double>> list = new ArrayList<>(out.entrySet());
		list.sort(Map.Entry.<String, Double>comparingByValue().reversed());
		Map<String, Double> sorted = new LinkedHashMap<>();
		for (Map.Entry<String, Double> e : list) sorted.put(e.getKey(), e.getValue());
		return sorted;
	}
}
