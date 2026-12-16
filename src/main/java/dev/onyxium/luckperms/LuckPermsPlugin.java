package dev.onyxium.luckperms;

import java.io.IOException;

import me.lucko.luckperms.common.loader.JarInJarClassLoader;
import me.lucko.luckperms.common.loader.LoaderBootstrap;

import dev.onyxium.proxy.api.ProxyServer;
import dev.onyxium.proxy.api.plugin.Plugin;

/// Keeps the LuckPerms API visible to dependent plugins while the engine and
/// its storage drivers live in a fresh class loader for each activation.
public final class LuckPermsPlugin extends Plugin {

	private JarInJarClassLoader loader;
	private LoaderBootstrap bootstrap;

	public LuckPermsPlugin(ProxyServer proxy) {
		super(proxy);
	}

	@Override
	public void enable() {
		if (proxyServer().permissionService().registration() != null) {
			throw new IllegalStateException("Another permission provider is active. Remove onyxium-permissions before installing LuckPerms.");
		}

		loader = new JarInJarClassLoader(getClass().getClassLoader(), "luckperms-onyxium.jarinjar");
		bootstrap = loader.instantiatePlugin("dev.onyxium.luckperms.OnyxiumBootstrap", LuckPermsPlugin.class, this);
		bootstrap.onLoad();
		bootstrap.onEnable();
	}

	@Override
	public void disable() {
		try {
			if (bootstrap != null)
				bootstrap.onDisable();
		}
		finally {
			bootstrap = null;
			if (loader != null) {
				try {
					loader.close();
				}
				catch (IOException e) {
					logger().warn("Could not close the LuckPerms class loader", e);
				}
				loader.deleteJarResource();
				loader = null;
			}
		}
	}
}
