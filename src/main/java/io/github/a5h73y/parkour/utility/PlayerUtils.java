package io.github.a5h73y.parkour.utility;

import java.util.UUID;

import com.cryptomorin.xseries.XPotion;
import io.github.a5h73y.parkour.Parkour;
import io.github.a5h73y.parkour.database.DatabaseManager;
import io.github.a5h73y.parkour.database.PlayerNameIndex;
import io.github.a5h73y.parkour.type.player.session.ParkourSession;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.entity.Damageable;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.jetbrains.annotations.NotNull;

/**
 * Player Utility methods.
 */
public class PlayerUtils {

	public static final String PLAYER_COMMAND_PREFIX = "player:";

	/**
	 * Dispatch a Server / Player command with Parkour internal placeholders.
	 * If the command start with "player:" it will be executed by the Player.
	 * @param command command to execute
	 * @param player player
	 */
	public static void dispatchServerPlayerCommand(String command, Player player, ParkourSession session) {
		command = TranslationUtils.replaceAllParkourPlaceholders(command, player, session);
		dispatchCommand(command, player);
	}

	/**
	 * Dispatch a Server / Player command.
	 * If the command start with "player:" it will be executed by the Player.
	 * @param command command to execute
	 * @param player player
	 */
	public static void dispatchServerPlayerCommand(String command, Player player) {
		command = TranslationUtils.replaceAllPlayerPlaceholders(command, player);
		dispatchCommand(command, player);
	}

	/**
	 * Apply Potion Effect to Player.
	 *
	 * @param potionType potion type
	 * @param duration duration
	 * @param amplifier amplifier
	 * @param players players
	 */
	public static void applyPotionEffect(PotionEffectType potionType, int duration, int amplifier, Player... players) {
		for (Player player : players) {
			player.addPotionEffect(new PotionEffect(potionType, duration, amplifier));
		}
	}

	/**
	 * Try to Apply Potion Effect to Player.
	 * If the name matches a known Potion Type, it will be applied.
	 *
	 * @param potionTypeName potion type name
	 * @param duration duration
	 * @param amplifier amplifier
	 * @param players players
	 */
	public static void applyPotionEffect(String potionTypeName, int duration, int amplifier, Player... players) {
		XPotion.matchXPotion(potionTypeName).ifPresent(action ->
				applyPotionEffect(action.getPotionEffectType(), duration, amplifier, players));
	}

	/**
	 * Remove a certain Potion Type from Players.
	 *
	 * @param potionType potion type
	 * @param players players
	 */
	public static void removePotionEffect(PotionEffectType potionType, Player... players) {
		for (Player player : players) {
			player.removePotionEffect(potionType);
		}
	}

	/**
	 * Remove all Potion Types from Players.
	 *
	 * @param players players
	 */
	public static void removeAllPotionEffects(Player... players) {
		for (Player player : players) {
			for (PotionEffect effect : player.getActivePotionEffects()) {
				player.removePotionEffect(effect.getType());
			}
		}
	}

	/**
	 * Fill the Players Health.
	 *
	 * @param player player
	 */
	public static void fullyHealPlayer(Player player) {
		Damageable playerDamage = player;
		playerDamage.setHealth(playerDamage.getMaxHealth());
		TranslationUtils.sendMessage(player, "Healed!");
	}

	/**
	 * Change Player's GameMode.
	 * If the GameMode name matches, it will be applied.
	 *
	 * @param player player
	 * @param gameModeName game mode name
	 */
	public static void changeGameMode(Player player, String gameModeName) {
		if (PluginUtils.doesGameModeExist(gameModeName.toUpperCase())) {
			changeGameMode(player, GameMode.valueOf(gameModeName.toUpperCase()));
		} else {
			TranslationUtils.sendMessage(player, "GameMode not recognised.");
		}
	}

	/**
	 * Change Player's GameMode.
	 *
	 * @param player player
	 * @param gameMode game mode
	 */
	public static void changeGameMode(Player player, GameMode gameMode) {
		if (gameMode != player.getGameMode()) {
			player.setGameMode(gameMode);
			TranslationUtils.sendMessage(player, "GameMode set to &b" + StringUtils.standardizeText(gameMode.name()));
		}
	}

	/**
	 * Teleport Player to Location.
	 * Reset their fall distance, so they don't take damage upon teleportation.
	 *
	 * @param player player
	 * @param location location
	 */
	public static void teleportToLocation(Player player, Location location) {
		player.setFallDistance(0);
		player.teleport(location);
	}

	/**
	 * Hide other player from Player.
	 * @param player player
	 * @param otherPlayer player to hide
	 */
	public static void hidePlayer(Player player, Player otherPlayer) {
		try {
			// 1.12+ servers
			player.hidePlayer(Parkour.getInstance(), otherPlayer);
		} catch (NoSuchMethodError e) {
			// 1.11 fallback
			player.hidePlayer(otherPlayer);
		}
	}

