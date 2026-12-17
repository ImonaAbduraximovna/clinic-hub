package uz.imona.clinichub.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static uz.imona.clinichub.appointment.AppointmentStatus.BOOKED;
import static uz.imona.clinichub.appointment.AppointmentStatus.CANCELLED;
import static uz.imona.clinichub.appointment.AppointmentStatus.CHECKED_IN;
import static uz.imona.clinichub.appointment.AppointmentStatus.COMPLETED;
import static uz.imona.clinichub.appointment.AppointmentStatus.NO_SHOW;

import org.junit.jupiter.api.Test;

class AppointmentStatusTest {

    @Test
    void normalVisitFlow() {
        assertThat(BOOKED.canMoveTo(CHECKED_IN)).isTrue();
        assertThat(CHECKED_IN.canMoveTo(COMPLETED)).isTrue();
    }

    @Test
    void cannotCompleteWithoutCheckIn() {
        assertThat(BOOKED.canMoveTo(COMPLETED)).isFalse();
    }

    @Test
    void finishedAppointmentsAreFinal() {
        for (AppointmentStatus next : AppointmentStatus.values()) {
            assertThat(COMPLETED.canMoveTo(next)).isFalse();
            assertThat(CANCELLED.canMoveTo(next)).isFalse();
            assertThat(NO_SHOW.canMoveTo(next)).isFalse();
        }
    }

    @Test
    void onlyCancelledAndNoShowReleaseTheSlot() {
        assertThat(AppointmentStatus.RELEASED).containsExactlyInAnyOrder(CANCELLED, NO_SHOW);
    }
}
