package com.akf.garden.core.kinship;

import java.util.HashSet;
import java.util.Set;

/**
 * 血の近さと近交（設計書 4.7.1）。血の近さは2株の先祖（2代前まで）を比べて出す。株の番号が 0 の株（番号なし）は、
 * 同じ株とはみなさない。
 *
 * <table>
 *   <tr><th>2株の間がら</th><th>血の近さ</th></tr>
 *   <tr><td>同じ株（自家受粉）・株分けした株どうし</td><td>100%</td></tr>
 *   <tr><td>親と子、両親が同じ兄弟</td><td>50%</td></tr>
 *   <tr><td>片方の親だけ同じ兄弟、祖父母と孫、おじ・おばと甥・姪</td><td>25%</td></tr>
 *   <tr><td>いとこ（祖父母が同じ）</td><td>12%</td></tr>
 *   <tr><td>それより遠い・先祖に同じ株が無い</td><td>0%</td></tr>
 * </table>
 */
public final class Kinship {
	public static final int SAME = 100;
	public static final int CLOSE = 50;
	public static final int HALF = 25;
	public static final int COUSIN = 12;

	private Kinship() {
	}

	/**
	 * 1株：株の番号と先祖。
	 *
	 * @param plantId   株の番号（0 は番号なし）
	 * @param ancestors 親と祖父母
	 */
	public record Relative(long plantId, Ancestors ancestors) {
		public Relative {
			if (ancestors == null) ancestors = Ancestors.NONE;
		}

		Set<Long> parents() {
			return ids(ancestors.father(), ancestors.mother());
		}

		Set<Long> grandparents() {
			return ids(ancestors.fatherFather(), ancestors.fatherMother(), ancestors.motherFather(), ancestors.motherMother());
		}

		private static Set<Long> ids(Ancestor... list) {
			Set<Long> out = new HashSet<>();
			for (Ancestor a : list) {
				if (a != null && a.plantId() != 0L) out.add(a.plantId());
			}
			return out;
		}
	}

	/** 2株の血の近さ（0〜100）。 */
	public static int of(Relative a, Relative b) {
		long idA = a.plantId(), idB = b.plantId();
		if (idA != 0L && idA == idB) return SAME;
		Set<Long> pa = a.parents(), pb = b.parents();
		if (idA != 0L && pb.contains(idA) || idB != 0L && pa.contains(idB)) return CLOSE;
		if (!pa.isEmpty() && pa.equals(pb)) return CLOSE;
		if (intersects(pa, pb)) return HALF;
		Set<Long> ga = a.grandparents(), gb = b.grandparents();
		if (idA != 0L && gb.contains(idA) || idB != 0L && ga.contains(idB)) return HALF;
		if (intersects(pa, gb) || intersects(pb, ga)) return HALF;
		if (intersects(ga, gb)) return COUSIN;
		return 0;
	}

	/**
	 * 子の近交（0〜100）：（血の近さ ＋ 両親の近交の平均 × 血の近さ ÷ 100）÷ 2 を四捨五入。
	 * 自家受粉をくり返すと 50 → 75 → 88、兄弟どうしは 25、関係の無い株どうしは 0。
	 */
	public static int childInbreeding(int kinship, int fatherInbreeding, int motherInbreeding) {
		double parents = (clamp(fatherInbreeding) + clamp(motherInbreeding)) / 2.0;
		double k = clamp(kinship);
		return clamp((int) Math.round((k + parents * k / 100.0) / 2.0));
	}

	private static boolean intersects(Set<Long> x, Set<Long> y) {
		for (Long id : x) {
			if (y.contains(id)) return true;
		}
		return false;
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(100, v));
	}
}
