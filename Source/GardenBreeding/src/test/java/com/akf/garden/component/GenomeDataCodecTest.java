package com.akf.garden.component;

import com.akf.garden.core.fitness.LandStreak;
import com.akf.garden.core.fitness.LastBloom;
import com.akf.garden.core.genome.Genome;
import com.akf.garden.core.genome.GenomeNotation;
import com.akf.garden.core.genome.Haplotype;
import com.akf.garden.core.genome.Locus;
import com.akf.garden.core.kinship.Ancestor;
import com.akf.garden.core.kinship.Ancestors;
import com.akf.garden.core.kinship.Lineage;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.*;

/** 設計書 10章：でたらめな遺伝子（変異の印つき）を、文字と {@code genome} の保存の形で書いて読み直しても、元と同じになる。 */
class GenomeDataCodecTest {
	private static Haplotype randomHaplotype(RandomGenerator random) {
		int[] values = new int[Locus.COUNT];
		for (Locus locus : Locus.values()) values[locus.index()] = random.nextInt(locus.kind().maxValue() + 1);
		return Haplotype.of(values, random.nextInt(1 << Locus.COUNT));
	}

	private static Genome randomGenome(RandomGenerator random) {
		return new Genome(randomHaplotype(random), randomHaplotype(random));
	}

	@Test
	void notationRoundTrips() {
		SplittableRandom random = new SplittableRandom(1);
		for (int i = 0; i < 2000; i++) {
			Genome g = randomGenome(random);
			String text = GenomeNotation.format(g);
			assertEquals(g, GenomeNotation.parseGenome(text), text);
		}
	}

	@Test
	void genomeCodecRoundTrips() {
		SplittableRandom random = new SplittableRandom(2);
		for (int i = 0; i < 2000; i++) {
			Genome g = randomGenome(random);
			var json = GenomeData.GENOME_CODEC.encodeStart(JsonOps.INSTANCE, g).getOrThrow();
			assertEquals(g, GenomeData.GENOME_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), json.toString());
		}
	}

	@Test
	void genomeDataWithEveryFieldRoundTrips() {
		SplittableRandom random = new SplittableRandom(3);
		for (int i = 0; i < 300; i++) {
			Ancestor father = new Ancestor(random.nextLong(1, Long.MAX_VALUE), "tulip/red/normal/single/medium/plain/none", random.nextBoolean());
			Ancestor mother = new Ancestor(random.nextLong(1, Long.MAX_VALUE), "rose/white/pale/double/large/picotee/none", random.nextBoolean());
			LandStreak streak = new LandStreak("minecraft:plains", random.nextInt(5), random.nextInt(5, 20));
			GenomeData data = new GenomeData(GenomeData.FORMAT, randomGenome(random), random.nextInt(20), random.nextInt(20, 60),
					random.nextLong(0, Long.MAX_VALUE), new Ancestors(father, mother, null, mother, father, null), random.nextInt(101), Lineage.NONE,
					random.nextBoolean() ? streak : null, random.nextBoolean() ? new LastBloom("minecraft:desert", random.nextInt(101), streak) : null,
					random.nextInt(30), random.nextInt(3));
			var json = GenomeData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
			assertEquals(data, GenomeData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), json.toString());
		}
	}
}
