package org.octopusden.cloud.commons.deferred.result.spring

import org.octopusden.cloud.commons.deferred.result.core.model.PublishRetryPolicy
import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties("deferred-result")
data class DeferredResultProperties(
    val namespace: String = "deferred-result",
    val processingTtl: Duration = Duration.ofMinutes(5),
    val resultTtl: Duration = Duration.ofMinutes(5),
    val cancelRetryInterval: Duration = Duration.ofSeconds(10),
    val publishRetry: PublishRetryPolicy = PublishRetryPolicy(),
    val executor: Executor = Executor(),
) {
    init {
        require(processingTtl.toMillis() > 0) {
            "deferred-result.processing-ttl ($processingTtl) must be at least one millisecond"
        }
        require(resultTtl.toMillis() > 0) {
            "deferred-result.result-ttl ($resultTtl) must be at least one millisecond"
        }
        require(cancelRetryInterval.toMillis() > 0) {
            "deferred-result.cancel-retry-interval ($cancelRetryInterval) must be at least one millisecond"
        }
    }

    data class Executor(
        val corePoolSize: Int = 4,
        val maxPoolSize: Int = 8,
        val queueCapacity: Int = 100,
        val keepAliveSeconds: Int? = null,
        val allowCoreThreadTimeout: Boolean? = null,
        val preStartAllCoreThreads: Boolean? = null,
    )
}
