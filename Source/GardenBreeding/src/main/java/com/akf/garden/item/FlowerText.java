package com.akf.garden.item;

import com.akf.garden.core.appearance.BreedingCondition;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Special;
import com.akf.garden.core.appearance.VarietyKey;
import com.akf.garden.core.fitness.Fitness;
import com.akf.garden.core.fitness.FitnessClass;
import com.akf.garden.core.genome.GeneKind;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Locus;
import com.akf.garden.core.kinship.Kinship;
import com.akf.garden.core.kinship.Lineage;
import com.akf.garden.registry.ModStrains;
import com.akf.garden.strain.Strain;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;

/** 見た目・適合度・血の近さを言葉にする（説明文・コマンドの表示）。言語ファイルのキーは {@code flower.ak_garden.*}。 */
public final class FlowerText {
	private FlowerText() {
	}

	/** 色の名前。データパック（color_map）で足した色に言語ファイルの名前が無ければ、名前をそのまま出す。 */
	public static MutableComponent color(String color) {
		return Component.translatableWithFallback("flower.ak_garden.color." + color, color);
	}

	/** 「橙・濃い・八重・大輪」のような1行。模様・特別は、ある時だけ足す。品種の作物は「紫・濃い・早生・収量 多」（設計書 5.8）。 */
	public static MutableComponent describe(VarietyKey key) {
		if (isCrop(key.strain())) return describeCrop(key);
		MutableComponent text = color(key.color())
				.append(sep()).append(Component.translatable("flower.ak_garden.depth." + key.depth().id()))
				.append(sep()).append(Component.translatable("flower.ak_garden.form." + key.form().id()))
				.append(sep()).append(Component.translatable("flower.ak_garden.size." + key.size().id()));
		if (key.pattern() != Pattern.PLAIN) {
			text.append(sep()).append(Component.translatable("flower.ak_garden.pattern." + key.pattern().id()));
		}
		if (key.special() != Special.NONE) {
			text.append(sep()).append(Component.translatable("flower.ak_garden.special." + key.special().id()));
		}
		return text.withStyle(ChatFormatting.GRAY);
	}

	/** その系統が品種の作物か（設計書 5.8）。 */
	public static boolean isCrop(String strain) {
		Strain s = ModStrains.byId(strain);
		return s != null && s.isCrop();
	}

	/** 品種の作物の見た目：色・濃さ、早生の時だけ「早生」、収量、種が多い時だけ「種が多い」、特別（設計書 5.8）。 */
	private static MutableComponent describeCrop(VarietyKey key) {
		MutableComponent text = color(key.color())
				.append(sep()).append(Component.translatable("flower.ak_garden.depth." + key.depth().id()));
		if (key.form() == Form.DOUBLE) text.append(sep()).append(Component.translatable("crop.ak_garden.early"));
		text.append(sep()).append(Component.translatable("crop.ak_garden.yield." + key.size().id()));
		if (key.pattern() != Pattern.PLAIN) text.append(sep()).append(Component.translatable("crop.ak_garden.many_seeds"));
		if (key.special() != Special.NONE) {
			text.append(sep()).append(Component.translatable("crop.ak_garden.special." + key.special().id()));
		}
		return text.withStyle(ChatFormatting.GRAY);
	}

	/** 「血の近さ 50%（近い）」（設計書 4.7.2）。 */
	public static MutableComponent kinship(int kinship) {
		String label = kinship >= Kinship.SAME ? "same" : kinship >= Kinship.CLOSE ? "close"
				: kinship >= Kinship.HALF ? "half" : kinship >= Kinship.COUSIN ? "distant" : "none";
		ChatFormatting color = kinship >= Kinship.CLOSE ? ChatFormatting.GOLD : kinship > 0 ? ChatFormatting.YELLOW : ChatFormatting.GREEN;
		return Component.translatable("flower.ak_garden.kinship", kinship, Component.translatable("flower.ak_garden.kinship." + label))
				.withStyle(color);
	}

	/** 「適合度 88（よく合う）」。 */
	public static MutableComponent fitness(int fitness) {
		FitnessClass fitnessClass = FitnessClass.of(fitness);
		ChatFormatting color = switch (fitnessClass) {
			case GOOD -> ChatFormatting.GREEN;
			case FAIR -> ChatFormatting.WHITE;
			case LOW -> ChatFormatting.YELLOW;
			case POOR -> ChatFormatting.RED;
		};
		return Component.translatable("flower.ak_garden.fitness", fitness,
				Component.translatable("flower.ak_garden.fitness." + fitnessClass.id())).withStyle(color);
	}