	/**
	 * Show other player to Player.
	 * @param player player
	 * @param otherPlayer player to show
	 */
	public static void showPlayer(Player player, Player otherPlayer) {
		try {
			// 1.12+ servers
			player.showPlayer(Parkour.getInstance(), otherPlayer);
		} catch (NoSuchMethodError e) {
			// 1.11 fallback
			player.showPlayer(otherPlayer);
		}
	}

	/**
	 * Dispatch command for Player.
	 * If the commands begins with "player:" it will be player executed, otherwise server executed.
	 * @param command command to run
	 * @param player player
	 */
	private static void dispatchCommand(String command, Player player) {
		if (command.startsWith(PLAYER_COMMAND_PREFIX)) {
			player.performCommand(command.split(PLAYER_COMMAND_PREFIX)[1]);

		} else {
			Server server = Parkour.getInstance().getServer();
			server.dispatchCommand(server.getConsoleSender(), command);
		}
	}

	/**
	 * Set the Player's GameMode.
	 * If the GameMode is invalid it will not be changed.
	 * @param player player
	 * @param gameMode gameMode name
	 */
	public static void setGameMode(Player player, String gameMode) {
		if (player != null && PluginUtils.doesGameModeExist(gameMode)) {
			player.setGameMode(PluginUtils.getGameMode(gameMode));
		}
	}

	/**
	 * The player's full UUID including hyphens.
	 * @return player UUID including hyphens
	 */
	public static String padPlayerUuid(String playerId) {
		StringBuilder uuid = new StringBuilder(playerId);
		uuid.insert(20, "-");
		uuid.insert(16, "-");
		uuid.insert(12, "-");
		uuid.insert(8, "-");
		return uuid.toString();
	}

	/**
	 * Find Player's name by their database id (UUID without dashes).
	 * Uses the online player, then Parkour's stored name, then the server's cached name.
	 *
	 * @param uuid database player id
	 * @return player name, or "Unknown Player"
	 */
	@NotNull
	public static String findPlayerName(String uuid) {
		DatabaseManager databaseManager = Parkour.getInstance().getDatabaseManager();
		if (databaseManager != null) {
			return databaseManager.getPlayerNameIndex().resolveName(uuid);
		}
		OfflinePlayer player = findDatabasePlayer(uuid);
		return player.getName() != null ? player.getName() : PlayerNameIndex.UNKNOWN_PLAYER;
	}

	/**
	 * Find OfflinePlayer by UUID.
	 * @param uuid uuid
	 * @return matching Player
	 */
	public static OfflinePlayer findDatabasePlayer(String uuid) {
		return Bukkit.getOfflinePlayer(UUID.fromString(padPlayerUuid(uuid)));
	}

	/**
	 * Find OfflinePlayer by UUID or name.
	 * A name is matched against the online players, then Parkour's stored names (case-insensitive,
	 * including Floodgate prefixes such as "."), and only then looked up by the server.
	 * The server's lookup falls back to an offline-mode UUID for unknown names (always the case for
	 * Bedrock names), so it is only used when Parkour doesn't know the name.
	 *
	 * @param playerId player UUID or name
	 * @return matching Player
	 */
	public static OfflinePlayer findPlayer(String playerId) {
		if (ValidationUtils.isUuidFormat(playerId)) {
			return Bukkit.getOfflinePlayer(UUID.fromString(playerId));
		}

		Player onlinePlayer = Bukkit.getPlayerExact(playerId);
		if (onlinePlayer != null) {
			return onlinePlayer;
		}

		DatabaseManager databaseManager = Parkour.getInstance().getDatabaseManager();
		if (databaseManager != null) {
			String storedId = databaseManager.getPlayerNameIndex().findPlayerId(playerId);
			if (storedId != null) {
				return findDatabasePlayer(storedId);
			}
		}

		return Bukkit.getOfflinePlayer(playerId);
	}

	/**
	 * Clear the Player's inventory and Armor.
	 * @param player player
	 */
	public static void clearInventoryArmor(Player player) {
		player.getInventory().clear();
		player.getOpenInventory().getTopInventory().clear();
		player.getInventory().setHelmet(null);
		player.getInventory().setChestplate(null);
		player.getInventory().setLeggings(null);
		player.getInventory().setBoots(null);
		player.updateInventory();
	}

	public static void setInventoryAndArmor(Player player, ItemStack[] inventory, ItemStack[] armor) {
		player.getInventory().clear();
		player.getInventory().setContents(inventory);
		player.getInventory().setArmorContents(armor);
	}

	public static void resetPlayer(Player player) {
		player.setFallDistance(0);
		player.setFireTicks(0);
		player.eject();
	}

	private PlayerUtils() {}
}
