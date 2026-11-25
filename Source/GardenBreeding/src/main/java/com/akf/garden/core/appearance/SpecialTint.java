package com.akf.garden.core.appearance;

import com.akf.garden.core.appearance.Traits.Special;

/**
 * まれな遺伝子の色（設計書 5.4）：虹色（G）は花びらの色相をずらし、光る花びら（Lu）は白へ 25% 寄せて明るくする。
 * 色はどれも 0xRRGGBB。
 */
public final class SpecialTint {
	/** 光る花びらで白へ寄せる割合。 */
	public static final double GLOW_WHITE = 0.25;
	/** 虹色の花で、色の薄い花（白など）にも色相が見えるようにする、鮮やかさのいちばん低い値。 */
	public static final float RAINBOW_MIN_SATURATION = 0.45f;
	/** アイテムの着色でずらす色相（1/6 回り）。 */
	public static final float ITEM_SHIFT = 1f / 6f;

	private SpecialTint() {
	}

	/**
	 * 特別の見た目を足した色。
	 *
	 * @param shift 虹色の時にずらす色相（0〜1。ブロックは場所から {@link #shiftOf} で出す）
	 */
	public static int apply(int rgb, Special special, float shift) {
		int out = rgb & 0xFFFFFF;
		if (special.rainbow()) out = rainbow(out, shift);
		if (special.glow()) out = glow(out);
		return out;
	}

	/** 色相を {@code shift}（0〜1）回す。鮮やかさが低ければ {@link #RAINBOW_MIN_SATURATION} まで上げる。 */
	public static int rainbow(int rgb, float shift) {
		float[] hsv = hsv(rgb);
		float h = (hsv[0] + shift) % 1f;
		if (h < 0) h += 1f;
		return fromHsv(h, Math.max(RAINBOW_MIN_SATURATION, hsv[1]), Math.max(0.55f, hsv[2]));
	}

	/** 白へ {@link #GLOW_WHITE} 寄せる。 */
	public static int glow(int rgb) {
		int r = rgb >> 16 & 0xFF, g = rgb >> 8 & 0xFF, b = rgb & 0xFF;
		return mix(r) << 16 | mix(g) << 8 | mix(b);
	}

	private static int mix(int c) {
		return (int) Math.round(c + (255 - c) * GLOW_WHITE);
	}

	/** 場所（の数）から、0〜1 の色相のずれを出す。同じ場所ならいつも同じ。 */
	public static float shiftOf(long position) {
		long z = position * 0x9E3779B97F4A7C15L;
		z = (z ^ (z >>> 31)) * 0xBF58476D1CE4E5B9L;
		z ^= z >>> 29;
		return (z >>> 40) / (float) (1L << 24);
	}

	/** 色相（0〜1）。灰色は 0。 */
	public static float hue(int rgb) {
		return hsv(rgb)[0];
	}

	static float[] hsv(int rgb) {
		float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
		float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
		float d = max - min;
		float h = 0;
		if (d > 0) {
			if (max == r) h = ((g - b) / d) / 6f;
			else if (max == g) h = ((b - r) / d + 2) / 6f;
			else h = ((r - g) / d + 4) / 6f;
			if (h < 0) h += 1f;
		}
		return new float[] {h, max == 0 ? 0 : d / max, max};
	}

	static int fromHsv(float h, float s, float v) {
		float c = v * s;
		float hp = h * 6f;
		float x = c * (1 - Math.abs(hp % 2 - 1));
		float r, g, b;
		if (hp < 1) { r = c; g = x; b = 0; }
		else if (hp < 2) { r = x; g = c; b = 0; }
		else if (hp < 3) { r = 0; g = c; b = x; }
		else if (hp < 4) { r = 0; g = x; b = c; }
		else if (hp < 5) { r = x; g = 0; b = c; }
		else { r = c; g = 0; b = x; }
		float m = v - c;
		return channel(r + m) << 16 | channel(g + m) << 8 | channel(b + m);
	}

	private static int channel(float f) {
		return Math.max(0, Math.min(255, Math.round(f * 255)));
	}
}
