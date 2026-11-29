package com.akf.garden.test.client;

import com.akf.garden.client.AlmanacScreen;
import com.akf.garden.client.GoalTagScreen;
import com.akf.garden.client.RegisterVarietyScreen;
import com.akf.garden.network.AlmanacS2C;
import com.akf.garden.state.PlayerAlmanac;
import com.akf.garden.test.AutotestReport;
import com.akf.garden.test.CaseResult;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.InteractionHand;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Screens of the mod (design 6・5.2): every button inside the window, the tab labels inside their buttons, at several
 * window sizes and GUI scales, in Japanese and English. Screenshots (build/autotest/screenshots) are for a person to look at.
 */
final class ClientScreenCases {
	static final String LANGUAGE = "ja_jp";
	/** Window width, height and GUI scale (0 = auto, the largest that fits). */
	private static final int[][] SIZES = {{854, 480, 0}, {854, 480, 1}, {1280, 720, 0}, {1920, 1080, 0}, {1920, 1080, 4}};
	private static final String[] TABS = {"varieties", "named", "records", "diary", "family", "registry"};

	private ClientScreenCases() {
	}

	/** The almanac: six tabs whose labels fit, every button inside the window, at each size (0.0.25・stage 11). */
	static void almanac(ClientGameTestContext context, CaseResult.Builder result) {
		List<String> problems = new ArrayList<>();
		try {
			for (String language : new String[] {LANGUAGE, "en_us"}) {
				setLanguage(context, language);
				for (int[] size : SIZES) {
					resize(context, size);
					context.setScreen(() -> new AlmanacScreen(sampleAlmanac(), new AlmanacS2C.NextGoalView(AlmanacS2C.NextGoalView.START, "", "", 0, 0), true));
					context.waitTicks(2);
					for (String tab : TABS) {
						context.clickScreenButton("screen.ak_garden.almanac.tab." + tab);
						context.waitTicks(1);
						String where = String.format(Locale.ROOT, "%s %dx%d GUI %s %s", language, size[0], size[1], size[2] == 0 ? "auto" : size[2], tab);
						problems.addAll(layoutProblems(context, where, 6));
						problems.addAll(lineStartProblems(context, where));
						if (language.equals(LANGUAGE) && (size == SIZES[0] || (size == SIZES[4] && tab.equals("varieties")))) {
							screenshot(context, result, String.format(Locale.ROOT, "almanac_%s_%dx%d_gui%d", tab, size[0], size[1], size[2]));
						}
					}
				}
			}
		} finally {
			restore(context);
		}
		if (!problems.isEmpty()) throw new AssertionError(problems.size() + " layout problems: " + String.join(" / ", problems.subList(0, Math.min(8, problems.size()))));
	}

