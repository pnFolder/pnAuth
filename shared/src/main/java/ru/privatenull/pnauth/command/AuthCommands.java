package ru.privatenull.pnauth.command;

import ru.privatenull.pnauth.config.Config;
import org.pnfolder.pnlibrary.api.audience.AudienceExtensions;
import org.pnfolder.pnlibrary.api.commands.CommandRegistration;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;

import java.util.List;
import java.util.function.Supplier;
import java.util.ArrayList;
import net.kyori.adventure.identity.Identity;

/** Library command definitions own aliases, permissions, suggestions and platform registration. */
public class AuthCommands implements AutoCloseable {
    @FunctionalInterface
    public interface ReloadAction {
        String reload(boolean console);
    }

    private final List<CommandRegistration> registrations;

    public AuthCommands(
        ModuleContext module,
        AuthCommandService handler,
        AuthMessages messages,
        Supplier<String> reload
    ) {
        this(module, handler, messages, console -> reload.get());
    }

    public AuthCommands(
        ModuleContext module,
        AuthCommandService handler,
        AuthMessages messages,
        ReloadAction reload
    ) {
        List<String> adminSubcommands = List.of(
            "unregister",
            "changepassword",
            "forcelogin",
            "forceregister",
            "forcepremium",
            "broadcast",
            "migrate",
            "info",
            "ip",
            "alerts",
            "figures",
            "bar",
            "unlink",
            "unlock",
            "freeze",
            "unfreeze",
            "limbo",
            "downloads",
            "config",
            "backup",
            "presence",
            "release",
            "history",
            "sessionreset",
            "forcelink"
        );
        List<CommandRegistration> registered = new ArrayList<>();
        try {
            handler.definitions().forEach(definition -> registered.add(module.registerCommand(definition.getName(), command -> {
                command.aliases(definition.getAliases().toArray(String[]::new))
                    .acceptsExtraArguments()
                    .executesAsync(context -> handler.execute(context).thenAccept(output ->
                        output.forEach(line ->
                            context.getSender().sendMessage(MessageComponents.deserialize(line, messages.format()))
                        )
                    ));
                if (!"auth".equals(definition.getName())) {
                    command.playerOnly();
                }
                if ("auth".equals(definition.getName())) {
                    for (String name : adminSubcommands) {
                        command.literal(name, node ->
                            node.permission("pnauth.admin.commands." + name)
                                .acceptsExtraArguments()
                                .executesAsync(context -> handler.execute(context).thenAccept(output ->
                                    output.forEach(line ->
                                        context.getSender().sendMessage(MessageComponents.deserialize(line, messages.format()))
                                    )
                                ))
                        );
                    }
                    command.literal("reload", node ->
                        node.permission("pnauth.admin.reload").executes(context -> {
                            if (!handler.mayAdminister(context.getSender()
                                .get(Identity.UUID).orElse(null))) {
                                context.getSender().sendMessage(MessageComponents.deserialize(
                                    Config.TEXTS.COMMANDS.RESULT.NOT_AUTHENTICATED.text(), messages.format()));
                                return;
                            }
                            String reply = reload.reload(AudienceExtensions.isConsole(context.getSender()));
                            if (reply != null && !reply.isBlank()) {
                                context.getSender().sendMessage(MessageComponents.deserialize(reply, messages.format()));
                            }
                        })
                    );
                }
            })));
        } catch (RuntimeException failure) {
            registered.forEach(CommandRegistration::close);
            throw failure;
        }
        this.registrations = List.copyOf(registered);
    }

    @Override
    public void close() {
        registrations.forEach(CommandRegistration::close);
    }
}
