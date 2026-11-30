package org.octopusden.cloud.commons.deferred.result.core.model

class DeferredResultException(
    message: String,
    cause: Throwable,
) : RuntimeException(message, cause)
