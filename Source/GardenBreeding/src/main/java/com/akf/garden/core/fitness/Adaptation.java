package com.akf.garden.core.fitness;

import com.akf.garden.core.genome.Locus;

/**
 * 土地に合わせる適応（設計書 4.2.2）。丈夫さは全体を底上げするだけなので、ここには入れない。
 * どれも、環境の値（0〜6）と、株の適応の遺伝子の足し算（0〜6）を比べる。
 */
public enum Adaptation {
	HEAT("heat", Locus.HEAT),
	COLD("cold", Locus.COLD),
	DRY("dry", Locus.DRY),
	WET("wet", Locus.WET),
	SHADE("shade", Locus.SHADE);

	private final String id;
	private final Locus locus;

	Adaptation(String id, Locus locus) {
		this.id = id;
		this.locus = locus;
	}

	/** 保存・言語ファイルのキーに使う名前。 */
	public String id() {
		return id;
	}

	public Locus locus() {
		return locus;
	}

	public static Adaptation byId(String id) {
		for (Adaptation a : values()) {
			if (a.id.equals(id)) return a;
		}
		return null;
	}
}
