package com.akf.garden.breeding;

import com.akf.garden.component.GenomeData;
import com.akf.garden.core.appearance.Phenotype;
import com.akf.garden.core.genome.Genome;

import java.util.List;

/**
 * 登録番号の受け継ぎ（設計書 4.8.1）：子は、見た目の形質がすべて純系で、登録品種の親と見た目が同じ時だけ、その親の登録番号を受け継ぐ。
 * 親は渡した順に見る（受粉・自然な掛け合わせは母が先、苗床は入れた順）。
 */
public final class Registration {
	private Registration() {
	}

	/** 受け継ぐ登録番号。受け継がなければ 0。 */
	public static int inherited(Genome child, List<GenomeData> parents) {
		if (!child.isAppearancePure()) return 0;
		Phenotype look = null;
		for (GenomeData parent : parents) {
			if (parent == null || !parent.isRegistered()) continue;
			if (look == null) look = Phenotype.of(child);
			if (Phenotype.of(parent.genome()).equals(look)) return parent.registered();
		}
		return 0;
	}
}
