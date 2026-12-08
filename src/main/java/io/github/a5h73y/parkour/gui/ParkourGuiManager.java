package io.github.a5h73y.parkour.gui;

import de.themoep.inventorygui.GuiPageElement;
import de.themoep.inventorygui.InventoryGui;
import io.github.a5h73y.parkour.Parkour;
import io.github.a5h73y.parkour.other.AbstractPluginReceiver;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Gui Manager used to open and manage GUIs.
 */
public class ParkourGuiManager extends AbstractPluginReceiver {

	private static final String PARKOUR_TITLE_PREFIX = "Parkour - ";

	/**
	 * Every GUI Parkour has created for an online player.
	 * InventoryGui registers Bukkit listeners for a GUI when it is drawn and only unregisters them in destroy(),
	 * so the GUIs are tracked here to make sure none of them (or the Player they reference) outlive the player.
	 */
	private final Map<UUID, List<InventoryGui>> playerGuis = new ConcurrentHashMap<>();

	public ParkourGuiManager(final Parkour parkour) {
		super(parkour);
	}

	/**
	 * Open the specified parkour menu for the player.
	 *
	 * @param player requesting player
	 * @param menu requested menu
	 */
	public void showMenu(Player player, AbstractMenu menu) {
		InventoryGui gui = new InventoryGui(parkour, null,
				PARKOUR_TITLE_PREFIX + menu.getTitle(), menu.getGuiLayout());
		gui.setFiller(new ItemStack(parkour.getParkourConfig().getGuiFillerMaterial(), 1));

		menu.addContent(gui, player);

		gui.addElement(new GuiPageElement('1', new ItemStack(Material.BOOK),
				GuiPageElement.PageAction.FIRST, "Go to first page (current: %page%)"));
		gui.addElement(new GuiPageElement('2', new ItemStack(Material.ARROW),
				GuiPageElement.PageAction.PREVIOUS, "Go to previous page (%prevpage%)"));
		gui.addElement(new GuiPageElement('3', new ItemStack(Material.ARROW),
				GuiPageElement.PageAction.NEXT, "Go to next page (%nextpage%)"));
		gui.addElement(new GuiPageElement('4', new ItemStack(Material.BOOK),
				GuiPageElement.PageAction.LAST, "Go to last page (%pages%)"));

		playerGuis.computeIfAbsent(player.getUniqueId(), uuid -> new ArrayList<>()).add(gui);
		gui.show(player);
	}

	/**
	 * Destroy every Parkour GUI created for the player and clear the player's InventoryGui history.
	 * Called when the player leaves the server, so no GUI listener or static history entry keeps the Player.
	 *
	 * @param player leaving player
	 */
	public void destroyPlayerGuis(Player player) {
		List<InventoryGui> guis = playerGuis.remove(player.getUniqueId());
		if (guis != null) {
			// destroy() is safe to call on a GUI that has already been closed / destroyed
			guis.forEach(InventoryGui::destroy);
		}
		InventoryGui.clearHistory(player);
	}
}
