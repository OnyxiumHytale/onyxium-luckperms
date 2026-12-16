package dev.onyxium.luckperms;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import me.lucko.luckperms.common.api.LuckPermsApiProvider;
import me.lucko.luckperms.common.calculator.CalculatorFactory;
import me.lucko.luckperms.common.calculator.PermissionCalculatorMonitored;
import me.lucko.luckperms.common.calculator.processor.DirectProcessor;
import me.lucko.luckperms.common.calculator.processor.PermissionProcessor;
import me.lucko.luckperms.common.calculator.processor.RegexProcessor;
import me.lucko.luckperms.common.calculator.processor.SpongeWildcardProcessor;
import me.lucko.luckperms.common.calculator.processor.WildcardProcessor;
import me.lucko.luckperms.common.command.CommandManager;
import me.lucko.luckperms.common.config.ConfigKeys;
import me.lucko.luckperms.common.config.generic.adapter.ConfigurateConfigAdapter;
import me.lucko.luckperms.common.config.generic.adapter.ConfigurationAdapter;
import me.lucko.luckperms.common.dependencies.Dependency;
import me.lucko.luckperms.common.event.AbstractEventBus;
import me.lucko.luckperms.common.messaging.MessagingFactory;
import me.lucko.luckperms.common.model.User;
import me.lucko.luckperms.common.model.manager.group.StandardGroupManager;
import me.lucko.luckperms.common.model.manager.track.StandardTrackManager;
import me.lucko.luckperms.common.model.manager.user.StandardUserManager;
import me.lucko.luckperms.common.plugin.AbstractLuckPermsPlugin;
import me.lucko.luckperms.common.sender.Sender;
import me.lucko.luckperms.common.verbose.event.CheckOrigin;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.query.QueryOptions;
import net.luckperms.api.util.Tristate;
import ninja.leaping.configurate.yaml.YAMLConfigurationLoader;

import dev.onyxium.proxy.api.ProxyServer;
import dev.onyxium.proxy.api.plugin.Plugin;

final class OnyxiumLuckPerms extends AbstractLuckPermsPlugin {

	private final OnyxiumBootstrap bootstrap;
	private final ProxyServer proxy;
	private ProxySenders senders;
	private Connections connections;
	private CommandManager commands;
	private StandardUserManager users;
	private StandardGroupManager groups;
	private StandardTrackManager tracks;
	private PlayerContexts contexts;

	OnyxiumLuckPerms(OnyxiumBootstrap bootstrap) {
		this.bootstrap = bootstrap;
		this.proxy = bootstrap.getLoader().proxyServer();
	}

	void attach() {
		var owner = bootstrap.getLoader();
		proxy.eventBus().registerHandler(owner, connections);
		for (var player : proxy.players())
			connections.load(player);
		proxy.permissionService().register(owner, (id, node) -> permission(id, node).asBoolean());
		if (commands != null)
			proxy.commandDispatcher().registerHandler(owner, senders);
	}

	Tristate permission(UUID id, String node) {
		var user = users.getIfLoaded(id);
		if (user == null)
			return Tristate.UNDEFINED;
		return user.getCachedData().getPermissionData(user.getQueryOptions())
				.checkPermission(node, CheckOrigin.PLATFORM_API_HAS_PERMISSION).result();
	}

	@Override
	protected Set<Dependency> getGlobalDependencies() {
		var dependencies = super.getGlobalDependencies();
		dependencies.add(Dependency.CONFIGURATE_CORE);
		dependencies.add(Dependency.CONFIGURATE_YAML);
		dependencies.add(Dependency.SNAKEYAML);
		return dependencies;
	}

	@Override
	protected ConfigurationAdapter provideConfigurationAdapter() {
		return new ConfigurateConfigAdapter(this, resolveConfig("config.yml")) {
			@Override
			protected YAMLConfigurationLoader createLoader(Path path) {
				return YAMLConfigurationLoader.builder().setPath(path).build();
			}
		};
	}

	@Override
	protected void setupSenderFactory() {
		senders = new ProxySenders(this);
	}

	@Override
	protected void registerPlatformListeners() {
		connections = new Connections(this);
	}

	@Override
	protected MessagingFactory<?> provideMessagingFactory() {
		return new MessagingFactory<>(this);
	}

	@Override
	protected void registerCommands() {
		commands = new CommandManager(this);
	}

	@Override
	protected void setupManagers() {
		users = new StandardUserManager(this);
		groups = new StandardGroupManager(this);
		tracks = new StandardTrackManager(this);
	}

	@Override
	protected CalculatorFactory provideCalculatorFactory() {
		return (options, nodes, metadata) -> {
			var processors = new ArrayList<PermissionProcessor>();
			processors.add(new DirectProcessor(nodes));
			if (getConfiguration().get(ConfigKeys.APPLYING_REGEX))
				processors.add(new RegexProcessor(nodes));
			if (getConfiguration().get(ConfigKeys.APPLYING_WILDCARDS))
				processors.add(new WildcardProcessor(nodes));
			if (getConfiguration().get(ConfigKeys.APPLYING_WILDCARDS_SPONGE))
				processors.add(new SpongeWildcardProcessor(nodes));
			return new PermissionCalculatorMonitored(this, metadata, processors);
		};
	}

	@Override
	protected void setupContextManager() {
		contexts = new PlayerContexts(this);
	}

	@Override
	protected AbstractEventBus<?> provideEventBus(LuckPermsApiProvider api) {
		return new AbstractEventBus<Plugin>(this, api) {
			@Override
			protected Plugin checkPlugin(Object owner) {
				if (owner instanceof Plugin plugin && proxy.pluginService().plugins().contains(plugin))
					return plugin;
				throw new IllegalArgumentException("Expected a registered Onyxium plugin");
			}
		};
	}

	@Override
	protected void registerApiOnPlatform(LuckPerms api) {
		proxy.services().register(bootstrap.getLoader(), LuckPerms.class, api);
	}

	@Override
	protected void setupPlatformHooks() {}

	@Override
	protected void performFinalSetup() {}

	@Override
	public Optional<QueryOptions> getQueryOptionsForUser(User user) {
		return proxy.player(user.getUniqueId()).map(contexts::getQueryOptions);
	}

	@Override
	public Stream<Sender> getOnlineSenders() {
		return Stream.concat(Stream.of(getConsoleSender()), proxy.players().stream().map(senders::wrap));
	}

	@Override
	public Sender getConsoleSender() {
		return senders.wrap(proxy.console());
	}

	@Override
	public OnyxiumBootstrap getBootstrap() {
		return bootstrap;
	}

	@Override
	public Connections getConnectionListener() {
		return connections;
	}

	@Override
	public CommandManager getCommandManager() {
		return commands;
	}

	@Override
	public StandardUserManager getUserManager() {
		return users;
	}

	@Override
	public StandardGroupManager getGroupManager() {
		return groups;
	}

	@Override
	public StandardTrackManager getTrackManager() {
		return tracks;
	}

	@Override
	public PlayerContexts getContextManager() {
		return contexts;
	}
}
