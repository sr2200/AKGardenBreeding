package com.akf.garden.core.appearance;

/**
 * いちばん近い色を選ぶ（切り花を染料にする時。設計書 5.3.1）。色の差は、人の目の感じ方に寄せた重み付きの距離（redmean）で測る。
 */
public final class NearestColor {
	private NearestColor() {
	}

	/** {@code palette}（0xRRGGBB の並び）のうち、{@code rgb} にいちばん近いものの番号。同じ近さなら前の方。 */
	public static int nearest(int rgb, int[] palette) {
		if (palette.length == 0) throw new IllegalArgumentException("empty palette");
		int best = 0;
		double bestDistance = Double.MAX_VALUE;
		for (int i = 0; i < palette.length; i++) {
			double d = distance(rgb, palette[i]);
			if (d < bestDistance) {
				bestDistance = d;
				best = i;
			}
		}
		return best;
	}

	/** 2つの色の差（redmean）。 */
	public static double distance(int a, int b) {
		int r1 = a >> 16 & 0xFF, g1 = a >> 8 & 0xFF, b1 = a & 0xFF;
		int r2 = b >> 16 & 0xFF, g2 = b >> 8 & 0xFF, b2 = b & 0xFF;
		double rm = (r1 + r2) / 2.0;
		int dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
		return Math.sqrt((2 + rm / 256) * dr * dr + 4 * dg * dg + (2 + (255 - rm) / 256) * db * db);
	}
}
