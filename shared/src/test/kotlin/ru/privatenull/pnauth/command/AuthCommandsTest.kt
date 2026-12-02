package ru.privatenull.pnauth.command

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.pnfolder.pnlibrary.api.commands.CommandRegistration
import org.pnfolder.pnlibrary.api.commands.definition.CommandBuilder
import org.pnfolder.pnlibrary.api.commands.definition.CommandDefinition
import org.pnfolder.pnlibrary.api.plugin.ModuleContext
import ru.privatenull.pnauth.api.AuthApi
import ru.privatenull.pnauth.message.AuthMessages
import java.lang.reflect.Proxy
import java.util.function.Consumer

class AuthCommandsTest {
    @Test
    fun registersAliasesAndPermissionNodesThroughTheProvidedModuleAndReleasesThemOnReload() {
        val definitions = ArrayList<CommandDefinition>()
        var closed = 0
        val module = Proxy.newProxyInstance(ModuleContext::class.java.classLoader, arrayOf(ModuleContext::class.java)) { _, method, args ->
            check(method.name == "registerCommand")
            @Suppress("UNCHECKED_CAST")
            val definition = CommandDefinition.command(args[0] as String, args[1] as Consumer<CommandBuilder>)
            definitions.add(definition)
            Proxy.newProxyInstance(CommandRegistration::class.java.classLoader, arrayOf(CommandRegistration::class.java)) { _, operation, _ ->
                when (operation.name) {
                    "getCommand" -> definition

                    "close" -> {
                        closed++
                        null
                    }

                    "isClosed" -> false

                    else -> null
                }
            }
        } as ModuleContext
        val api = Proxy.newProxyInstance(AuthApi::class.java.classLoader, arrayOf(AuthApi::class.java)) { _, _, _ -> null } as AuthApi
        val registrations = AuthCommands(module, AuthCommandService(api, AuthMessages.load("en")), AuthMessages.load("en")) { "reloaded" }
        assertEquals(8, definitions.size)
        assertEquals(setOf("pnauth"), definitions.single { it.name == "auth" }.aliases)
        assertEquals(setOf("reg"), definitions.single { it.name == "register" }.aliases)
        val nodes = definitions.single { it.name == "auth" }.root.children.associateBy { it.name }
        assertEquals("pnauth.admin.reload", nodes.getValue("reload").permission)
        assertEquals("pnauth.admin.commands.forcelogin", nodes.getValue("forcelogin").permission)
        assertEquals("pnauth.admin.commands.changepassword", nodes.getValue("changepassword").permission)
        registrations.close()
        assertEquals(definitions.size, closed)
    }
}
