package com.akf.garden.core.genome;

/** 遺伝子の種類（設計書 4.2）。値は 0 から {@link #maxValue()} まで。 */
public enum GeneKind {
	/** あるか無いかの2種類。1 が強い方（大文字）、0 が弱い方（小文字）。 */
	BINARY(1),
	/** 特別。0 = n（ふつう）、1 = G（虹色の模様）、2 = Lu（光る花びら）。突然変異でしか n から変わらない。 */
	SPECIAL(2),
	/** 適応の遺伝子。0〜3 の数。2組の足し算 0〜6 で強さが決まる。 */
	LEVEL(3);

	private final int maxValue;

	GeneKind(int maxValue) {
		this.maxValue = maxValue;
	}

	public int maxValue() {
		return maxValue;
	}

	public boolean isValid(int value) {
		return value >= 0 && value <= maxValue;
	}
}
