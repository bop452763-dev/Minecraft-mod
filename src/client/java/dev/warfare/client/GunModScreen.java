package dev.warfare.client;

import dev.warfare.item.AttachmentItem;
import dev.warfare.item.Attachment;
import dev.warfare.item.GunItem;
import dev.warfare.item.Loadout;
import dev.warfare.item.Slot;
import dev.warfare.net.Payloads;
import dev.warfare.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Working on the gun in hand: it is turned aside (see GunAnim) and every slot has a button that puts on the next
 * attachment from the inventory. The world stays visible behind.
 */
public class GunModScreen extends Screen {
	private static final int WIDTH = 150;
	/** What the buttons were built for, to notice when the server changed the gun. */
	private String shown = "";

	public GunModScreen() {
		super(Component.translatable("screen.warfare.modify.title"));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
	}

	private ItemStack gun() {
		LocalPlayer player = this.minecraft.player;
		return player != null && player.getMainHandItem().getItem() instanceof GunItem ? player.getMainHandItem() : ItemStack.EMPTY;
	}

	private static String describe(Loadout loadout, LocalPlayer player) {
		StringBuilder text = new StringBuilder(loadout.gun.id).append(loadout.ammo);
		for (Slot slot : Slot.values()) text.append(loadout.get(slot));
		// Picking something up can make a button usable.
		for (Attachment attachment : Attachment.values()) {
			text.append(player.getInventory().countItem(ModItems.attachment(attachment)) > 0 ? '1' : '0');
		}
		return text.toString();
	}

	private static Component name(Attachment attachment) {
		return Component.translatable("item.warfare." + attachment.id);
	}

	@Override
	protected void init() {
		ItemStack stack = this.gun();
		if (stack.isEmpty()) return;
		Loadout loadout = Loadout.of(stack);
		this.shown = describe(loadout, this.minecraft.player);
		int y = 22;
		for (Slot slot : Slot.values()) {
			Attachment current = loadout.get(slot);
			boolean possible = current != null;
			for (Attachment a : Attachment.values()) {
				if (a.slot == slot && a.fits(loadout.gun) && (this.minecraft.player.hasInfiniteMaterials()
						|| this.minecraft.player.getInventory().countItem(ModItems.attachment(a)) > 0)) possible = true;
			}
			Component value = current == null ? Component.literal("—") : name(current);
			Button button = Button.builder(Component.translatable("screen.warfare.modify." + slot.id, value),
					b -> ClientPlayNetworking.send(new Payloads.Attach(slot.ordinal()))).bounds(6, y, WIDTH, 18).build();
			button.active = possible;
			this.addRenderableWidget(button);
			y += 20;
		}
		Component ammo = ModItems.ammo(loadout.gun.ammo, loadout.ammo).getDefaultInstance().getHoverName();
		this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.modify.ammo", ammo),
				b -> ClientPlayNetworking.send(new Payloads.Action(Payloads.Action.AMMO_KIND))).bounds(6, y + 4, WIDTH, 18).build());
		this.addRenderableWidget(Button.builder(Component.translatable("screen.warfare.modify.done"), b -> this.onClose())
				.bounds(6, y + 26, WIDTH, 18).build());
	}

	@Override
	public void tick() {
		ItemStack stack = this.gun();
		if (stack.isEmpty()) {
			this.onClose();
			return;
		}
		if (!describe(Loadout.of(stack), this.minecraft.player).equals(this.shown)) this.rebuildWidgets();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (GunController.modifyKey.matches(event)) {
			this.onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
		ItemStack stack = this.gun();
		if (stack.isEmpty()) return;
		Loadout loadout = Loadout.of(stack);
		Loadout bare = Loadout.of(loadout.gun);
		graphics.fill(2, 2, WIDTH + 10, 18, 0xA0000000);
		graphics.text(this.font, this.title, 6, 6, 0xFFFFD080, true);

		List<Component> lines = new ArrayList<>();
		lines.add(stack.getItem().getName(stack).copy().withStyle(ChatFormatting.GOLD));
		lines.add(value("damage", trim(loadout.damage) + (loadout.pellets > 1 ? " x" + loadout.pellets : ""),
				loadout.damage * loadout.pellets, bare.damage * bare.pellets, true));
		lines.add(value("recoil", trim(loadout.recoil), loadout.recoil, bare.recoil, false));
		lines.add(value("hip", trim(loadout.hipSpread) + "°", loadout.hipSpread, bare.hipSpread, false));
		lines.add(value("aim", trim(loadout.aimSpread) + "°", loadout.aimSpread, bare.aimSpread, false));
		lines.add(value("range", String.valueOf(loadout.range), loadout.range, bare.range, true));
		lines.add(value("magazine", String.valueOf(loadout.magazine), loadout.magazine, bare.magazine, true));
		lines.add(value("reload", trim(loadout.reload / 20f), loadout.reload, bare.reload, false));
		lines.add(value("loudness", Math.round(loadout.loudness * 100) + "%", loadout.loudness, bare.loudness, false));
		int width = 0;
		for (Component line : lines) width = Math.max(width, this.font.width(line));
		int left = this.width - width - 12;
		graphics.fill(left, 2, this.width - 2, 8 + lines.size() * 11, 0xA0000000);
		for (int i = 0; i < lines.size(); i++) graphics.text(this.font, lines.get(i), left + 5, 6 + i * 11, 0xFFFFFFFF, true);

		super.extractRenderState(graphics, mouseX, mouseY, partial);

		// What the hovered slot's attachment does.
		for (Slot slot : Slot.values()) {
			int y = 22 + slot.ordinal() * 20;
			Attachment attachment = loadout.get(slot);
			if (attachment == null || mouseX < 6 || mouseX >= 6 + WIDTH || mouseY < y || mouseY >= y + 18) continue;
			List<Component> effects = AttachmentItem.effects(attachment);
			int w = 0;
			for (Component line : effects) w = Math.max(w, this.font.width(line));
			graphics.fill(WIDTH + 12, y, WIDTH + 22 + w, y + 6 + effects.size() * 10, 0xF0100010);
			for (int i = 0; i < effects.size(); i++) {
				graphics.text(this.font, effects.get(i), WIDTH + 17, y + 4 + i * 10, 0xFFFFFFFF, true);
			}
		}
	}

	private static String trim(float value) {
		String text = String.format(java.util.Locale.ROOT, "%.2f", value);
		return text.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	/** A stat line, green when the attachments and ammo made it better and red when worse. */
	private static Component value(String stat, String text, float now, float base, boolean moreIsBetter) {
		ChatFormatting colour = Math.abs(now - base) < 0.001f ? ChatFormatting.WHITE
				: now > base == moreIsBetter ? ChatFormatting.GREEN : ChatFormatting.RED;
		return Component.translatable("screen.warfare.modify.stat." + stat, Component.literal(text).withStyle(colour));
	}
}
