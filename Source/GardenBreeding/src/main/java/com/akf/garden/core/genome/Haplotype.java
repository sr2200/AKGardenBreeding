package com.akf.garden.core.genome;

import java.util.Arrays;

/**
 * 染色体1組（3本の染色体の遺伝子を {@link Locus} の順に並べたもの）。親から子へはこの単位で渡る（設計書 4.2・4.3）。
 * 遺伝子ごとに「変異の印」（設計書 4.4.1）を持ち、印は遺伝子と一緒に子へ受け継がれる。変えられない値。
 */
public final class Haplotype {
	private final byte[] genes;
	/** 変異の印。ビット i が {@code Locus.values()[i]} の印。 */
	private final int marks;

	private Haplotype(byte[] genes, int marks) {
		this.genes = genes;
		this.marks = marks & ((1 << Locus.COUNT) - 1);
	}

	/** 遺伝子を {@link Locus} の順に渡して作る（印なし）。範囲の外の値は補正する。 */
	public static Haplotype of(int... values) {
		if (values.length != Locus.COUNT) {
			throw new IllegalArgumentException("Expected " + Locus.COUNT + " genes, got " + values.length);
		}
		byte[] genes = new byte[Locus.COUNT];
		Locus[] loci = Locus.values();
		for (int i = 0; i < genes.length; i++) {
			genes[i] = (byte) clamp(values[i], loci[i].kind());
		}
		return new Haplotype(genes, 0);
	}

	/** 遺伝子と印から作る（保存したデータを読む時など）。 */
	public static Haplotype of(int[] values, int marks) {
		return of(values).withMarks(marks);
	}

	private static int clamp(int value, GeneKind kind) {
		return Math.max(0, Math.min(kind.maxValue(), value));
	}

	public int get(Locus locus) {
		return genes[locus.ordinal()];
	}

	public boolean isMarked(Locus locus) {
		return (marks >> locus.ordinal() & 1) != 0;
	}

	/** 印のビット（保存用）。 */
	public int marks() {
		return marks;
	}

	public boolean hasMarks() {
		return marks != 0;
	}

	/** 遺伝子を {@link Locus} の順に並べた写し（保存用）。 */
	public int[] values() {
		int[] out = new int[genes.length];
		for (int i = 0; i < genes.length; i++) out[i] = genes[i];
		return out;
	}

	public Haplotype with(Locus locus, int value) {
		byte[] copy = genes.clone();
		copy[locus.ordinal()] = (byte) clamp(value, locus.kind());
		return new Haplotype(copy, marks);
	}

	public Haplotype withMark(Locus locus, boolean marked) {
		int bit = 1 << locus.ordinal();
		return new Haplotype(genes, marked ? marks | bit : marks & ~bit);
	}

	public Haplotype withMarks(int marks) {
		return new Haplotype(genes, marks);
	}

	/** 組み立て用。交叉・突然変異で使う。 */
	public static final class Builder {
		private final byte[] genes;
		private int marks;

		public Builder(Haplotype from) {
			this.genes = from.genes.clone();
			this.marks = from.marks;
		}

		public int get(Locus locus) {
			return genes[locus.ordinal()];
		}

		/** {@code from} の {@code locus} の遺伝子と印を写す。 */
		public Builder copy(Haplotype from, Locus locus) {
			genes[locus.ordinal()] = from.genes[locus.ordinal()];
			int bit = 1 << locus.ordinal();
			marks = (marks & ~bit) | (from.marks & bit);
			return this;
		}

		public Builder set(Locus locus, int value) {
			genes[locus.ordinal()] = (byte) clamp(value, locus.kind());
			return this;
		}

		public Builder mark(Locus locus) {
			marks |= 1 << locus.ordinal();
			return this;
		}

		public Haplotype build() {
			return new Haplotype(genes.clone(), marks);
		}
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Haplotype h && h.marks == marks && Arrays.equals(h.genes, genes);
	}

	@Override
	public int hashCode() {
		return Arrays.hashCode(genes) * 31 + marks;
	}

	@Override
	public String toString() {
		return GenomeNotation.format(this);
	}
}