	/** The goal tag screen and the variety registration screen fit the window (stage 5・6). */
	static void otherScreens(ClientGameTestContext context, TestSingleplayerContext world, CaseResult.Builder result) {
		List<String> problems = new ArrayList<>();
		// The goal tag screen closes when the tag is not in the hand.
		world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(p ->
				p.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.akf.garden.registry.ModItems.GOAL_TAG))));
		context.waitTicks(3);
		try {
			setLanguage(context, LANGUAGE);
			Object[][] screens = {{"goal_tag", (Supplier<Screen>) () -> new GoalTagScreen(InteractionHand.MAIN_HAND, null)},
					{"register_variety", (Supplier<Screen>) () -> new RegisterVarietyScreen(null)}};
			for (Object[] s : screens) {
				for (int[] size : SIZES) {
					resize(context, size);
					@SuppressWarnings("unchecked") Supplier<Screen> make = (Supplier<Screen>) s[1];
					context.setScreen(make::get);
					context.waitTicks(2);
					problems.addAll(layoutProblems(context, String.format(Locale.ROOT, "%s %dx%d GUI %s", s[0], size[0], size[1], size[2] == 0 ? "auto" : size[2]), 0));
					if (size == SIZES[0] || size == SIZES[4]) screenshot(context, result, String.format(Locale.ROOT, "%s_%dx%d_gui%d", s[0], size[0], size[1], size[2]));
				}
			}
		} finally {
			restore(context);
			world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(p -> p.setItemInHand(InteractionHand.MAIN_HAND,
					net.minecraft.world.item.ItemStack.EMPTY)));
		}
		if (!problems.isEmpty()) throw new AssertionError(problems.size() + " layout problems: " + String.join(" / ", problems.subList(0, Math.min(8, problems.size()))));
	}

	/** The config screen (YACL), for a person to look at. */
	static void configScreenshot(ClientGameTestContext context, CaseResult.Builder result) {
		try {
			setLanguage(context, LANGUAGE);
			context.setScreen(() -> com.akf.garden.client.config.ConfigScreen.create(null));
			context.waitTicks(3);
			screenshot(context, result, "config_854x480");
		} finally {
			restore(context);
		}
	}

	/**
	 * Visible widgets outside the window, and (for the first {@code labelled} buttons) labels wider than the button.
	 */
	private static List<String> layoutProblems(ClientGameTestContext context, String where, int labelled) {
		return context.computeOnClient(client -> {
			List<String> out = new ArrayList<>();
			Screen screen = client.gui.screen();
			if (screen == null) {
				out.add(where + ": no screen");
				return out;
			}
			int buttons = 0;
			for (var child : screen.children()) {
				if (!(child instanceof AbstractWidget w) || !w.visible) continue;
				String name = w.getMessage().getString();
				if (w.getX() < 0 || w.getY() < 0 || w.getX() + w.getWidth() > screen.width || w.getY() + w.getHeight() > screen.height) {
					out.add(String.format(Locale.ROOT, "%s: \"%s\" is outside the window (%d,%d %dx%d in %dx%d)", where, name, w.getX(), w.getY(),
							w.getWidth(), w.getHeight(), screen.width, screen.height));
				}
				if (w instanceof Button && buttons++ < labelled && client.font.width(w.getMessage()) > w.getWidth() - 4) {
					out.add(String.format(Locale.ROOT, "%s: the label \"%s\" (%d) does not fit its button (%d)", where, name, client.font.width(w.getMessage()), w.getWidth()));
				}
			}
			return out;
		});
	}

	/** Lines of the almanac that start with "、", "。" and the like (Japanese line breaking). "？" is left out: it marks a named variety not found yet. */
	private static List<String> lineStartProblems(ClientGameTestContext context, String where) {
		return context.computeOnClient(client -> {
			List<String> out = new ArrayList<>();
			try {
				var field = AlmanacScreen.class.getDeclaredField("lines");
				field.setAccessible(true);
				for (Object line : (List<?>) field.get(client.gui.screen())) {
					var text = line.getClass().getDeclaredMethod("text");
					text.setAccessible(true);
					StringBuilder b = new StringBuilder();
					((net.minecraft.util.FormattedCharSequence) text.invoke(line)).accept((i, style, cp) -> {
						b.appendCodePoint(cp);
						return true;
					});
					if (!b.isEmpty() && "、。，．・：；）」』】〕〉》".indexOf(b.codePointAt(0)) >= 0) out.add(where + ": a line starts with \"" + b + "\"");
				}
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			return out;
		});
	}

	private static PlayerAlmanac sampleAlmanac() {
		PlayerAlmanac almanac = new PlayerAlmanac();
		String[] colors = {"red", "orange", "yellow", "white", "pink", "purple", "blue"};
		for (String strain : new String[] {"tulip", "daisy", "bell", "rose"}) {
			for (int i = 0; i < colors.length; i++) {
				almanac.recordBloom(strain + "/" + colors[i] + "/normal/" + (i % 2 == 0 ? "single" : "double") + "/medium/plain/none", 1 + i, i);
			}
		}
		return almanac;
	}

	private static void resize(ClientGameTestContext context, int[] size) {
		context.getInput().resizeWindow(size[0], size[1]);
		context.runOnClient(client -> {
			client.options.guiScale().set(size[2]);
			client.resizeGui();
		});
		context.waitTicks(2);
	}

	private static void restore(ClientGameTestContext context) {
		context.setScreen(() -> null);
		resize(context, new int[] {854, 480, 0});
	}

	static void setLanguage(ClientGameTestContext context, String code) {
		if (code.equals(context.computeOnClient(client -> client.getLanguageManager().getSelected()))) return;
		var reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(code);
			client.options.languageCode = code;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone(), 2400);
		// The loading overlay fades out after the reload and takes the input until it is gone.
		context.waitFor(client -> client.gui.overlay() == null, 2400);
		context.waitTicks(5);
	}

	static void screenshot(ClientGameTestContext context, CaseResult.Builder result, String name) {
		String file = name.replaceAll("[^A-Za-z0-9_.-]", "_");
		// The mouse in the middle of the window would show a tooltip over the screen.
		context.getInput().setCursorPos(1, 1);
		context.runOnClient(client -> client.gui.toastManager().clear());
		context.waitTicks(1);
		Path taken = context.takeScreenshot(file);
		Path target = AutotestReport.directory().resolve("screenshots").resolve(file + ".png");
		try {
			Files.createDirectories(target.getParent());
			Files.copy(taken, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new RuntimeException("Could not copy the screenshot " + taken, e);
		}
		result.screenshot("screenshots/" + file + ".png");
	}
}
