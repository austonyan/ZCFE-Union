package com.union.campus.data.repo

/** 不透明的来源身份：不含会话凭证，toString 不泄露账号。 */
internal class RepositorySessionToken private constructor(
    private val owner: Any,
    private val epoch: Long,
    private val subject: String,
) {
    override fun equals(other: Any?): Boolean = other is RepositorySessionToken &&
        owner === other.owner && epoch == other.epoch && subject == other.subject
    override fun hashCode(): Int = 31 * (31 * System.identityHashCode(owner) + epoch.hashCode()) + subject.hashCode()
    override fun toString(): String = "RepositorySessionToken"

    companion object {
        internal fun create(owner: Any, epoch: Long, subject: String) = RepositorySessionToken(owner, epoch, subject)
    }
}

/** 转换期间身份不可用；开始、完成（包括失败/取消）均推进代次，同账号重登也隔离。 */
internal class RepositorySessionIdentity {
    private var epoch = 0L
    private var transitions = 0

    @Synchronized
    fun snapshot(subject: () -> String): RepositorySessionToken? {
        if (transitions != 0) return null
        val value = subject()
        return value.takeIf { it.isNotBlank() }?.let { RepositorySessionToken.create(this, epoch, it) }
    }

    @Synchronized
    fun begin() { epoch++; transitions++ }

    @Synchronized
    fun end() { epoch++; transitions-- }

    suspend fun <T> transition(block: suspend () -> T): T {
        begin()
        return try { block() } finally { end() }
    }
}
