package dev.onyxium.luckperms;

import java.util.UUID;

import me.lucko.luckperms.common.context.manager.ContextManagerBase;
import net.luckperms.api.query.QueryOptions;

import dev.onyxium.proxy.api.player.Player;

final class PlayerContexts extends ContextManagerBase<Player, Player> {

	PlayerContexts(OnyxiumLuckPerms engine) {
		super(engine, Player.class, Player.class);
		registerCalculator((player, consumer) -> player.currentBackend()
				.ifPresent(backend -> consumer.accept("backend", backend.name())));
	}

	@Override
	public UUID getUniqueId(Player player) {
		return player.uuid();
	}

	@Override
	public QueryOptions getQueryOptions(Player player) {
		// Backend notifications run asynchronously. A cached context could still
		// grant access from the previous server just after a switch.
		return calculate(player);
	}

	@Override
	public void invalidateCache(Player player) {}
}
