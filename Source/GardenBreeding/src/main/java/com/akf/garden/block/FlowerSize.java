package com.akf.garden.block;

import com.akf.garden.core.appearance.Traits.Size;
import net.minecraft.util.StringRepresentable;

/** 品種の花のモデルの大きさ（設計書 5.4。小・中・大の3つ）。 */
public enum FlowerSize implements StringRepresentable {
	SMALL("small"), MEDIUM("medium"), LARGE("large");

	private final String name;

	FlowerSize(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public Size size() {
		return switch (this) {
			case SMALL -> Size.SMALL;
			case MEDIUM -> Size.MEDIUM;
			case LARGE -> Size.LARGE;
		};
	}

	public static FlowerSize of(Size size) {
		return switch (size) {
			case SMALL -> SMALL;
			case MEDIUM -> MEDIUM;
			case LARGE -> LARGE;
		};
	}
}
