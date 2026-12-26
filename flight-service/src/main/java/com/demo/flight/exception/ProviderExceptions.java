package com.demo.flight.exception;

public final class ProviderExceptions {

    private ProviderExceptions() {}

    public static class FournisseurRefusException extends RuntimeException {
        public FournisseurRefusException(String message) { super(message); }
    }
    public static class StockInsuffisantException extends RuntimeException {
        public StockInsuffisantException(String message) { super(message); }
    }
    public static class HoldExpireException extends RuntimeException {
        public HoldExpireException(String message) { super(message); }
    }
    public static class ServiceIndisponibleException extends RuntimeException {
        public ServiceIndisponibleException(String message) { super(message); }
    }
    public static class IdempotencyInProgressException extends RuntimeException {
        public IdempotencyInProgressException(String message) { super(message); }
    }
    public static class IdempotencyMismatchException extends RuntimeException {
        public IdempotencyMismatchException(String message) { super(message); }
    }
}
