package ru.privatenull.pnauth.command;

import org.pnfolder.pnlibrary.api.commands.CommandRegistration;
import org.pnfolder.pnlibrary.api.plugin.ModuleContext;
import ru.privatenull.pnauth.message.AuthMessages;
import ru.privatenull.pnauth.message.render.MessageComponents;

import java.util.List;
import java.util.function.Supplier;

/** Library command definitions own aliases, permissions, suggestions and platform registration. */
public class AuthCommands implements AutoCloseable {
    private final List<CommandRegistration> registrations;

    public AuthCommands(
        ModuleContext module,
        AuthCommandService handler,
        AuthMessages messages,
        Supplier<String> reload
    ) {
        List<String> adminSubcommands = List.of(
            "unregister",
            "changepassword",
            "forcelogin",
            "forceregister",
            "forcepremium",
            "broadcast",
            "migrate"
        );
        this.registrations = handler.definitions().stream()
            .map(definition -> module.registerCommand(definition.getName(), command -> {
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
                        node.permission("pnauth.admin.reload").executes(context ->
                            context.getSender().sendMessage(MessageComponents.deserialize(reload.get(), messages.format()))
                        )
                    );
                }
            }))
            .toList();
    }

    @Override
    public void close() {
        registrations.forEach(CommandRegistration::close);
    }
}
