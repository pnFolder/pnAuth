package ru.privatenull.pnauth.velocity

import net.kyori.adventure.text.Component
import ru.privatenull.pnauth.message.MessageComponents
import ru.privatenull.pnauth.message.MessageFormat

object VelocityMessages {
    @JvmStatic
    @JvmOverloads
    fun component(message: String?, format: MessageFormat? = MessageFormat.LEGACY): Component = MessageComponents.deserialize(message, format)
}
