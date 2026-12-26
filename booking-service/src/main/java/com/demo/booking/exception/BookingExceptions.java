package com.demo.booking.exception;

public final class BookingExceptions {

    private BookingExceptions() {}

    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String m) { super(m); }
    }
    public static class TransitionInterditeException extends RuntimeException {
        public TransitionInterditeException(String m) { super(m); }
    }
    public static class ResultatInconnuException extends RuntimeException {
        public ResultatInconnuException(String m) { super(m); }
    }
    public static class DefaillancesFournisseurException extends RuntimeException {
        public final int status;
        public DefaillancesFournisseurException(String m, int status) { super(m); this.status = status; }
    }
    public static class ServiceIndisponibleException extends RuntimeException {
        public ServiceIndisponibleException(String m) { super(m); }
    }
    public static class ReservationAnnuleeAvantCreationException extends RuntimeException {
        public ReservationAnnuleeAvantCreationException(String m) { super(m); }
    }
}
