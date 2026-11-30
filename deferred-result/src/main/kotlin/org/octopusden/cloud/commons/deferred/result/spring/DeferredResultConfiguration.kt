package org.octopusden.cloud.commons.deferred.result.spring

import com.fasterxml.jackson.databind.ObjectMapper
import org.octopusden.cloud.commons.deferred.result.core.DefaultDeferredResultManager
import org.octopusden.cloud.commons.deferred.result.core.DeferredResultManager
import org.octopusden.cloud.commons.deferred.result.serialize.DeferredResultSerializer
import org.octopusden.cloud.commons.deferred.result.serialize.JacksonDeferredResultSerializer
import org.octopusden.cloud.commons.deferred.result.storage.DeferredResultStorage
import org.octopusden.cloud.commons.deferred.result.storage.ValkeyDeferredResultStorage
import org.redisson.api.RedissonClient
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
class DeferredResultConfiguration {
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

    @Bean(name = [DEFERRED_RESULT_EXECUTOR])
    @ConditionalOnMissingBean(name = [DEFERRED_RESULT_EXECUTOR])
    fun deferredResultExecutor(properties: DeferredResultProperties): ThreadPoolTaskExecutor =
        ThreadPoolTaskExecutor().apply {
            val executor = properties.executor

            executor.corePoolSize.let { corePoolSize = it }
            executor.maxPoolSize.let { maxPoolSize = it }
            executor.queueCapacity.let { queueCapacity = it }
            executor.keepAliveSeconds?.let { keepAliveSeconds = it }
            executor.allowCoreThreadTimeout?.let { setAllowCoreThreadTimeOut(it) }
            executor.preStartAllCoreThreads?.let { setPrestartAllCoreThreads(it) }

            setThreadNamePrefix(DEFERRED_RESULT_THREAD_NAME_PREFIX)
        }

    @Bean(name = [RENEWAL_SCHEDULER], destroyMethod = "shutdownNow")
    @ConditionalOnMissingBean(name = [RENEWAL_SCHEDULER])
    fun deferredResultHeartbeatScheduler(properties: DeferredResultProperties): ScheduledExecutorService =
        ScheduledThreadPoolExecutor(properties.heartbeatSchedulerPoolSize) { task -> Thread(task, "deferred-result-heartbeat") }.apply {
            removeOnCancelPolicy = true
        }

    @Bean
    @ConditionalOnMissingBean
    fun deferredResultManager(
        deferredResultStorage: DeferredResultStorage,
        deferredResultSerializer: DeferredResultSerializer,
        @Qualifier(DEFERRED_RESULT_EXECUTOR)
        executor: Executor,
        @Qualifier(RENEWAL_SCHEDULER) renewalScheduler: ScheduledExecutorService,
        properties: DeferredResultProperties,
    ): DeferredResultManager =
        DefaultDeferredResultManager(
            deferredResultStorage = deferredResultStorage,
            serializer = deferredResultSerializer,
            executor = executor,
            renewalScheduler = renewalScheduler,
            processingTtl = properties.processingTtl,
            resultTtl = properties.resultTtl,
            cancelRetryInterval = properties.cancelRetryInterval,
            publishRetry = properties.publishRetry,
        )

    companion object {
        const val RENEWAL_SCHEDULER = "deferredResultHeartbeatScheduler"
        const val DEFERRED_RESULT_EXECUTOR = "deferredResultExecutor"
        const val DEFERRED_RESULT_THREAD_NAME_PREFIX = "deferred-result-"
    }
}
