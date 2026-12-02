package ru.privatenull.pnauth.command

import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import ru.privatenull.pnauth.message.AuthMessages
import ru.privatenull.pnauth.message.MessageComponents

/** Library command definitions own aliases, permissions, suggestions and platform registration. */
class AuthCommands(module: ModuleContext, handler: AuthCommandService, messages: AuthMessages, reload: () -> String) : AutoCloseable {
    private val registrations = handler.definitions().map { definition ->
        module.registerCommand(definition.name) { command ->
            command.aliases(*definition.aliases.toTypedArray()).acceptsExtraArguments()
                .executesAsync { context ->
                    handler.execute(context).thenAccept { output ->
                        output.forEach { context.sender.sendMessage(MessageComponents.deserialize(it, messages.format)) }
                    }
                }
            if (definition.name != "auth") command.playerOnly()
            if (definition.name == "auth") {
                listOf("unregister", "changepassword", "forcelogin", "forceregister", "forcepremium", "broadcast", "migrate").forEach { name ->
                    command.literal(name) { node ->
                        node.permission("pnauth.admin.commands.$name").acceptsExtraArguments()
                            .executesAsync { context ->
                                handler.execute(context).thenAccept { output ->
                                    output.forEach { context.sender.sendMessage(MessageComponents.deserialize(it, messages.format)) }
                                }
                            }
                    }
                }
                command.literal("reload") { node ->
                    node.permission("pnauth.admin.reload").executes { context ->
                        context.sender.sendMessage(MessageComponents.deserialize(reload(), messages.format))
                    }
                }
            }
        }
    }
    override fun close() {
        registrations.forEach { it.close() }
    }
}
