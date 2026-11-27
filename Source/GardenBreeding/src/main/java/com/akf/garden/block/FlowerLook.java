package com.akf.garden.block;

/**
 * 花のブロックの描画用のデータ（設計書 5.4。{@code RenderDataBlockEntity#getRenderData}）：着色に使う。
 * 品種の花・鉢植え台・挿した切り花が持つ。
 *
 * @param petal  花びらの色（0xRRGGBB）。まだ分からない時は {@code -1}（白で描く）
 * @param glossy 葉につやを出すか（よく合う花。設計書 4.5.3）
 */
public record FlowerLook(int petal, boolean glossy) {
	public static final FlowerLook NONE = new FlowerLook(-1, false);
}
