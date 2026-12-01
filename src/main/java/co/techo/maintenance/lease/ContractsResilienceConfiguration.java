package co.techo.maintenance.lease;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.micrometer.tagged.TaggedCircuitBreakerMetrics;
import io.github.resilience4j.micrometer.tagged.TaggedRetryMetrics;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ContractsResilienceConfiguration {

    private static final String DEPENDENCY = "contracts";
    private static final double BACKOFF_MULTIPLIER = 2.0;

    @Bean
    CircuitBreakerRegistry circuitBreakerRegistry(ContractsProperties properties) {
        return CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
                .slidingWindowSize(properties.windowSize())
                .minimumNumberOfCalls(properties.minimumCalls())
                .failureRateThreshold(properties.failureRate())
                .waitDurationInOpenState(properties.openDuration())
                .recordException(TransientContractsFailure.class::isInstance)
                .build());
    }

    @Bean
    RetryRegistry retryRegistry(ContractsProperties properties) {
        return RetryRegistry.of(RetryConfig.custom()
                .maxAttempts(properties.maxAttempts())
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
                        properties.initialBackoff(), BACKOFF_MULTIPLIER))
                .retryOnException(TransientContractsFailure.class::isInstance)
                .build());
    }

    @Bean
    CircuitBreaker contractsCircuitBreaker(CircuitBreakerRegistry registry) {
        return registry.circuitBreaker(DEPENDENCY);
    }

    @Bean
    Retry contractsRetry(RetryRegistry registry) {
        return registry.retry(DEPENDENCY);
    }

    @Bean
    MeterBinder circuitBreakerMetrics(CircuitBreakerRegistry registry) {
        return TaggedCircuitBreakerMetrics.ofCircuitBreakerRegistry(registry);
    }

    @Bean
    MeterBinder retryMetrics(RetryRegistry registry) {
        return TaggedRetryMetrics.ofRetryRegistry(registry);
    }
}
