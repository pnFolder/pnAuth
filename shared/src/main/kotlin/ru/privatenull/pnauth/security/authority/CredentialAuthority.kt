package ru.privatenull.pnauth.security.authority

import java.util.UUID
import java.util.concurrent.CompletionStage

interface CredentialAuthority {
    fun lookup(uniqueId: UUID, username: String): CompletionStage<CredentialDecision>
    fun register(uniqueId: UUID, username: String, password: String, ip: String?): CompletionStage<CredentialDecision>
    fun verify(uniqueId: UUID, username: String, password: String, ip: String?): CompletionStage<CredentialDecision>
    fun changePassword(uniqueId: UUID, currentPassword: String, newPassword: String): CompletionStage<CredentialDecision>
}
