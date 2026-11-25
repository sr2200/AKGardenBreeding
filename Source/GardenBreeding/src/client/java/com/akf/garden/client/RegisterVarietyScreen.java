package com.akf.garden.client;

import com.akf.garden.network.RegisterVarietyC2S;
import com.akf.garden.state.RegistryState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 品種登録の名前を入れる画面（設計書 4.8.1・6.4）。「登録する」で {@link RegisterVarietyC2S} を送り、結果はサーバーが会話の欄に出す。
 */
public class RegisterVarietyScreen extends Screen {
	private final Screen parent;
	private EditBox name;
	private Button ok;

	public RegisterVarietyScreen(Screen parent) {
		super(Component.translatable("screen.ak_garden.register.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int left = width / 2 - 100;
		int top = height / 2 - 30;
		name = addRenderableWidget(new EditBox(font, left, top, 200, 20, Component.translatable("screen.ak_garden.register.name")));
		name.setMaxLength(RegistryState.MAX_NAME);
		name.setHint(Component.translatable("screen.ak_garden.register.name"));
		name.setResponder(s -> ok.active = RegistryState.validName(s));
		ok = addRenderableWidget(Button.builder(Component.translatable("screen.ak_garden.register.ok"), b -> {
			ClientPlayNetworking.send(new RegisterVarietyC2S(name.getValue()));
			onClose();
		}).bounds(left, top + 28, 98, 20).build());
		ok.active = false;
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> minecraft.gui.setScreen(parent))
				.bounds(left + 102, top + 28, 98, 20).build());
		setInitialFocus(name);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		g.centeredText(font, title, width / 2, height / 2 - 60, 0xFFFFFFFF);
		g.centeredText(font, Component.translatable("screen.ak_garden.register.help", RegistryState.MAX_NAME), width / 2, height / 2 - 46, 0xFFA0A0A0);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
