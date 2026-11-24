package com.akf.garden.core.fitness;

/** 適合度の段（設計書 4.5.3）。 */
public enum FitnessClass {
	/** 0〜19：とても合わない。 */
	POOR("poor", 0),
	/** 20〜49：合わない。 */
	LOW("low", 20),
	/** 50〜79：合う。 */
	FAIR("fair", 50),
	/** 80〜100：よく合う。 */
	GOOD("good", 80);

	private final String id;
	private final int min;

	FitnessClass(String id, int min) {
		this.id = id;
		this.min = min;
	}

	public String id() {
		return id;
	}

	/** この段のいちばん低い適合度。 */
	public int min() {
		return min;
	}

	public static FitnessClass of(int fitness) {
		if (fitness >= GOOD.min) return GOOD;
		if (fitness >= FAIR.min) return FAIR;
		if (fitness >= LOW.min) return LOW;
		return POOR;
	}
}
