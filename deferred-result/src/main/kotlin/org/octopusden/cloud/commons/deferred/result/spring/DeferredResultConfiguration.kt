package org.octopusden.cloud.commons.deferred.result.spring

import com.fasterxml.jackson.databind.ObjectMapper
import org.octopusden.cloud.commons.deferred.result.core.DefaultDeferredResultManager
import org.octopusden.cloud.commons.deferred.result.core.DeferredResultManager
import org.octopusden.cloud.commons.deferred.result.serialize.DeferredResultSerializer
import org.octopusden.cloud.commons.deferred.result.serialize.JacksonDeferredResultSerializer
import org.octopusden.cloud.commons.deferred.result.storage.DeferredResultStorage
import org.octopusden.cloud.commons.deferred.result.storage.ValkeyDeferredResultStorage
import org.redisson.api.RedissonClient
import org.springframework.beans.factory.DisposableBean
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor
import java.util.concurrent.Executor
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledThreadPoolExecutor

// RedissonClient and ObjectMapper are provided by the importing application.
@Suppress("SpringJavaInjectionPointsAutowiringInspection")
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DeferredResultProperties::class)
class DeferredResultConfiguration : DisposableBean {
    private var ownedExecutor: ThreadPoolTaskExecutor? = null
    private var ownedScheduler: ScheduledExecutorService? = null

    @Bean
    @ConditionalOnMissingBean
    fun deferredResultStorage(
        redissonClient: RedissonClient,
        properties: DeferredResultProperties,
    ): DeferredResultStorage =
        ValkeyDeferredResultStorage(
            redissonClient = redissonClient,
            namespace = properties.namespace,
        )

    @Bean
    @ConditionalOnMissingBean
    fun deferredResultSerializer(objectMapper: ObjectMapper): DeferredResultSerializer = JacksonDeferredResultSerializer(objectMapper)

    @Bean
    @ConditionalOnMissingBean
    fun deferredResultManager(
        deferredResultStorage: DeferredResultStorage,
        deferredResultSerializer: DeferredResultSerializer,
        properties: DeferredResultProperties,
        @Qualifier(DEFERRED_RESULT_EXECUTOR) executorProvider: ObjectProvider<Executor>,
        @Qualifier(RENEWAL_SCHEDULER) schedulerProvider: ObjectProvider<ScheduledExecutorService>,
    ): DeferredResultManager {
        val executor = executorProvider.getIfAvailable() ?: newDeferredResultExecutor(properties).also { ownedExecutor = it }
        val renewalScheduler = schedulerProvider.getIfAvailable() ?: newHeartbeatScheduler(properties).also { ownedScheduler = it }

        return DefaultDeferredResultManager(
            deferredResultStorage = deferredResultStorage,
            serializer = deferredResultSerializer,
            executor = executor,
            renewalScheduler = renewalScheduler,
            processingTtl = properties.processingTtl,
            resultTtl = properties.resultTtl,
            cancelRetryInterval = properties.cancelRetryInterval,
            publishRetry = properties.publishRetry,
        )
    }

    override fun destroy() {
        ownedExecutor?.shutdown()
        ownedScheduler?.shutdownNow()
    }

    private fun newDeferredResultExecutor(properties: DeferredResultProperties): ThreadPoolTaskExecutor {
        val config = properties.executor

        return ThreadPoolTaskExecutor().apply {
            corePoolSize = config.corePoolSize
            maxPoolSize = config.maxPoolSize
            queueCapacity = config.queueCapacity
            config.keepAliveSeconds?.let { keepAliveSeconds = it }
            config.allowCoreThreadTimeout?.let { setAllowCoreThreadTimeOut(it) }
            config.preStartAllCoreThreads?.let { setPrestartAllCoreThreads(it) }

            setThreadNamePrefix(DEFERRED_RESULT_THREAD_NAME_PREFIX)
            initialize()
        }
    }

    private fun newHeartbeatScheduler(properties: DeferredResultProperties): ScheduledExecutorService =
        ScheduledThreadPoolExecutor(properties.heartbeatSchedulerPoolSize) { task -> Thread(task, "deferred-result-heartbeat") }.apply {
            removeOnCancelPolicy = true
        }

    companion object {
        const val RENEWAL_SCHEDULER = "deferredResultHeartbeatScheduler"
        const val DEFERRED_RESULT_EXECUTOR = "deferredResultExecutor"
        const val DEFERRED_RESULT_THREAD_NAME_PREFIX = "deferred-result-"
    }
}
