package com.demo.booking.entity;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Machine à états explicite de la saga de réservation. */
public enum ReservationStatut {
    PENDING,
    HOTEL_HELD,
    FLIGHT_HELD,
    PAYMENT_AUTHORIZED,
    HOTEL_CONFIRMED,
    FLIGHT_CONFIRMED,
    PAYMENT_CAPTURED,
    CONFIRMED,
    COMPENSATING,
    COMPENSATION_FAILED,
    INTERVENTION_REQUISE,
    CANCEL_REQUESTED,
    CANCELLED,
    FAILED;

    private static final Map<ReservationStatut, Set<ReservationStatut>> TRANSITIONS = new EnumMap<>(ReservationStatut.class);

    static {
        TRANSITIONS.put(PENDING, Set.of(HOTEL_HELD, COMPENSATING, CANCEL_REQUESTED, FAILED, INTERVENTION_REQUISE));
        TRANSITIONS.put(HOTEL_HELD, Set.of(FLIGHT_HELD, COMPENSATING, CANCEL_REQUESTED, FAILED));
        TRANSITIONS.put(FLIGHT_HELD, Set.of(PAYMENT_AUTHORIZED, COMPENSATING, CANCEL_REQUESTED, FAILED));
        TRANSITIONS.put(PAYMENT_AUTHORIZED, Set.of(HOTEL_CONFIRMED, COMPENSATING, CANCEL_REQUESTED, FAILED));
        TRANSITIONS.put(HOTEL_CONFIRMED, Set.of(FLIGHT_CONFIRMED, COMPENSATING, CANCEL_REQUESTED, FAILED));
        TRANSITIONS.put(FLIGHT_CONFIRMED, Set.of(PAYMENT_CAPTURED, COMPENSATING, CANCEL_REQUESTED, FAILED, INTERVENTION_REQUISE));
        // Point de non-retour : aucune compensation après capture
        TRANSITIONS.put(PAYMENT_CAPTURED, Set.of(CONFIRMED, CANCEL_REQUESTED, INTERVENTION_REQUISE));
        TRANSITIONS.put(CONFIRMED, Set.of(CANCEL_REQUESTED));
        TRANSITIONS.put(COMPENSATING, Set.of(CANCELLED, COMPENSATION_FAILED, FAILED, INTERVENTION_REQUISE));
        TRANSITIONS.put(COMPENSATION_FAILED, Set.of(INTERVENTION_REQUISE, CANCELLED));
        TRANSITIONS.put(INTERVENTION_REQUISE, Set.of(CANCEL_REQUESTED, CONFIRMED));
        TRANSITIONS.put(CANCEL_REQUESTED, Set.of(COMPENSATING, CANCELLED, INTERVENTION_REQUISE, FAILED));
        TRANSITIONS.put(CANCELLED, Set.of());
        TRANSITIONS.put(FAILED, Set.of());
    }

    public static void verify(ReservationStatut from, ReservationStatut to) {
        if (!verifyAllowed(from, to)) {
            throw new IllegalStateException("Transition interdite : " + from + " -> " + to);
        }
    }

    public static boolean verifyAllowed(ReservationStatut from, ReservationStatut to) {
        if (from == null) return to == PENDING;
        return TRANSITIONS.get(from).contains(to);
    }

    public boolean isTerminal() {
        return this == CANCELLED || this == FAILED;
    }

    public boolean isBeforeCapture() {
        return switch (this) {
            case PENDING, HOTEL_HELD, FLIGHT_HELD, PAYMENT_AUTHORIZED, HOTEL_CONFIRMED, FLIGHT_CONFIRMED -> true;
            default -> false;
        };
    }
}
