package com.akf.garden.client;

import com.akf.garden.core.appearance.Traits.Depth;
import com.akf.garden.core.appearance.Traits.Form;
import com.akf.garden.core.appearance.Traits.Pattern;
import com.akf.garden.core.appearance.Traits.Size;
import com.akf.garden.core.fitness.Adaptation;
import com.akf.garden.core.goal.Goal;
import com.akf.garden.data.GardenColors;
import com.akf.garden.item.GoalTagItem;
import com.akf.garden.network.GoalWriteC2S;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * 目標の札を書く画面（設計書 4.9）。項目ごとのボタンを押すと「どれでもよい → 値 → …」と変わる。「書く」で
 * {@link GoalWriteC2S} を送り、サーバーが手の札に書く。
 */
public class GoalTagScreen extends Screen {
	private static final int ROW_H = 22;
	private static final int BUTTON_W = 220;

	private final InteractionHand hand;
	private Goal goal;

	private Button colorButton, depthButton, formButton, sizeButton, patternButton;
	private final List<Button> strengthenButtons = new ArrayList<>();

	public GoalTagScreen(InteractionHand hand, Goal goal) {
		super(Component.translatable("screen.ak_garden.goal.title"));
		this.hand = hand;
		this.goal = goal == null ? Goal.ANY : goal;
	}

	private int top() {
		return height / 2 - 90;
	}

	@Override
	protected void init() {
		int left = width / 2 - BUTTON_W / 2;
		int y = top() + 20;
		colorButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			goal = goal.withColor(next(colors(), goal.color()));
			refresh();
		}).bounds(left, y, BUTTON_W, 20).build());
		depthButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			goal = goal.withDepth(next(List.of(Depth.values()), goal.depth()));
			refresh();
		}).bounds(left, y += ROW_H, BUTTON_W, 20).build());
		formButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			goal = goal.withForm(next(List.of(Form.values()), goal.form()));
			refresh();
		}).bounds(left, y += ROW_H, BUTTON_W, 20).build());
		sizeButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			goal = goal.withSize(next(List.of(Size.values()), goal.size()));
			refresh();
		}).bounds(left, y += ROW_H, BUTTON_W, 20).build());
		patternButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
			goal = goal.withPattern(next(List.of(Pattern.values()), goal.pattern()));
			refresh();
		}).bounds(left, y += ROW_H, BUTTON_W, 20).build());
		y += ROW_H + 12;
		strengthenButtons.clear();
		Adaptation[] adaptations = Adaptation.values();
		int w = (BUTTON_W - (adaptations.length - 1) * 2) / adaptations.length;
		for (int i = 0; i < adaptations.length; i++) {
			Adaptation a = adaptations[i];
			strengthenButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
				goal = goal.withStrengthen(a, !goal.strengthen().contains(a));
				refresh();
			}).bounds(left + i * (w + 2), y, w, 20).build()));
		}
		y += ROW_H + 8;
		addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.goal.write"), b -> {
			ClientPlayNetworking.send(new GoalWriteC2S(hand == InteractionHand.OFF_HAND, goal));
			onClose();
		}).bounds(left, y, BUTTON_W / 2 - 2, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
				.bounds(left + BUTTON_W / 2 + 2, y, BUTTON_W / 2 - 2, 20).build());
		refresh();
	}

	private static List<String> colors() {
		List<String> out = new ArrayList<>();
		for (String c : GardenColors.get().colors()) out.add(c);
		return out;
	}

	/** どれでもよい（{@code null}）→ 1つ目 → … → 最後 → どれでもよい。 */
	private static <T> T next(List<T> values, T now) {
		if (now == null) return values.getFirst();
		int i = values.indexOf(now);
		return i < 0 || i + 1 >= values.size() ? null : values.get(i + 1);
	}

	private void refresh() {
		colorButton.setMessage(row("color", goal.color(), c -> "flower.ak_garden.color." + c));
		depthButton.setMessage(row("depth", goal.depth(), d -> "flower.ak_garden.depth." + d.id()));
		formButton.setMessage(row("form", goal.form(), f -> "flower.ak_garden.form." + f.id()));
		sizeButton.setMessage(row("size", goal.size(), s -> "flower.ak_garden.size." + s.id()));
		patternButton.setMessage(row("pattern", goal.pattern(), p -> "flower.ak_garden.pattern." + p.id()));
		Adaptation[] adaptations = Adaptation.values();
		for (int i = 0; i < strengthenButtons.size(); i++) {
			Adaptation a = adaptations[i];
			Component name = Component.translatable("flower.ak_garden.adaptation." + a.id());
			strengthenButtons.get(i).setMessage(goal.strengthen().contains(a)
					? Component.translatable("screen.ak_garden.goal.on", name) : name);
		}
	}

	private static <T> Component row(String item, T value, Function<T, String> key) {
		Component shown = value == null ? Component.translatable("screen.ak_garden.goal.any")
				: Component.translatableWithFallback(key.apply(value), String.valueOf(value));
		return Component.translatable("screen.ak_garden.goal." + item, shown);
	}

	@Override
	public void tick() {
		// 札が手から離れたら閉じる
		if (minecraft == null || minecraft.player == null || !(minecraft.player.getItemInHand(hand).getItem() instanceof GoalTagItem)) onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		int top = top();
		g.centeredText(font, title, width / 2, top + 4, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("screen.ak_garden.goal.strengthen"), width / 2, top + 20 + ROW_H * 5 + 1, 0xFFA0E0A0);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
