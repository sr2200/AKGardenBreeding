package com.akf.garden.core.kinship;

import java.util.ArrayList;
import java.util.List;

/**
 * 親と祖父母（2代前まで、6株）の記録（設計書 5.2.2 の {@code ancestors}）。分からない所は {@code null}。
 * 野生の花から取った株は、先祖を持たない（{@link #NONE}）。
 */
public record Ancestors(Ancestor father, Ancestor mother,
						Ancestor fatherFather, Ancestor fatherMother,
						Ancestor motherFather, Ancestor motherMother) {
	public static final Ancestors NONE = new Ancestors(null, null, null, null, null, null);

	/**
	 * 子の先祖：父と母、その親が祖父母になる。
	 *
	 * @param father          父の株
	 * @param fatherAncestors 父の先祖
	 * @param mother          母の株
	 * @param motherAncestors 母の先祖
	 */
	public static Ancestors ofChild(Ancestor father, Ancestors fatherAncestors, Ancestor mother, Ancestors motherAncestors) {
		Ancestors f = fatherAncestors == null ? NONE : fatherAncestors;
		Ancestors m = motherAncestors == null ? NONE : motherAncestors;
		return new Ancestors(father, mother, f.father, f.mother, m.father, m.mother);
	}

	public boolean isEmpty() {
		return father == null && mother == null && fatherFather == null && fatherMother == null
				&& motherFather == null && motherMother == null;
	}

	/** 記録のある先祖（父・母・父の父・父の母・母の父・母の母の順）。 */
	public List<Ancestor> known() {
		List<Ancestor> out = new ArrayList<>(6);
		for (Ancestor a : new Ancestor[]{father, mother, fatherFather, fatherMother, motherFather, motherMother}) {
			if (a != null) out.add(a);
		}
		return out;
	}
}
