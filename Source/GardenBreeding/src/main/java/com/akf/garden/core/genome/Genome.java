package com.akf.garden.core.genome;

/**
 * 1株の遺伝子：染色体2組（設計書 4.2）。{@code father} は父から、{@code mother} は母から受け取った組。
 * 世代・近交・先祖などの付加情報は持たない（それらはアイテムやブロックエンティティの側で持つ）。
 */
public record Genome(Haplotype father, Haplotype mother) {
	public Genome {
		if (father == null || mother == null) throw new IllegalArgumentException("Both haplotypes are required");
	}

	/** 両方の組が同じ株（純系どうしの掛け合わせの結果など）。 */
	public static Genome homozygous(Haplotype haplotype) {
		return new Genome(haplotype, haplotype);
	}

	/** その場所の遺伝子のうち、値が {@code value} のものの数（0〜2）。 */
	public int count(Locus locus, int value) {
		return (father.get(locus) == value ? 1 : 0) + (mother.get(locus) == value ? 1 : 0);
	}

	/** 強い方の遺伝子（{@link GeneKind#BINARY} の 1）が1つでもあるか。 */
	public boolean hasDominant(Locus locus) {
		return father.get(locus) == 1 || mother.get(locus) == 1;
	}

	/** 2組の足し算（適応の遺伝子なら 0〜6）。 */
	public int sum(Locus locus) {
		return father.get(locus) + mother.get(locus);
	}

	/** その形質が純系か（両方同じ遺伝子）。 */
	public boolean isPure(Locus locus) {
		return father.get(locus) == mother.get(locus);
	}

	/**
	 * 見た目の形質（色・濃さ・形・大きさ・模様）がすべて純系か。品種登録の条件（設計書 4.8.1）。
	 * 特別（G・Lu）は含めない。
	 */
	public boolean isAppearancePure() {
		for (Locus locus : Locus.values()) {
			if (locus.isAppearance() && locus != Locus.SPECIAL && !isPure(locus)) return false;
		}
		return true;
	}

	/** どちらかの組に変異の印があるか。 */
	public boolean hasMarks() {
		return father.hasMarks() || mother.hasMarks();
	}

	public boolean isMarked(Locus locus) {
		return father.isMarked(locus) || mother.isMarked(locus);
	}

	/** 印を消した写し。 */
	public Genome withoutMarks() {
		return new Genome(father.withMarks(0), mother.withMarks(0));
	}

	/**
	 * 印の付いた見た目の遺伝子を、変異の前に戻した写し（印は消す）。変わり咲きの判定に使う（設計書 4.4.1）。
	 * あるか無いかの遺伝子は反対に、特別は n に戻す。適応の遺伝子は見た目に出ないのでそのまま。
	 */
	public Genome beforeMutation() {
		return new Genome(revert(father, null), revert(mother, null));
	}

	/** {@code locus} の印の付いた遺伝子だけを変異の前に戻した写し（ほかの場所の印は残す）。 */
	public Genome beforeMutation(Locus locus) {
		return new Genome(revert(father, locus), revert(mother, locus));
	}

	/** {@code locus} の印を両方の組から消した写し。 */
	public Genome withoutMark(Locus locus) {
		return new Genome(father.withMark(locus, false), mother.withMark(locus, false));
	}

	/** 印を戻す。{@code only} が {@code null} なら全部の印、そうでなければその場所だけ。 */
	private static Haplotype revert(Haplotype h, Locus only) {
		Haplotype.Builder b = new Haplotype.Builder(only == null ? h.withMarks(0) : h.withMark(only, false));
		for (Locus locus : Locus.values()) {
			if (!h.isMarked(locus) || (only != null && locus != only)) continue;
			switch (locus.kind()) {
				case BINARY -> b.set(locus, 1 - h.get(locus));
				case SPECIAL -> b.set(locus, Locus.SPECIAL_NONE);
				case LEVEL -> {
				}
			}
		}
		return b.build();
	}

	@Override
	public String toString() {
		return GenomeNotation.format(this);
	}
}
