package uz.imona.clinichub.appointment;

import java.util.EnumSet;
import java.util.Set;

/**
 * Appointment lifecycle:
 * BOOKED -> CHECKED_IN -> COMPLETED, with CANCELLED and NO_SHOW as exits.
 */
public enum AppointmentStatus {
    BOOKED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    /** Statuses that no longer hold the doctor's or patient's time. */
    public static final Set<AppointmentStatus> RELEASED = EnumSet.of(CANCELLED, NO_SHOW);

    public boolean canMoveTo(AppointmentStatus next) {
        return switch (this) {
            case BOOKED -> next == CHECKED_IN || next == CANCELLED || next == NO_SHOW;
            case CHECKED_IN -> next == COMPLETED || next == CANCELLED;
            case COMPLETED, CANCELLED, NO_SHOW -> false;
        };
    }
}
