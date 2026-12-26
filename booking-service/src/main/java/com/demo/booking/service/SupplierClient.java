package com.demo.booking.service;

import com.demo.booking.exception.BookingExceptions.DefaillancesFournisseurException;
import com.demo.booking.exception.BookingExceptions.ResultatInconnuException;
import com.demo.booking.exception.BookingExceptions.ServiceIndisponibleException;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Client HTTP vers les services externes simulés.
 * Décorateurs Resilience4j : TimeLimiter (interne) -> CircuitBreaker -> Retry (externe).
 * Le Retry ne s'applique qu'aux opérations idempotentes (toutes passent une Idempotency-Key).
 */
@Component
public class SupplierClient {

    private static final Logger log = LoggerFactory.getLogger(SupplierClient.class);

    private final RestClient hotel;
    private final RestClient flight;
    private final RestClient payment;
    private final RestClient catalog;
    private final TimeLimiterRegistry timeLimiters;
    private final CircuitBreakerRegistry circuitBreakers;
    private final RetryRegistry retries;
    private final Executor executor;
    private final String serviceKey;
    private final String correlationHeader;

    public SupplierClient(@Qualifier("hotelClient") RestClient hotel,
                          @Qualifier("flightClient") RestClient flight,
                          @Qualifier("paymentClient") RestClient payment,
                          @Qualifier("catalogClient") RestClient catalog,
                          TimeLimiterRegistry timeLimiters,
                          CircuitBreakerRegistry circuitBreakers,
                          RetryRegistry retries,
                          @Qualifier("sagaExecutor") Executor executor,
                          @Value("${app.security.service-key}") String serviceKey) {
        this.hotel = hotel;
        this.flight = flight;
        this.payment = payment;
        this.catalog = catalog;
        this.timeLimiters = timeLimiters;
        this.circuitBreakers = circuitBreakers;
        this.retries = retries;
        this.executor = executor;
        this.serviceKey = serviceKey;
        this.correlationHeader = "X-Correlation-Id";
    }

    public JsonNode call(String instance, HttpMethod method, String path, Object body,
                         String idempotencyKey, String correlationId) {
        return execute(instance, () -> {
            RestClient.RequestBodySpec spec = raw(instance).method(method)
                    .uri(path)
                    .header("Idempotency-Key", idempotencyKey)
                    .header(correlationHeader, correlationId)
                    .header("X-Service-Key", serviceKey);
            if (body != null) {
                spec.body(body);
            }
            JsonNode result = spec.retrieve().body(JsonNode.class);
            return result == null ? com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode() : result;
        });
    }

    /** Vérification par référence après timeout : sans retry, timeout court, pas de corps. */
    public JsonNode verify(String instance, String path, String correlationId) {
        TimeLimiter tl = timeLimiters.timeLimiter("verification");
        try {
            return tl.executeFutureSupplier(() -> CompletableFuture.supplyAsync(() ->
                    raw(instance).get().uri(path)
                            .header(correlationHeader, correlationId)
                            .header("X-Service-Key", serviceKey)
                            .retrieve().body(JsonNode.class), executor));
        } catch (Exception ex) {
            Throwable root = unwrap(ex);
            if (root instanceof TimeoutException) throw new ResultatInconnuException("Vérification en timeout : " + path);
            if (root instanceof HttpStatusCodeException hs) {
                if (hs.getStatusCode().value() == 404) return null;
                throw new DefaillancesFournisseurException("Vérification échouée : " + root.getMessage(), hs.getStatusCode().value());
            }
            throw new ServiceIndisponibleException("Vérification indisponible : " + root.getMessage());
        }
    }

    private <T> T execute(String instance, Supplier<T> supplier) {
        TimeLimiter tl = timeLimiters.timeLimiter(instance);
        CircuitBreaker cb = circuitBreakers.circuitBreaker(instance);
        Retry retry = retries.retry(instance);

        Callable<T> timed = tl.decorateFutureSupplier(() ->
                CompletableFuture.supplyAsync(() -> {
                    try {
                        return supplier.get();
                    } catch (RuntimeException ex) {
                        throw new CompletionException(ex);
                    }
                }, executor));

        Supplier<T> guarded = () -> {
            try {
                return timed.call();
            } catch (Exception ex) {
                Throwable root = unwrap(ex);
                if (root instanceof TimeoutException) {
                    throw new ResultatInconnuException("Timeout vers " + instance + " : résultat inconnu");
                }
                if (root instanceof HttpStatusCodeException hs) {
                    throw new DefaillancesFournisseurException("Refus " + instance + " (" + hs.getStatusCode().value() + ")", hs.getStatusCode().value());
                }
                if (hasCause(root, java.net.SocketTimeoutException.class)) {
                    throw new ResultatInconnuException("Timeout de lecture vers " + instance + " : résultat inconnu");
                }
                if (root instanceof ResourceAccessException) {
                    throw new ServiceIndisponibleException("Indisponibilité " + instance + " : " + root.getMessage());
                }
                if (root instanceof RuntimeException re) throw re;
                throw new ServiceIndisponibleException("Erreur " + instance + " : " + root.getMessage());
            }
        };

        return Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(cb, guarded)).get();
    }

    private RestClient raw(String instance) {
        return switch (instance) {
            case "hotel" -> hotel;
            case "flight" -> flight;
            case "payment" -> payment;
            case "catalog" -> catalog;
            default -> throw new IllegalArgumentException("Instance inconnue : " + instance);
        };
    }

    private boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        for (Throwable cur = t; cur != null; cur = cur.getCause()) {
            if (type.isInstance(cur)) return true;
            if (cur.getCause() == cur) break;
        }
        return false;
    }

    private Throwable unwrap(Throwable ex) {
        Throwable cur = ex;
        while ((cur instanceof CompletionException || cur instanceof java.util.concurrent.ExecutionException)
                && cur.getCause() != null) {
            cur = cur.getCause();
        }
        return cur;
    }
}
