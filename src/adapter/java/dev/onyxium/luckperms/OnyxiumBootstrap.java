package dev.onyxium.luckperms;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import me.lucko.luckperms.common.loader.LoaderBootstrap;
import me.lucko.luckperms.common.plugin.bootstrap.BootstrappedWithLoader;
import me.lucko.luckperms.common.plugin.bootstrap.LuckPermsBootstrap;
import me.lucko.luckperms.common.plugin.classpath.ClassPathAppender;
import me.lucko.luckperms.common.plugin.classpath.JarInJarClassPathAppender;
import me.lucko.luckperms.common.plugin.logging.PluginLogger;
import me.lucko.luckperms.common.plugin.logging.Slf4jPluginLogger;
import me.lucko.luckperms.common.plugin.scheduler.JavaSchedulerAdapter;
import me.lucko.luckperms.common.plugin.scheduler.SchedulerAdapter;
import me.lucko.luckperms.common.treeview.AsyncPermissionRegistry;
import me.lucko.luckperms.common.util.BuildInfo;
import net.luckperms.api.platform.Platform;

import dev.onyxium.proxy.api.ProxyServer;
import dev.onyxium.proxy.api.player.Player;

public final class OnyxiumBootstrap implements LuckPermsBootstrap, BootstrappedWithLoader, LoaderBootstrap {

	private final LuckPermsPlugin loader;
	private final ProxyServer proxy;
	private final PluginLogger logger;
	private final Instant started = Instant.now();
	private final CountDownLatch loaded = new CountDownLatch(1);
	private final CountDownLatch enabled = new CountDownLatch(1);
	private final SchedulerAdapter scheduler = new JavaSchedulerAdapter(this);
	private final ClassPathAppender classPath = new JarInJarClassPathAppender(getClass().getClassLoader());
	private final OnyxiumLuckPerms engine;

	public OnyxiumBootstrap(LuckPermsPlugin loader) {
		this.loader = loader;
		this.proxy = loader.proxyServer();
		this.logger = new Slf4jPluginLogger(loader.logger());
		this.engine = new OnyxiumLuckPerms(this);
	}

	@Override
	public void onLoad() {
		try {
			engine.load();
		}
		finally {
			loaded.countDown();
		}
	}

	@Override
	public void onEnable() {
		try {
			engine.enable();
			if (!engine.runHealthCheck().isHealthy())
				throw new IllegalStateException("LuckPerms could not connect to storage");
			engine.attach();
		}
		finally {
			enabled.countDown();
		}
	}

	@Override
	public void onDisable() {
		// LuckPerms' normal shutdown needs the extension manager. A failed
		// configuration or storage load can leave only the early services alive.
		if (engine.getExtensionManager() != null) {
			engine.disable();
			return;
		}
		scheduler.shutdownScheduler();
		if (engine.getPermissionRegistry() instanceof AsyncPermissionRegistry registry)
			registry.close();
		if (engine.getVerboseHandler() != null)
			engine.getVerboseHandler().close();
		if (engine.getStorage() != null)
			engine.getStorage().shutdown();
		engine.getFileWatcher().ifPresent(watcher -> watcher.close());
		scheduler.shutdownExecutor();
		if (engine.getDependencyManager() != null)
			engine.getDependencyManager().close();
	}

	@Override
	public LuckPermsPlugin getLoader() {
		return loader;
	}

	@Override
	public PluginLogger getPluginLogger() {
		return logger;
	}

	@Override
	public SchedulerAdapter getScheduler() {
		return scheduler;
	}

	@Override
	public ClassPathAppender getClassPathAppender() {
		return classPath;
	}

	@Override
	public CountDownLatch getLoadLatch() {
		return loaded;
	}

	@Override
	public CountDownLatch getEnableLatch() {
		return enabled;
	}

	@Override
	public String getVersion() {
		return BuildInfo.VERSION;
	}

	@Override
	public Instant getStartupTime() {
		return started;
	}

	@Override
	public Platform.Type getType() {
		return Platform.Type.HYTALE;
	}

	@Override
	public String getServerBrand() {
		return "Onyxium";
	}

	@Override
	public String getServerVersion() {
		return Optional.ofNullable(ProxyServer.class.getPackage().getImplementationVersion()).orElse("unknown");
	}

	@Override
	public Path getDataDirectory() {
		return loader.dataDirectory();
	}

	@Override
	public Optional<Player> getPlayer(UUID id) {
		return proxy.player(id);
	}

	@Override
	public Optional<UUID> lookupUniqueId(String username) {
		return proxy.player(username).map(Player::uuid);
	}

	@Override
	public Optional<String> lookupUsername(UUID id) {
		return proxy.player(id).map(Player::username);
	}

	@Override
	public int getPlayerCount() {
		return proxy.players().size();
	}

	@Override
	public Collection<String> getPlayerList() {
		return proxy.players().stream().map(Player::username).toList();
	}

	@Override
	public Collection<UUID> getOnlinePlayers() {
		return proxy.players().stream().map(Player::uuid).toList();
	}

	@Override
	public boolean isPlayerOnline(UUID id) {
		return proxy.player(id).filter(Player::active).isPresent();
	}
}
