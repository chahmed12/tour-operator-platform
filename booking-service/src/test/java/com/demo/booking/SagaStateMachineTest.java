package com.demo.booking;

import com.demo.booking.entity.ReservationStatut;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SagaStateMachineTest {

    @Test
    void nominalTransitions_areAllowed() {
        ReservationStatut[] path = {
            ReservationStatut.PENDING, ReservationStatut.HOTEL_HELD, ReservationStatut.FLIGHT_HELD,
            ReservationStatut.PAYMENT_AUTHORIZED, ReservationStatut.HOTEL_CONFIRMED,
            ReservationStatut.FLIGHT_CONFIRMED, ReservationStatut.PAYMENT_CAPTURED, ReservationStatut.CONFIRMED
        };
        for (int i = 0; i < path.length - 1; i++) {
            ReservationStatut.verify(path[i], path[i + 1]);
        }
    }

    @Test
    void noCompensationAfterCapture() {
        assertThat(ReservationStatut.verifyAllowed(ReservationStatut.PAYMENT_CAPTURED, ReservationStatut.COMPENSATING)).isFalse();
        assertThatThrownBy(() -> ReservationStatut.verify(ReservationStatut.CONFIRMED, ReservationStatut.COMPENSATING))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void terminalStates_haveNoOutgoingTransitions() {
        assertThat(ReservationStatut.CANCELLED.isTerminal()).isTrue();
        assertThat(ReservationStatut.FAILED.isTerminal()).isTrue();
        assertThatThrownBy(() -> ReservationStatut.verify(ReservationStatut.CANCELLED, ReservationStatut.PENDING))
                .isInstanceOf(IllegalStateException.class);
    }
}
