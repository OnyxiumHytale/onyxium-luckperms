package dev.onyxium.luckperms;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import me.lucko.luckperms.common.command.utils.ArgumentTokenizer;
import me.lucko.luckperms.common.locale.TranslationManager;
import me.lucko.luckperms.common.sender.Sender;
import me.lucko.luckperms.common.sender.SenderFactory;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.luckperms.api.util.Tristate;

import dev.onyxium.proxy.api.command.Command;
import dev.onyxium.proxy.api.command.CommandSource;
import dev.onyxium.proxy.api.command.ConsoleSource;
import dev.onyxium.proxy.api.command.Greedy;
import dev.onyxium.proxy.api.player.Player;

public final class ProxySenders extends SenderFactory<OnyxiumLuckPerms, CommandSource> {

	ProxySenders(OnyxiumLuckPerms engine) {
		super(engine);
	}

	@Command(name = "lpo", aliases = "luckpermsonyxium", description = "Manage proxy permissions with LuckPerms.")
	public void execute(CommandSource source, @Greedy Optional<String> arguments) {
		var args = ArgumentTokenizer.EXECUTE.tokenizeInput(arguments.orElse(""));
		getPlugin().getCommandManager().executeCommand(wrap(source), "lpo", args);
	}

	@Override
	protected String getName(CommandSource source) {
		return source instanceof Player player ? player.username() : Sender.CONSOLE_NAME;
	}

	@Override
	protected UUID getUniqueId(CommandSource source) {
		return source instanceof Player player ? player.uuid() : Sender.CONSOLE_UUID;
	}

	@Override
	protected boolean isConsole(CommandSource source) {
		return source instanceof ConsoleSource;
	}

	@Override
	protected void sendMessage(CommandSource source, Component message) {
		var rendered = TranslationManager.render(message, Locale.ENGLISH);
		source.sendMessage(PlainTextComponentSerializer.plainText().serialize(rendered));
	}

	@Override
	protected Tristate getPermissionValue(CommandSource source, String node) {
		return source instanceof Player player ? getPlugin().permission(player.uuid(), node)
				: Tristate.of(source.hasPermission(node));
	}

	@Override
	protected boolean hasPermission(CommandSource source, String node) {
		return source.hasPermission(node);
	}

	@Override
	protected void performCommand(CommandSource source, String command) {
		getPlugin().getBootstrap().getLoader().proxyServer().commandDispatcher().dispatch(source, command);
	}
}
