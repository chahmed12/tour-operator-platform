package com.demo.payment.common;

import com.demo.payment.entity.IdempotencyRecord;
import com.demo.payment.exception.ProviderExceptions.IdempotencyInProgressException;
import com.demo.payment.exception.ProviderExceptions.IdempotencyMismatchException;
import com.demo.payment.repository.IdempotencyRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/** Idempotence persist?e : contrainte d'unicit? (scope, cl?) et empreinte du corps. */
@Component
public class IdempotencyHelper {

    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyHelper(IdempotencyRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public String hash(Object body) {
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(body == null ? java.util.Map.of() : body);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Impossible de hacher la requ?te", ex);
        }
    }

    /** Retourne la r?ponse stock?e si la cl? existe ; sinon r?serve la cl? et retourne null. */
    public String claim(String scope, String key, String hash) {
        if (key == null || key.isBlank()) {
            throw new IdempotencyInProgressException("Idempotency-Key obligatoire");
        }
        return find(scope, key)
                .map(record -> check(record, hash))
                .orElseGet(() -> {
                    try {
                        insert(scope, key, hash);
                        return null;
                    } catch (DataIntegrityViolationException ex) {
                        return find(scope, key)
                                .map(record -> check(record, hash))
                                .orElseThrow(() -> ex);
                    }
                });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public java.util.Optional<IdempotencyRecord> find(String scope, String key) {
        return repository.findByScopeAndKey(scope, key);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insert(String scope, String key, String hash) {
        repository.saveAndFlush(new IdempotencyRecord(key, scope, hash, "IN_PROGRESS", Instant.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(String scope, String key, String responseJson) {
        repository.findByScopeAndKey(scope, key).ifPresent(record ->
                repository.save(new IdempotencyRecord(record.getKey(), record.getScope(),
                        record.getRequestHash(), responseJson, record.getCreatedAt())));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String scope, String key) {
        repository.findByScopeAndKey(scope, key).ifPresent(record -> {
            if ("IN_PROGRESS".equals(record.getResponseBody())) {
                repository.delete(record);
            }
        });
    }

    private String check(IdempotencyRecord record, String hash) {
        if (!record.getRequestHash().equals(hash)) {
            throw new IdempotencyMismatchException("M?me cl? Idempotency-Key avec un corps diff?rent");
        }
        if ("IN_PROGRESS".equals(record.getResponseBody())) {
            throw new IdempotencyInProgressException("Requ?te concurrente avec la m?me cl? Idempotency-Key");
        }
        return record.getResponseBody();
    }

    public String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public <T> T fromJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
