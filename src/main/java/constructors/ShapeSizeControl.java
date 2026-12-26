package constructors;

import java.awt.Color;

import constructors.item.ConstructorItem;
import constructors.packet.PacketConstructorSize;
import necesse.engine.GlobalData;
import necesse.engine.input.Control;
import necesse.engine.input.InputEvent;
import necesse.engine.localization.Localization;
import necesse.engine.localization.message.GameMessage;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameFont.FontOptions;
import necesse.inventory.InventoryItem;
import necesse.level.maps.hudManager.floatText.UniqueFloatText;

/**
 * Hotkey that changes the shape size of the selected tool. Acts on the key event itself: isPressed() is only true for one
 * frame, so checking it from Item.tick, which runs 20 times per second, misses most presses.
 */
public class ShapeSizeControl extends Control {

	private final int sizeChange;

	public ShapeSizeControl(int defaultKey, String id, GameMessage text, int sizeChange) {
		super(defaultKey, id, text);
		this.sizeChange = sizeChange;
	}

	@Override
	public void activate(InputEvent event) {
		// The game only resets this in a frame without key events, so the release of a quick tap would count as a press
		this.reset();
		super.activate(event);
		if (this.isPressed() && GlobalData.getCurrentState() instanceof MainGame) {
			MainGame mainGame = (MainGame) GlobalData.getCurrentState();
			if (mainGame.isRunning()) this.changeSize(mainGame.getClient());
		}
	}

	private void changeSize(Client client) {
		PlayerMob player = client.getPlayer();
		if (player == null || player.getLevel() == null || client.hasFocusForm()) return;

		InventoryItem selected = player.getSelectedItem();
		if (selected == null || !(selected.item instanceof ConstructorItem)) return;

		ConstructorItem tool = (ConstructorItem) selected.item;
		tool.modShapeSize(this.sizeChange, selected);
		int size = tool.getShapeSize(selected);
		client.network.sendPacket(new PacketConstructorSize(player.getSelectedSlot(), size));

		String sizeText = Localization.translate("terraformer", "shapeadjustment") + " " + size;
		// Replaces the text of the previous press
		UniqueFloatText text = new UniqueFloatText((int) player.x, (int) player.y - 30, sizeText,
				new FontOptions(16).color(Color.WHITE), "constructorshapesize");
		text.expandTime = 0; // Growing from nothing on every press would make it unreadable during quick taps
		player.getLevel().hudManager.addElement(text);
	}
}
