package com.akf.garden.breeding;

import net.minecraft.util.RandomSource;

import java.util.random.RandomGenerator;

/** Minecraft の乱数を、{@code core/} に渡す {@link RandomGenerator} にする。 */
public final class Randoms {
	private Randoms() {
	}

	public static RandomGenerator of(RandomSource source) {
		return source::nextLong;
	}
}
