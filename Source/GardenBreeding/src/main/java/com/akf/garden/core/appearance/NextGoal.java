package com.akf.garden.core.appearance;

import java.util.Collection;
import java.util.List;

/**
 * 図鑑の「次のめあて」（設計書 6.6）：まだ見つけていない名前付き品種から1つ選ぶ。
 * 見つけた見た目の品種がある系統の品種だけを見て、見た目の型の決まっている部分と、見つけた品種それぞれを比べ、
 * 合う割合のいちばん高いものを選ぶ（同じなら、渡した順で前のもの）。
 */
public final class NextGoal {
	private NextGoal() {
	}

	/**
	 * 選んだめあて。
	 *
	 * @param index   {@code candidates} の中の番号
	 * @param clue    いちばんよく合った見つけた品種（親にするとよい）。合う部分が無ければ {@code null}
	 * @param matched 合う部分の数
	 * @param total   決まっている部分の数（系統を除く）
	 */
	public record Pick(int index, VarietyKey clue, int matched, int total) {
	}

	/**
	 * @param candidates まだ見つけていない名前付き品種の見た目の型（図鑑の順）
	 * @param found      見つけた見た目の品種
	 * @return 選んだめあて。見つけた品種のある系統に候補が無ければ {@code null}
	 */
	public static Pick choose(List<VarietyPattern> candidates, Collection<VarietyKey> found) {
		Pick best = null;
		double bestShare = -1;
		for (int i = 0; i < candidates.size(); i++) {
			VarietyPattern p = candidates.get(i);
			int total = p.specificity();
			VarietyKey clue = null;
			int matched = -1;
			for (VarietyKey k : found) {
				if (!k.strain().equals(p.strain())) continue;
				int m = p.matchCount(k);
				if (m > matched) {
					matched = m;
					clue = k;
				}
			}
			if (clue == null) continue;
			double share = total == 0 ? 1 : (double) matched / total;
			if (share > bestShare) {
				bestShare = share;
				best = new Pick(i, matched > 0 ? clue : null, matched, total);
			}
		}
		return best;
	}
}
