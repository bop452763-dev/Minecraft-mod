package dev.warfare.client;

import dev.warfare.net.Payloads;
import dev.warfare.registry.ModItems;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.ItemStack;

/**
 * The defusal game: a marker runs along the bar, and the jump key stops it. In the green zone a step is done,
 * outside it is a slip. The world stays visible behind, and the screen does not pause it.
 */
public class DefuseScreen extends Screen {
	private static final int BAR = 200;
	private Payloads.DefuseState state;
	private int ticks;
	/** Where the marker was last drawn: this is what the player saw when pressing. */
	private float marker;
	/** Ticks since the last press, for the tool to dip. */
	private int pressed = 100;
	/** Ticks until the screen closes once the work is over, -1 while it goes on. */
	private int closing = -1;

	public DefuseScreen(Payloads.DefuseState state) {
		super(Component.translatable("screen.warfare.defuse.title"));
		this.state = state;
	}

	public static void receive(Payloads.DefuseState state) {
		Minecraft client = Minecraft.getInstance();
		if (client.gui.screen() instanceof DefuseScreen open) {
			open.update(state);
		} else if (state.status() == Payloads.DefuseState.OPEN) {
			client.gui.setScreen(new DefuseScreen(state));
		}
	}

	private void update(Payloads.DefuseState next) {
		this.state = next;
		switch (next.status()) {
			case Payloads.DefuseState.DONE, Payloads.DefuseState.FAILED -> this.closing = 24;
			case Payloads.DefuseState.LOST -> this.closing = 0;
			default -> this.closing = -1;
		}
	}

	public Payloads.DefuseState state() {
		return this.state;
	}

	/** How far the animation has run, for the tool in the hand. */
	public float time(float partial) {
		return this.ticks + partial;
	}

	/** Stops the marker at a place of the bar, from 0 to 1. */
	public void press(float position) {
		if (this.closing >= 0) return;
		this.pressed = 0;
		ClientPlayNetworking.send(new Payloads.DefuseInput(this.state.entity(), position));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
	}

	private int top() {
		return Math.max(4, this.height - 150);
	}

	@Override
	protected void init() {
		int y = this.top() + 86;
		this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.defuse.act"),
				b -> this.press(this.marker)).bounds(this.width / 2 - 102, y, 100, 18).build());
		this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.defuse.cancel"),
				b -> this.onClose()).bounds(this.width / 2 + 2, y, 100, 18).build());
	}

	@Override
	public void tick() {
		this.ticks++;
		this.pressed++;
		if (this.closing >= 0) {
			if (this.closing-- == 0) this.onClose();
		} else if (this.ticks % 8 == 0 && this.minecraft.player != null) {
			this.minecraft.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.minecraft.options.keyJump.matches(event)) {
			this.press(this.marker);
			return true;
		}
		return super.keyPressed(event);
	}

	/** Leaving the screen in any way gives the work up. */
	@Override
	public void removed() {
		if (this.closing < 0) ClientPlayNetworking.send(new Payloads.DefuseInput(this.state.entity(), -1f));
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		int status = this.state.status();
		if (this.closing < 0) {
			float t = (this.ticks + partial) % this.state.period() / this.state.period();
			this.marker = t < 0.5f ? t * 2 : 2 - t * 2;
		}
		int cx = this.width / 2;
		int top = this.top();
		int left = cx - BAR / 2;
		Component title = Component.translatable("screen.warfare.defuse.of",
				Component.translatable("entity.warfare." + this.state.device()));
		Component hint = Component.translatable("screen.warfare.defuse.hint",
				this.minecraft.options.keyJump.getTranslatedKeyMessage());
		// Long names and other languages widen the panel.
		int width = Math.max(BAR + 24, Math.max(this.font.width(title), this.font.width(hint)) + 16);
		graphics.fill(cx - width / 2, top, cx + width / 2, top + 108, 0xD0101410);
		graphics.outline(cx - width / 2, top, width, 108, 0xFF6B7F3A);
		graphics.centeredText(this.font, title, cx, top + 6, 0xFFFFD080);

		// The steps.
		int stages = this.state.stages();
		for (int i = 0; i < stages; i++) {
			int x = cx - stages * 8 + i * 16;
			graphics.fill(x + 2, top + 18, x + 14, top + 24, i < this.state.stage() ? 0xFF4CD04C : 0xFF3A4034);
		}

		// The bar, its green zone, the marker and the tool above it.
		int bar = top + 48;
		graphics.fill(left - 1, bar - 1, left + BAR + 1, bar + 13, 0xFF000000);
		graphics.fill(left, bar, left + BAR, bar + 12, 0xFF2A2E28);
		int from = left + Math.round((this.state.center() - this.state.zone() / 2) * BAR);
		int to = left + Math.round((this.state.center() + this.state.zone() / 2) * BAR);
		graphics.fill(from, bar, to, bar + 12, 0xFF2E8B3A);
		graphics.fill((from + to) / 2, bar, (from + to) / 2 + 1, bar + 12, 0xFF9BE8A0);
		int x = left + Math.round(this.marker * BAR);
		graphics.fill(x - 1, bar - 3, x + 2, bar + 15, 0xFFFFFFFF);
		int dip = this.pressed < 5 ? 5 - this.pressed : 0;
		graphics.item(new ItemStack(ModItems.DEFUSAL_KIT), x - 8, bar - 22 + dip);

		Component line;
		int colour = 0xFFFFFFFF;
		if (status == Payloads.DefuseState.DONE) {
			line = Component.translatable("screen.warfare.defuse.done");
			colour = 0xFF60FF60;
		} else if (status == Payloads.DefuseState.FAILED) {
			line = Component.translatable("screen.warfare.defuse.failed");
			colour = 0xFFFF5040;
		} else if (status == Payloads.DefuseState.MISS) {
			line = Component.translatable("screen.warfare.defuse.miss");
			colour = 0xFFFFB040;
		} else {
			line = hint;
		}
		graphics.centeredText(this.font, line, cx, top + 66, colour);
		graphics.centeredText(this.font, Component.translatable("screen.warfare.defuse.stage",
				Math.min(this.state.stage() + 1, stages), stages, this.state.mistakes()), cx, top + 76, 0xFFA8B098);
		super.extractRenderState(graphics, mouseX, mouseY, partial);
	}
}
