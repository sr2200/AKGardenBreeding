package com.akf.garden.core.show;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

/**
 * お題の抽選（設計書 7.4.1）：第1〜3回は難しさ 1 まで、第4〜6回は 2 まで、それより後は 3 までのお題から選ぶ。前の回と同じお題は避ける。
 */
public final class ThemePicker {
	private ThemePicker() {
	}

	/** その回（0 から数える）で選べる難しさのいちばん上。 */
	public static int maxDifficulty(int show) {
		return show < 3 ? 1 : show < 6 ? 2 : 3;
	}

	/**
	 * お題を1つ選ぶ。お題が無ければ {@code null}。
	 *
	 * @param show   回（0 から）
	 * @param lastId 前の回のお題の ID（無ければ {@code null}）
	 */
	public static <T> T pick(List<T> themes, ToIntFunction<T> difficulty, Function<T, String> id, int show, String lastId, RandomGenerator random) {
		if (themes.isEmpty()) return null;
		int max = maxDifficulty(show);
		List<T> fit = new ArrayList<>();
		for (T t : themes) if (difficulty.applyAsInt(t) <= max && !id.apply(t).equals(lastId)) fit.add(t);
		if (fit.isEmpty()) for (T t : themes) if (!id.apply(t).equals(lastId)) fit.add(t);
		if (fit.isEmpty()) fit.addAll(themes);
		return fit.get(random.nextInt(fit.size()));
	}
}
