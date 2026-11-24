package com.akf.garden.core.inherit;

import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.Haplotype;

import java.util.random.RandomGenerator;

/**
 * 掛け合わせ1回分（設計書 4.3・4.4）：父と母から交叉で1組ずつ受け取り、突然変異をかけて子を作る。
 * 同じ株どうし（自家受粉）でもよい。
 */
public final class Breeding {
	private Breeding() {
	}

	public static Genome child(Genome father, Genome mother, CrossoverSettings crossover, MutationRates rates, RandomGenerator random) {
		Haplotype fromFather = Mutation.apply(Crossover.gamete(father, crossover, random), rates, random);
		Haplotype fromMother = Mutation.apply(Crossover.gamete(mother, crossover, random), rates, random);
		return new Genome(fromFather, fromMother);
	}
}
