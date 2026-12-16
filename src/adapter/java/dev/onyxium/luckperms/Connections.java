package dev.onyxium.luckperms;

import me.lucko.luckperms.common.plugin.util.AbstractConnectionListener;

import dev.onyxium.eventbus.Subscribe;
import dev.onyxium.proxy.api.event.BackendConnectedEvent;
import dev.onyxium.proxy.api.event.BackendDisconnectEvent;
import dev.onyxium.proxy.api.event.PlayerDisconnectEvent;
import dev.onyxium.proxy.api.event.PostLoginEvent;
import dev.onyxium.proxy.api.player.Player;

public final class Connections extends AbstractConnectionListener {

	private final OnyxiumLuckPerms engine;

	Connections(OnyxiumLuckPerms engine) {
		super(engine);
		this.engine = engine;
	}

	@Subscribe(Integer.MAX_VALUE)
	public void login(PostLoginEvent event) {
		if (event.isCancelled())
			return;
		try {
			load(event.player());
		}
		catch (RuntimeException failure) {
			engine.getLogger().severe("Could not load permissions for " + event.player().uuid(), failure);
			event.cancel("Could not load your permissions. Please reconnect.");
		}
	}

	void load(Player player) {
		var id = player.uuid();
		recordConnection(id);
		try {
			// PostLoginEvent waits on a virtual thread. Later login listeners can
			// check permissions before the proxy chooses the first backend.
			loadUser(id, player.username());
		}
		finally {
			handleLoggedIn(id);
		}
	}

	@Subscribe
	public void connected(BackendConnectedEvent event) {
		engine.getContextManager().signalContextUpdate(event.player());
	}

	@Subscribe
	public void leftBackend(BackendDisconnectEvent event) {
		engine.getContextManager().signalContextUpdate(event.player());
	}

	@Subscribe(Integer.MIN_VALUE)
	public void disconnect(PlayerDisconnectEvent event) {
		var id = event.player().uuid();
		if (!engine.getBootstrap().isPlayerOnline(id))
			handleDisconnect(id);
	}
}
