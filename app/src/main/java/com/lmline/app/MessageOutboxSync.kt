package com.lmline.app

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OutboxSyncResult(
    val sentCount: Int,
    val failedCount: Int,
    val remainingCount: Int,
    val errorCode: String? = null
)

/**
 * Sends previously persisted text messages. The caller must provide a real
 * server conversation UUID and a configured authenticated sender. Failed
 * messages remain LOCAL_ONLY and retain their clientMessageId for safe retry.
 */
class MessageOutboxSync(
    private val repository: LocalMessageRepository,
    private val sender: MessageSender,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val uuidPattern = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$")

    suspend fun syncPendingTextMessages(
        localChatId: String,
        remoteConversationId: String
    ): OutboxSyncResult = withContext(ioDispatcher) {
        require(localChatId.isNotBlank()) { "Local conversation ID must not be blank" }
        require(uuidPattern.matches(remoteConversationId)) { "Remote conversation ID must be a UUID" }

        val pending = repository.pendingTextMessages(localChatId)
        var sent = 0
        var failed = 0
        var errorCode: String? = null

        for (message in pending) {
            try {
                sender.sendMessage(
                    remoteConversationId,
                    message.clientMessageId,
                    message.text
                )
                repository.markSent(message.id)
                sent++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failed++
                errorCode = (error as? ApiException)?.code ?: "SEND_FAILED"
                break
            }
        }

        OutboxSyncResult(
            sentCount = sent,
            failedCount = failed,
            remainingCount = pending.size - sent - failed,
            errorCode = errorCode
        )
    }
}
