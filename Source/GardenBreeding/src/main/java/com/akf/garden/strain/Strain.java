package com.akf.garden.strain;

import com.akf.garden.block.BreedFlowerBlock;
import com.akf.garden.item.GenomeItem;

import java.util.List;

/**
 * 系統（設計書 4.2.3）：花の形の種類。系統ごとに品種の花のブロックと、株・種のアイテムが1つずつある。
 *
 * @param id      系統の名前（見た目のキーの先頭。例 {@code tulip}）
 * @param samples 見本の遺伝子（1組。純系になる）。野生の花と同じ見た目で、適応は「暖かくも寒くもない、明るい所」向け。
 *                クリエイティブのタブと図鑑のごほうび（設計書 6.5）に使う。野生の花の定義はデータパックにあり、クライアントでは
 *                分からないので、ここに持つ
 */
public record Strain(String id, BreedFlowerBlock block, GenomeItem plant, GenomeItem seeds, List<String> samples) {
	public Strain {
		samples = List.copyOf(samples);
	}

	/** 品種の作物の系統か（設計書 5.8）。作物は株のアイテムが無く、{@link #plant()} も種。 */
	public boolean isCrop() {
		return block instanceof com.akf.garden.block.BreedCropBlock;
	}

	/** 言語ファイルのキー（{@code strain.ak_garden.<id>}）。 */
	public String translationKey() {
		return "strain.ak_garden." + id;
	}
}
