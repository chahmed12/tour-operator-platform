package com.demo.catalog.exception;

public class CatalogExceptions extends RuntimeException {

    public CatalogExceptions(String message) {
        super(message);
    }

    /** Ressource demandee inconnue : 404. */
    public static class ResourceNotFoundException extends RuntimeException {
        public ResourceNotFoundException(String message) { super(message); }
    }

    /** Regle métier refusee (dates incoherentes, capacite incompatible...) : 422. */
    public static class DevisInvalideException extends RuntimeException {
        public DevisInvalideException(String message) { super(message); }
    }
}
