package io.github.a5h73y.parkour.database;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

/**
 * Optional Floodgate integration, used to find the name of a Bedrock player who is in none of the server's caches.
 * Accessed through reflection so Parkour has no compile or runtime dependency on Floodgate.
 * Mirrors the Floodgate 2.x API: FloodgateApi#isFloodgateId, #createJavaPlayerId, #getGamertagFor, #getPlayerPrefix.
 */
final class FloodgateNameResolver {

	private static final String FLOODGATE_API_CLASS = "org.geysermc.floodgate.api.FloodgateApi";
	private static final int MAX_JAVA_NAME_LENGTH = 16;

	private final Object api;
	private final Method isFloodgateId;
	private final Method createJavaPlayerId;
	private final Method getGamertagFor;
	private final Method getPlayerPrefix;

	private FloodgateNameResolver(Object api, Class<?> apiClass) throws NoSuchMethodException {
		this.api = api;
		this.isFloodgateId = apiClass.getMethod("isFloodgateId", UUID.class);
		this.createJavaPlayerId = apiClass.getMethod("createJavaPlayerId", long.class);
		this.getGamertagFor = apiClass.getMethod("getGamertagFor", long.class);
		this.getPlayerPrefix = apiClass.getMethod("getPlayerPrefix");
	}

	/**
	 * Create the resolver if Floodgate is installed and enabled on this server.
	 *
	 * @return resolver, or null when Floodgate (or a compatible API) is not available
	 */
	@Nullable
	static FloodgateNameResolver create() {
		Plugin floodgate = Bukkit.getPluginManager().getPlugin("floodgate");
		if (floodgate == null || !floodgate.isEnabled()) {
			return null;
		}
		try {
			Class<?> apiClass = Class.forName(FLOODGATE_API_CLASS, true, floodgate.getClass().getClassLoader());
			Object api = apiClass.getMethod("getInstance").invoke(null);
			return api != null ? new FloodgateNameResolver(api, apiClass) : null;
		} catch (ReflectiveOperationException | LinkageError e) {
			return null;
		}
	}

	/**
	 * Look up the Java username Floodgate gives the Bedrock player with this uuid.
	 * Completes with null if the uuid is not a Floodgate uuid or the gamertag can't be found.
	 *
	 * @param uuid player uuid
	 * @return future Java username
	 */
	CompletableFuture<String> lookupJavaName(UUID uuid) {
		try {
			if (!(Boolean) isFloodgateId.invoke(api, uuid)) {
				return CompletableFuture.completedFuture(null);
			}
			long xuid = uuid.getLeastSignificantBits();
			// sanity check: Floodgate uuids are new UUID(0, xuid)
			if (!uuid.equals(createJavaPlayerId.invoke(api, xuid))) {
				return CompletableFuture.completedFuture(null);
			}
			String prefix = (String) getPlayerPrefix.invoke(api);
			@SuppressWarnings("unchecked")
			CompletableFuture<String> gamertag = (CompletableFuture<String>) getGamertagFor.invoke(api, xuid);
			return gamertag
					.thenApply(name -> name == null || name.isEmpty() ? null : toJavaName(prefix, name))
					.exceptionally(throwable -> null);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return CompletableFuture.completedFuture(null);
		}
	}

	/**
	 * Build the Java username the same way Floodgate does when the player joins (HandshakeDataImpl).
	 * Floodgate's "replace-spaces" option isn't exposed by the API, so its default (enabled) is assumed.
	 */
	static String toJavaName(String prefix, String gamertag) {
		String safePrefix = prefix != null ? prefix : "";
		int length = Math.max(0, Math.min(gamertag.length(), MAX_JAVA_NAME_LENGTH - safePrefix.length()));
		return (safePrefix + gamertag.substring(0, length)).replace(" ", "_");
	}
}
