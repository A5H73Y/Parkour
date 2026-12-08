package io.github.a5h73y.parkour.database;

import io.github.a5h73y.parkour.utility.PlayerUtils;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Parkour's own record of each player's last known name, persisted in the "player" table.
 * Parkour only stores UUIDs for times and player data, and the server can only resolve the names of players
 * that are still in its user cache, so without this index older players (Bedrock players especially)
 * show as "Unknown Player" and can't be found by name.
 *
 * <p>Player ids use the database format (uuid without dashes), see {@link DatabaseManager#getPlayerId}.
 * Reads are lock-free; every change to the maps goes through {@link #put}, which is synchronized,
 * so the name and reverse (name to id) maps always stay consistent.</p>
 */
public class PlayerNameIndex {

	public static final String UNKNOWN_PLAYER = "Unknown Player";

	private final DatabaseManager databaseManager;

	private final Map<String, String> namesById = new ConcurrentHashMap<>();
	private final Map<String, String> idsByLowerName = new ConcurrentHashMap<>();
	/** Ids the server could not resolve, so the (disk reading) lookup isn't repeated on every render. */
	private final Set<String> unresolvable = ConcurrentHashMap.newKeySet();
	/** Ids already sent to Floodgate this uptime, so each id is looked up at most once. */
	private final Set<String> floodgateRequested = ConcurrentHashMap.newKeySet();

	@Nullable
	private FloodgateNameResolver floodgate;

	PlayerNameIndex(DatabaseManager databaseManager) {
		this.databaseManager = databaseManager;
	}

	/**
	 * Load the stored names. Rows must be ordered oldest lastSeen first, so the most recently seen player
	 * wins when two players have had the same name.
	 *
	 * @param rows player id to name, in lastSeen order
	 */
	void load(Map<String, String> rows) {
		rows.forEach((playerId, name) -> put(playerId, name, true));
		floodgate = FloodgateNameResolver.create();
	}

	/**
	 * Record the name of a player who is on the server. This is the authoritative name and replaces any stored one.
	 *
	 * @param player online player
	 * @param onlyIfChanged skip the database write if the stored name is already the same
	 */
	public void recordPlayer(@NotNull Player player, boolean onlyIfChanged) {
		String playerId = DatabaseManager.getPlayerId(player);
		String name = player.getName();
		if (onlyIfChanged && name.equals(namesById.get(playerId))) {
			return;
		}
		put(playerId, name, true);
		databaseManager.savePlayerName(playerId, name);
	}

	/**
	 * Record a name found elsewhere (server cache, player data, Floodgate).
	 * Never replaces a name that is already known.
	 */
	private void recordFoundName(String playerId, String name) {
		if (put(playerId, name, false)) {
			Map<String, String> found = new LinkedHashMap<>();
			found.put(playerId, name);
			databaseManager.savePlayerNamesIfAbsent(found);
		}
	}

	/**
	 * Find the stored name for the player id.
	 *
	 * @param playerId database player id
	 * @return stored name or null
	 */
	@Nullable
	public String getStoredName(String playerId) {
		return namesById.get(playerId);
	}

	/**
	 * Find the player id of a stored name, case-insensitive (including any Floodgate prefix).
	 *
	 * @param name player name
	 * @return database player id or null
	 */
	@Nullable
	public String findPlayerId(String name) {
		return name == null ? null : idsByLowerName.get(toKey(name));
	}

	/**
	 * Find the player's name: online player, Parkour's stored name, the server's cached name,
	 * otherwise start a Floodgate lookup (if available) for next time and return "Unknown Player".
	 *
	 * @param playerId database player id
	 * @return player name
	 */
	@NotNull
	public String resolveName(String playerId) {
		UUID uuid = UUID.fromString(PlayerUtils.padPlayerUuid(playerId));
		Player online = Bukkit.getPlayer(uuid);
		if (online != null) {
			return online.getName();
		}

		String stored = namesById.get(playerId);
		if (stored != null) {
			return stored;
		}

		if (!unresolvable.contains(playerId)) {
			String serverName = Bukkit.getOfflinePlayer(uuid).getName();
			if (serverName != null) {
				recordFoundName(playerId, serverName);
				return serverName;
			}
			markUnresolvable(playerId);
		}

		requestFloodgateName(playerId, uuid);
		return namesById.getOrDefault(playerId, UNKNOWN_PLAYER);
	}

	/**
	 * Fill in names for players Parkour has data for but no stored name, from the server's user cache
	 * and player data (via OfflinePlayer#getName). Blocking; run asynchronously.
	 *
	 * @param playerIds database player ids known to Parkour
	 */
	void backfill(Collection<String> playerIds) {
		Map<String, String> found = new LinkedHashMap<>();
		for (String playerId : playerIds) {
			if (namesById.containsKey(playerId)) {
				continue;
			}
			String name;
			try {
				name = Bukkit.getOfflinePlayer(UUID.fromString(PlayerUtils.padPlayerUuid(playerId))).getName();
			} catch (RuntimeException e) {
				continue;
			}
			if (name != null && put(playerId, name, false)) {
				found.put(playerId, name);
			}
		}
		if (!found.isEmpty()) {
			databaseManager.savePlayerNamesIfAbsentNow(found);
		}
	}

	private void requestFloodgateName(String playerId, UUID uuid) {
		FloodgateNameResolver resolver = floodgate;
		if (resolver == null || !floodgateRequested.add(playerId)) {
			return;
		}
		resolver.lookupJavaName(uuid).thenAccept(name -> {
			if (name != null) {
				recordFoundName(playerId, name);
			}
		});
	}

	/**
	 * The only place the maps are changed.
	 *
	 * @param playerId database player id
	 * @param name player name
	 * @param authoritative true for a name seen on this server (replaces the stored one),
	 *                      false for a name found elsewhere (only added if nothing is known yet)
	 * @return true if the stored name was added or changed
	 */
	private synchronized boolean put(String playerId, String name, boolean authoritative) {
		unresolvable.remove(playerId);
		String current = namesById.get(playerId);
		if (current != null && (!authoritative || current.equals(name))) {
			if (authoritative) {
				idsByLowerName.put(toKey(name), playerId);
			}
			return false;
		}
		if (current != null) {
			idsByLowerName.remove(toKey(current), playerId);
		}
		namesById.put(playerId, name);
		if (authoritative) {
			idsByLowerName.put(toKey(name), playerId);
		} else {
			idsByLowerName.putIfAbsent(toKey(name), playerId);
		}
		return true;
	}

	private synchronized void markUnresolvable(String playerId) {
		if (!namesById.containsKey(playerId)) {
			unresolvable.add(playerId);
		}
	}

	private static String toKey(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
