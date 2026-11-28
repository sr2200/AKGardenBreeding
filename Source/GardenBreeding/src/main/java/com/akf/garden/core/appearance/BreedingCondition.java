package com.akf.garden.core.appearance;

/**
 * 名前付き品種の育ての条件（設計書 4.4.3・9.2）：「人が掛け合わせて作り、固めた品種」であること。咲いた株で見る。
 * 0・{@code false} の項目は見ない。
 *
 * @param lineages   花の血の種類（もとの野生の花の違う家系の数）がこれ以上
 * @param generation 見える世代がこれ以上
 * @param pure       見た目の形質がすべて純系（品種登録と同じ決まり、設計書 4.8.1）
 */
public record BreedingCondition(int lineages, int generation, boolean pure) {
	public static final BreedingCondition NONE = new BreedingCondition(0, 0, false);

	public BreedingCondition {
		lineages = Math.max(0, lineages);
		generation = Math.max(0, generation);
	}

	/**
	 * 咲いた株のようす。
	 *
	 * @param lineages   花の血の種類
	 * @param generation 見える世代
	 * @param pure       見た目の形質がすべて純系か
	 */
	public record Plant(int lineages, int generation, boolean pure) {
	}

	public boolean isEmpty() {
		return lineages == 0 && generation == 0 && !pure;
	}

	/** 条件がそろっているか。 */
	public boolean test(Plant p) {
		return p.lineages() >= lineages && p.generation() >= generation && (!pure || p.pure());
	}

	/** 足りない条件だけを残したもの（そろっていれば {@link #NONE}）。知らせに使う。 */
	public BreedingCondition missing(Plant p) {
		return new BreedingCondition(p.lineages() >= lineages ? 0 : lineages, p.generation() >= generation ? 0 : generation,
				pure && !p.pure());
	}
}
