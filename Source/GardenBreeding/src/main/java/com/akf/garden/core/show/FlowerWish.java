package com.akf.garden.core.show;

import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.genome.Genome;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 村人の依頼のお題（設計書 11.4）：「寒さに強い赤い八重のチューリップの株」のような、ほしい株の姿。系統と色は必ず決め、
 * 八重・大輪・覆輪・強い適応は、決めた時だけ条件になる。依頼と一緒に文字（{@link #format()}）で保存する。
 *
 * @param strain     系統（花の系統だけ）
 * @param color      色の名前（{@code ColorMap} の名前）
 * @param doubled    八重がほしい
 * @param large      大輪がほしい（遺伝子の大きさ。咲いた時の大きさではない）
 * @param picotee    覆輪がほしい
 * @param adaptation 強くてほしい適応（2組の足し算が {@link #STRONG} 以上）。無ければ {@code null}
 */
public record FlowerWish(String strain, String color, boolean doubled, boolean large, boolean picotee, Adaptation adaptation) {
	/** 「強い」とみなす適応の遺伝子の足し算（0〜6）。 */
	public static final int STRONG = 4;
	/** 八重・大輪・覆輪のそれぞれが条件になる確率。 */
	public static final double TRAIT_CHANCE = 0.3;
	/** 適応が条件になる確率（村の土地に合う適応があれば、それを選ぶ）。 */
	public static final double ADAPTATION_CHANCE = 0.5;
	/** 株1つの基準の値段（銅貨。市場の「株（どれでも）」と同じ、設計書 11.3）。 */
	public static final double PLANT_PRICE = 12;
	/** 依頼の品は決まった姿なので、値打ちを上げる倍率。 */
	public static final double WISH_BONUS = 1.5;
	/** 適応も条件にした時の、さらに上げる倍率。 */
	public static final double ADAPTATION_BONUS = 1.5;

	/**
	 * 新しいお題。
	 *
	 * @param strains   選べる系統
	 * @param colors    選べる色
	 * @param preferred 村の土地に合う適応（空なら、適応を条件にする時はどれでも）
	 */
	public static FlowerWish random(List<String> strains, List<String> colors, List<Adaptation> preferred, RandomGenerator random) {
		if (strains.isEmpty() || colors.isEmpty()) throw new IllegalArgumentException("Need strains and colors");
		String strain = strains.get(random.nextInt(strains.size()));
		String color = colors.get(random.nextInt(colors.size()));
		boolean doubled = random.nextDouble() < TRAIT_CHANCE;
		boolean large = random.nextDouble() < TRAIT_CHANCE;
		boolean picotee = random.nextDouble() < TRAIT_CHANCE;
		Adaptation adaptation = null;
		if (random.nextDouble() < ADAPTATION_CHANCE) {
			List<Adaptation> pool = preferred.isEmpty() ? List.of(Adaptation.values()) : preferred;
			adaptation = pool.get(random.nextInt(pool.size()));
		}
		return new FlowerWish(strain, color, doubled, large, picotee, adaptation);
	}

	/**
	 * その株がお題に合うか。
	 *
	 * @param strain 株の系統
	 * @param color  株の色の名前（遺伝子の見た目から）
	 */
	public boolean accepts(String strain, String color, Genome genome) {
		if (!this.strain.equals(strain) || !this.color.equals(color)) return false;
		Phenotype look = Phenotype.of(genome);
		if (doubled && look.form() != Form.DOUBLE) return false;
		if (large && look.size() != Size.LARGE) return false;
		if (picotee && look.pattern() != Pattern.PICOTEE) return false;
		return adaptation == null || genome.sum(adaptation.locus()) >= STRONG;
	}

	/** お題の株1つの値打ち（銅貨）：株の値段 × 珍しさの倍率（設計書 11.3）× 依頼の倍率（適応もあればさらに）。 */
	public double value(int colorPigments) {
		Phenotype look = new Phenotype(colorPigments, Depth.NORMAL, doubled ? Form.DOUBLE : Form.SINGLE, large ? Size.LARGE : Size.MEDIUM,
				picotee ? Pattern.PICOTEE : Pattern.PLAIN, Special.NONE);
		double value = PLANT_PRICE * MarketValue.plant(Rarity.of(look), 0, false) * WISH_BONUS;
		return adaptation == null ? value : value * ADAPTATION_BONUS;
	}

	/** 保存の文字：{@code strain=tulip;color=red;double;large;picotee;adapt=cold}（条件の無いものは書かない）。 */
	public String format() {
		List<String> parts = new ArrayList<>();
		parts.add("strain=" + strain);
		parts.add("color=" + color);
		if (doubled) parts.add("double");
		if (large) parts.add("large");
		if (picotee) parts.add("picotee");
		if (adaptation != null) parts.add("adapt=" + adaptation.id());
		return String.join(";", parts);
	}

	/** 保存の文字から読む。読めない時は {@code null}。 */
	public static FlowerWish parse(String text) {
		if (text == null) return null;
		String strain = null, color = null;
		boolean doubled = false, large = false, picotee = false;
		Adaptation adaptation = null;
		for (String part : text.split(";")) {
			if (part.startsWith("strain=")) strain = part.substring(7);
			else if (part.startsWith("color=")) color = part.substring(6);
			else if (part.equals("double")) doubled = true;
			else if (part.equals("large")) large = true;
			else if (part.equals("picotee")) picotee = true;
			else if (part.startsWith("adapt=")) {
				adaptation = Adaptation.byId(part.substring(6));
				if (adaptation == null) return null;
			} else if (!part.isEmpty()) return null;
		}
		if (strain == null || strain.isEmpty() || color == null || color.isEmpty()) return null;
		return new FlowerWish(strain, color, doubled, large, picotee, adaptation);
	}

	/**
	 * 村の土地に合う適応：暑い土地は暑さ、寒い土地は寒さ、雨の少ない土地は乾き、雨の多い土地は湿り。
	 *
	 * @param temperature バイオームの気温
	 * @param downfall    バイオームの雨の多さ（0〜1）
	 */
	public static List<Adaptation> suited(double temperature, double downfall) {
		List<Adaptation> out = new ArrayList<>();
		if (temperature >= 1.0) out.add(Adaptation.HEAT);
		if (temperature < 0.3) out.add(Adaptation.COLD);
		if (downfall < 0.2) out.add(Adaptation.DRY);
		if (downfall >= 0.8) out.add(Adaptation.WET);
		return out;
	}
}
