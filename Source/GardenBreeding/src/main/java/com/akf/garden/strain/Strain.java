package com.akf.garden.strain;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.item.GenomeItem;

/**
 * 系統（設計書 4.2.3）：花の形の種類。系統ごとに品種の花のブロックと、株・種のアイテムが1つずつある。
 * 系統ごとの数（交叉の確率・適合度の重みなど）はデータパック {@code strain} で決める（段階4）。
 *
 * @param id 系統の名前（見た目のキーの先頭。例 {@code tulip}）
 */
public record Strain(String id, BreedFlowerBlock block, GenomeItem plant, GenomeItem seeds) {
	/** 言語ファイルのキー（{@code strain.ak_garden.<id>}）。 */
	public String translationKey() {
		return "strain.ak_garden." + id;
	}
}
