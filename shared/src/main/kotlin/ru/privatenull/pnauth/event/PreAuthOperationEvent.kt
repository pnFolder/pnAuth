package ru.privatenull.pnauth.event

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.pnfolder.pnlibrary.api.events.ResultedEvent
import ru.privatenull.pnauth.extension.AuthOperationContext

class PreAuthOperationEvent(val context: AuthOperationContext) : ResultedEvent<ResultedEvent.ComponentResult>() {
    private var decision = ComponentResult.allowed()
    override fun getResult(): ComponentResult = decision
    override fun setResult(result: ComponentResult) {
        decision = result
    }
    fun cancelled(): Boolean = !decision.isAllowed
    fun cancel(reason: String? = null) {
        result = ComponentResult.denied(Component.text(reason.orEmpty()))
    }
    fun allow() {
        result = ComponentResult.allowed()
    }
    fun cancellationReason(): String? = decision.reason?.let { PlainTextComponentSerializer.plainText().serialize(it) }
}
