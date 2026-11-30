package org.octopusden.cloud.commons.deferred.result.spring

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.octopusden.cloud.commons.deferred.result.core.DeferredResultManager
import org.octopusden.cloud.commons.deferred.result.storage.DeferredResultStorage
import org.redisson.api.RedissonClient
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import java.lang.reflect.Proxy
import java.util.concurrent.Executor
import java.util.concurrent.ScheduledExecutorService

class DeferredResultConfigurationTest {
    private val runner = ApplicationContextRunner()
        .withUserConfiguration(DeferredResultConfiguration::class.java)
        .withBean(ObjectMapper::class.java, { jacksonObjectMapper() })
        .withBean(RedissonClient::class.java, { redissonStub() })

    @Test
    fun createsDeferredResultBeans() {
        runner.run { context ->
            assertThat(context).hasSingleBean(DeferredResultManager::class.java)
            assertThat(context).hasSingleBean(DeferredResultStorage::class.java)
            assertThat(context).doesNotHaveBean(Executor::class.java)
            assertThat(context).doesNotHaveBean(ScheduledExecutorService::class.java)
        }
    }

    @Test
    fun bindsIndependentTtls() {
        runner
            .withPropertyValues(
                "deferred-result.processing-ttl=20m",
                "deferred-result.result-ttl=5m",
                "deferred-result.cancel-retry-interval=15s",
                "deferred-result.heartbeat-scheduler-pool-size=3",
            ).run { context ->
                val properties = context.getBean(DeferredResultProperties::class.java)
                assertThat(properties.processingTtl).isEqualTo(java.time.Duration.ofMinutes(20))
                assertThat(properties.resultTtl).isEqualTo(java.time.Duration.ofMinutes(5))
                assertThat(properties.cancelRetryInterval).isEqualTo(java.time.Duration.ofSeconds(15))
                assertThat(properties.heartbeatSchedulerPoolSize).isEqualTo(3)
            }
    }

    @Test
    fun rejectsNonPositiveTtls() {
        listOf("processing-ttl", "result-ttl", "cancel-retry-interval").forEach { property ->
            runner.withPropertyValues("deferred-result.$property=0ms").run { context ->
                assertThat(context).hasFailed()
            }
        }
        runner.withPropertyValues("deferred-result.heartbeat-scheduler-pool-size=0").run { context ->
            assertThat(context).hasFailed()
        }
    }

    private fun redissonStub(): RedissonClient =
        Proxy.newProxyInstance(
            RedissonClient::class.java.classLoader,
            arrayOf(RedissonClient::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "toString" -> "RedissonClientStub"
                "hashCode" -> 0
                "equals" -> false
                else -> throw UnsupportedOperationException(method.name)
            }
        } as RedissonClient
}
