package com.akf.garden.core.fitness;

import java.util.List;

/**
 * 適合度（設計書 4.5）と、合わない理由。
 *
 * @param value   0〜100
 * @param misfits 合わない理由（減点の大きい順ではなく、適応の順）。虫めがねで「寒すぎる」などと出すのに使う
 */
public record Fitness(int value, List<Misfit> misfits) {
	public Fitness {
		value = Math.max(0, Math.min(100, value));
		misfits = misfits == null ? List.of() : List.copyOf(misfits);
	}

	public FitnessClass fitnessClass() {
		return FitnessClass.of(value);
	}

	/**
	 * 合わない理由1つ。
	 *
	 * @param adaptation どの適応か
	 * @param lacking    {@code true} なら足りない（「寒すぎる」）、{@code false} なら強すぎる（「暑さに強すぎて合わない」）
	 * @param amount     足りない・強すぎる分（1〜6）
	 */
	public record Misfit(Adaptation adaptation, boolean lacking, int amount) {
	}
}
