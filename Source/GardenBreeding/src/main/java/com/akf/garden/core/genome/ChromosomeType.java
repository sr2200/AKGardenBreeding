package com.akf.garden.core.genome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 3本の染色体（設計書 4.2）。遺伝子は {@link Locus} の順に並ぶ。 */
public enum ChromosomeType {
	/** 赤の色素 → 黄の色素 → 青の色素 → 濃さ */
	COLOR("color"),
	/** 花の形 → 大きさ1 → 大きさ2 → 模様 → 特別 */
	SHAPE("shape"),
	/** 暑さ → 寒さ → 乾き → 湿り → 日陰 → 丈夫さ */
	ADAPT("adapt");

	private final String id;
	private List<Locus> loci;

	ChromosomeType(String id) {
		this.id = id;
	}

	/** 保存・表示に使う名前（snake_case）。 */
	public String id() {
		return id;
	}

	/** この染色体の遺伝子（並びの順）。 */
	public List<Locus> loci() {
		if (loci == null) {
			List<Locus> list = new ArrayList<>();
			for (Locus locus : Locus.values()) {
				if (locus.chromosome() == this) list.add(locus);
			}
			loci = Collections.unmodifiableList(list);
		}
		return loci;
	}

	public int length() {
		return loci().size();
	}

	/** この染色体の最初の遺伝子の、1組の中での通し番号。 */
	public int start() {
		return loci().getFirst().ordinal();
	}
}
