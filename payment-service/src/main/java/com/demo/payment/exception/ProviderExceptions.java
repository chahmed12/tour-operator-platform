package com.demo.payment.exception;

public final class ProviderExceptions {

    private ProviderExceptions() {}

    public static class PaiementRefusException extends RuntimeException {
        public PaiementRefusException(String message) { super(message); }
    }
    public static class SoldeInsuffisantException extends RuntimeException {
        public SoldeInsuffisantException(String message) { super(message); }
    }
    public static class TransitionInterditeException extends RuntimeException {
        public TransitionInterditeException(String message) { super(message); }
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
