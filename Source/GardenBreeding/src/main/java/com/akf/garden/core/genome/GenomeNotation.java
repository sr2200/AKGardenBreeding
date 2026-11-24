package com.akf.garden.core.genome;

import java.util.ArrayList;
import java.util.List;

/**
 * 遺伝子を文字で書く・読む。コマンド（{@code /akgarden give}）・テスト・記録の表示に使う。
 *
 * <pre>
 *   1組： RYbD-SLlPn-012301   （色の染色体 - 形の染色体 - 適応の染色体）
 *   1株： RYbD-SLlPn-012301/rybd-sllpn-210000   （父の組 / 母の組）
 * </pre>
 * 変異の印の付いた遺伝子は、記号のあとに {@code *} を付ける（例：{@code R*YbD}）。特別は {@code n}・{@code G}・{@code Lu}。
 */
public final class GenomeNotation {
	private GenomeNotation() {
	}

	public static String format(Genome genome) {
		return format(genome.father()) + "/" + format(genome.mother());
	}

	public static String format(Haplotype h) {
		StringBuilder sb = new StringBuilder();
		for (ChromosomeType type : ChromosomeType.values()) {
			if (type.ordinal() > 0) sb.append('-');
			for (Locus locus : type.loci()) {
				sb.append(locus.symbol(h.get(locus)));
				if (h.isMarked(locus)) sb.append('*');
			}
		}
		return sb.toString();
	}

	/** 1株を読む。1組だけなら両方同じ組（純系）にする。 */
	public static Genome parseGenome(String text) {
		String[] parts = text.trim().split("/");
		if (parts.length == 1) return Genome.homozygous(parseHaplotype(parts[0]));
		if (parts.length != 2) throw new IllegalArgumentException("Expected <father>/<mother>: " + text);
		return new Genome(parseHaplotype(parts[0]), parseHaplotype(parts[1]));
	}

	public static Haplotype parseHaplotype(String text) {
		String[] chromosomes = text.trim().split("-");
		ChromosomeType[] types = ChromosomeType.values();
		if (chromosomes.length != types.length) {
			throw new IllegalArgumentException("Expected " + types.length + " chromosomes separated by '-': " + text);
		}
		int[] values = new int[Locus.COUNT];
		int marks = 0;
		for (int c = 0; c < types.length; c++) {
			List<Locus> loci = types[c].loci();
			List<String> symbols = split(chromosomes[c]);
			if (symbols.size() != loci.size()) {
				throw new IllegalArgumentException("Chromosome " + types[c].id() + " needs " + loci.size() + " genes: " + chromosomes[c]);
			}
			for (int i = 0; i < loci.size(); i++) {
				Locus locus = loci.get(i);
				String symbol = symbols.get(i);
				boolean marked = symbol.endsWith("*");
				if (marked) symbol = symbol.substring(0, symbol.length() - 1);
				int value = locus.parseSymbol(symbol);
				if (value < 0) throw new IllegalArgumentException("Unknown gene '" + symbol + "' for " + locus.id() + ": " + text);
				values[locus.ordinal()] = value;
				if (marked) marks |= 1 << locus.ordinal();
			}
		}
		return Haplotype.of(values, marks);
	}

	/** 記号ごとに分ける（{@code Lu} は2文字で1つ、{@code *} は前の記号に付ける）。 */
	private static List<String> split(String chromosome) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < chromosome.length(); i++) {
			char ch = chromosome.charAt(i);
			if (ch == '*') {
				if (out.isEmpty()) throw new IllegalArgumentException("'*' must follow a gene: " + chromosome);
				out.set(out.size() - 1, out.getLast() + "*");
			} else if (ch == 'L' && i + 1 < chromosome.length() && chromosome.charAt(i + 1) == 'u') {
				out.add("Lu");
				i++;
			} else {
				out.add(String.valueOf(ch));
			}
		}
		return out;
	}
}
