package com.akf.garden.block;

import net.minecraft.util.StringRepresentable;

/** 品種の花の育つ段階（設計書 5.1.1）。 */
public enum FlowerStage implements StringRepresentable {
	/** 芽。種を植えるとここから育つ。 */
	SPROUT("sprout"),
	/** つぼみ。株を植えるとここから始まる。 */
	BUD("bud"),
	/** 咲き。受粉・切り花ができる。 */
	BLOOM("bloom"),
	/** 種。受粉した「咲き」が、しばらくしてこの段になる。右クリックで種を取ると「咲き」に戻る。 */
	SEED("seed"),
	/** 枯れ。種を付けた回数が老いの回数に届いた時と、とても合わない所で枯れた時（設計書 5.1.1・4.5.3）。壊すと腐葉土が出る。 */
	WITHERED("withered");

	private final String name;

	FlowerStage(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	/** ランダムティックで育つ段か。 */
	public boolean isGrowing() {
		return this == SPROUT || this == BUD;
	}

	/** 生きている段か（枯れていない）。 */
	public boolean isAlive() {
		return this != WITHERED;
	}

	/** 次の段（芽 → つぼみ → 咲き）。育たない段はそのまま。 */
	public FlowerStage next() {
		return switch (this) {
			case SPROUT -> BUD;
			case BUD -> BLOOM;
			default -> this;
		};
	}
}
