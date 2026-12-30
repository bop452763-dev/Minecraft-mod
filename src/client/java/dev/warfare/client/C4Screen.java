package dev.warfare.client;

import dev.warfare.entity.DeviceEntity;
import dev.warfare.net.Payloads;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The state of a charge: whose it is, whether it is counting down, and for its owner the timer. */
public class C4Screen extends Screen {
	private static final int WIDTH = 220;
	private final DeviceEntity charge;
	private final List<Button> timers = new ArrayList<>();
	private Button stop;
	private Button take;

	public C4Screen(DeviceEntity charge) {
		super(Component.translatable("screen.warfare.c4.title"));
		this.charge = charge;
	}

	private boolean owner() {
		return this.minecraft.player != null && this.minecraft.player.getName().getString().equals(this.charge.ownerName());
	}

	private int top() {
		return Math.max(4, this.height / 2 - 75);
	}

	private void command(int command) {
		ClientPlayNetworking.send(new Payloads.ChargeCommand(this.charge.getId(), command));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
	}

	@Override
	protected void init() {
		this.timers.clear();
		int left = this.width / 2 - WIDTH / 2;
		int y = this.top() + 68;
		if (this.owner()) {
			int i = 0;
			for (int seconds : new int[] {10, 30, 60}) {
				this.timers.add(this.addRenderableWidget(Button.builder(
						Component.translatable("screen.warfare.c4.timer", seconds), b -> this.command(seconds))
						.bounds(left + 8 + i++ * 69, y, 66, 18).build()));
			}
			this.stop = this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.c4.stop"),
					b -> this.command(0)).bounds(left + 8, y + 22, 101, 18).build());
			this.take = this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.c4.take"), b -> {
				this.command(-1);
				this.onClose();
			}).bounds(left + 111, y + 22, 101, 18).build());
		}
		this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.c4.close"), b -> this.onClose())
				.bounds(this.width / 2 - 50, y + 46, 100, 18).build());
		this.refresh();
	}

	private void refresh() {
		if (this.stop == null) return;
		this.stop.active = this.charge.timer() >= 0;
		this.take.active = this.charge.timer() < 0;
	}

	@Override
	public void tick() {
		if (this.charge.isRemoved()) this.onClose();
		this.refresh();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		int left = this.width / 2 - WIDTH / 2;
		int top = this.top();
		int height = 140;
		graphics.fill(left, top, left + WIDTH, top + height, 0xE0101410);
		graphics.outline(left, top, WIDTH, height, 0xFF8A2A20);
		graphics.centeredText(this.font, this.title, this.width / 2, top + 8, 0xFFFFD080);
		graphics.centeredText(this.font, Component.translatable("screen.warfare.c4.owner", this.charge.ownerName()),
				this.width / 2, top + 22, 0xFFA8B098);

		// The display of the device.
		int timer = this.charge.timer();
		graphics.fill(left + 16, top + 34, left + WIDTH - 16, top + 62, 0xFF06140A);
		boolean blink = timer >= 0 && timer / 5 % 2 == 0;
		graphics.fill(left + 22, top + 45, left + 28, top + 51, timer < 0 ? 0xFF308030 : blink ? 0xFFFF4030 : 0xFF501410);
		Component line = timer < 0 ? Component.translatable("screen.warfare.c4.idle")
				: Component.translatable("screen.warfare.c4.running", String.format("%.1f", timer / 20f));
		graphics.centeredText(this.font, line, this.width / 2 + 6, top + 44, timer < 0 ? 0xFF60FF60 : 0xFFFF5040);
		if (timer >= 0) {
			int length = Math.min(WIDTH - 40, timer * (WIDTH - 40) / 1200);
			graphics.fill(left + 20, top + 57, left + 20 + length, top + 59, 0xFFFF5040);
		}
		if (!this.owner()) {
			graphics.centeredText(this.font, Component.translatable("screen.warfare.c4.foreign"), this.width / 2,
					top + 78, 0xFFFFB040);
			graphics.centeredText(this.font, Component.translatable("screen.warfare.c4.foreign2"), this.width / 2,
					top + 90, 0xFFFFB040);
		}
		super.extractRenderState(graphics, mouseX, mouseY, partial);
	}
}
