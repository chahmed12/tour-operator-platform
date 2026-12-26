package com.demo.booking.common;

import com.demo.booking.entity.IdempotencyRecord;
import com.demo.booking.repository.IdempotencyRepository;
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
import java.util.Optional;

@Component
public class IdempotencyHelper {

    public static class MismatchException extends RuntimeException {
        public MismatchException(String m) { super(m); }
    }
    public static class InProgressException extends RuntimeException {
        public InProgressException(String m) { super(m); }
    }

    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyHelper(IdempotencyRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    public String hash(Object body) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(objectMapper.writeValueAsBytes(body == null ? java.util.Map.of() : body)));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public String claim(String scope, String key, String hash) {
        return claim(scope + ":" + key, hash);
    }

    public String claim(String key, String hash) {
        if (key == null || key.isBlank()) throw new InProgressException("Idempotency-Key obligatoire");
        return find(key).map(record -> check(record, hash)).orElseGet(() -> {
            try {
                insert(key, hash);
                return null;
            } catch (DataIntegrityViolationException ex) {
                return find(key).map(record -> check(record, hash)).orElseThrow(() -> ex);
            }
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<IdempotencyRecord> find(String key) {
        return repository.findById(key);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insert(String key, String hash) {
        repository.saveAndFlush(new IdempotencyRecord(key, hash, "IN_PROGRESS", Instant.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void complete(String key, String responseJson) {
        repository.findById(key).ifPresent(r -> repository.save(
                new IdempotencyRecord(r.getKey(), r.getRequestHash(), responseJson, r.getCreatedAt())));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String key) {
        repository.findById(key).ifPresent(r -> {
            if ("IN_PROGRESS".equals(r.getResponseBody())) repository.delete(r);
        });
    }

    private String check(IdempotencyRecord record, String hash) {
        if (!record.getRequestHash().equals(hash)) throw new MismatchException("Même clé avec un corps différent");
        if ("IN_PROGRESS".equals(record.getResponseBody())) throw new InProgressException("Requête concurrente avec la même clé");
        return record.getResponseBody();
    }

    public String toJson(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException ex) { throw new IllegalStateException(ex); }
    }

    public <T> T fromJson(String json, Class<T> type) {
        try { return objectMapper.readValue(json, type); }
        catch (JsonProcessingException ex) { throw new IllegalStateException(ex); }
    }
}