	/** 合わない理由（「寒すぎる」「暑さに強すぎる」）を「・」でつないだもの。無ければ「よく合っている」。 */
	public static MutableComponent misfits(Fitness fitness) {
		if (fitness.misfits().isEmpty()) return Component.translatable("flower.ak_garden.misfit.none");
		MutableComponent text = Component.empty();
		boolean first = true;
		for (Fitness.Misfit m : fitness.misfits()) {
			if (!first) text.append(sep());
			first = false;
			text.append(Component.translatable("flower.ak_garden.misfit." + (m.lacking() ? "lack." : "excess.") + m.adaptation().id()));
		}
		return text;
	}

	/** バイオームの名前（バニラの言語ファイルの {@code biome.<名前空間>.<パス>}）。 */
	public static MutableComponent biome(String biomeId) {
		Identifier id = biomeId == null || biomeId.isEmpty() ? null : Identifier.tryParse(biomeId);
		if (id == null) return Component.literal("-");
		return Component.translatable("biome." + id.getNamespace() + "." + id.getPath());
	}

	/** 「平原 50%・砂漠 50%」（家系をバイオームごとにまとめたもの）。家系が無ければ「-」。 */
	public static MutableComponent lineage(Lineage lineage) {
		if (lineage.isEmpty()) return Component.literal("-");
		MutableComponent text = Component.empty();
		boolean first = true;
		for (var e : lineage.byBiome().entrySet()) {
			if (!first) text.append(sep());
			first = false;
			text.append(biome(e.getKey())).append(" " + Math.round(e.getValue() * 100) + "%");
		}
		return text;
	}

	/** 「2種類の花の血・5世代目から・固まった株」（育ての条件、設計書 4.4.3）。条件が無ければ空。 */
	public static MutableComponent growth(BreedingCondition c) {
		MutableComponent text = Component.empty();
		boolean first = true;
		if (c.lineages() > 0) {
			text.append(Component.translatable("condition.ak_garden.lineages", c.lineages()));
			first = false;
		}
		if (c.generation() > 0) {
			if (!first) text.append(sep());
			text.append(Component.translatable("condition.ak_garden.generation", c.generation()));
			first = false;
		}
		if (c.pure()) {
			if (!first) text.append(sep());
			text.append(Component.translatable("condition.ak_garden.pure"));
		}
		return text;
	}

	/** 「平原育ち」（土地の品種、設計書 4.5.5）。 */
	/**
	 * 遺伝子を言葉で（クライアントだけの設定 {@code gene_notation: words}、設計書 8.4）：遺伝子ごとに「赤：強・弱（強が出る）」
	 * 「暑さ：1・2（合わせて 3）」のように、父の組・母の組の順に。
	 */
	public static MutableComponent genesInWords(Genome genome) {
		return genesInWords(genome, false);
	}

	/** {@code crop} なら、形の染色体の遺伝子の名前を品種の作物向けにする（早生・収量・種の数、設計書 5.8）。 */
	public static MutableComponent genesInWords(Genome genome, boolean crop) {
		MutableComponent out = Component.empty();
		boolean first = true;
		for (Locus locus : Locus.values()) {
			if (!first) out.append("　");
			first = false;
			int a = genome.father().get(locus), b = genome.mother().get(locus);
			Component name = Component.translatable((crop && locus.chromosome() == com.akf.garden.core.genome.ChromosomeType.SHAPE
					? "gene.ak_garden.crop_locus." : "gene.ak_garden.locus.") + locus.id());
			Component pair = Component.translatable("gene.ak_garden.pair", allele(locus, a), allele(locus, b));
			Component shown = switch (locus.kind()) {
				case BINARY -> Component.translatable(genome.hasDominant(locus) ? "gene.ak_garden.shows_strong" : "gene.ak_garden.shows_weak");
				case LEVEL -> Component.translatable("gene.ak_garden.sum", a + b);
				case SPECIAL -> Component.empty();
			};
			out.append(Component.translatable(locus.kind() == GeneKind.SPECIAL ? "gene.ak_garden.line_plain" : "gene.ak_garden.line",
					name, pair, shown));
		}
		return out;
	}

	private static Component allele(Locus locus, int value) {
		return switch (locus.kind()) {
			case BINARY -> Component.translatable(value == 1 ? "gene.ak_garden.strong" : "gene.ak_garden.weak");
			case SPECIAL -> Component.translatable("flower.ak_garden.special." + switch (value) {
				case Locus.SPECIAL_RAINBOW -> "rainbow";
				case Locus.SPECIAL_GLOW -> "glow";
				default -> "none";
			});
			case LEVEL -> Component.literal(Integer.toString(value));
		};
	}

	public static MutableComponent landVariety(String biomeId) {
		return Component.translatable("flower.ak_garden.land_variety", biome(biomeId)).withStyle(ChatFormatting.DARK_GREEN);
	}

	private static Component sep() {
		return Component.translatable("flower.ak_garden.separator");
	}
}
