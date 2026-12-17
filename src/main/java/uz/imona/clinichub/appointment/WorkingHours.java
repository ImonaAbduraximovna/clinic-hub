package uz.imona.clinichub.appointment;

import java.time.Duration;
import java.time.LocalTime;

/** One day's working period, split into equal slots. */
public record WorkingHours(LocalTime start, LocalTime end, int slotMinutes) {

    public WorkingHours {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("start must be before end");
        }
        if (slotMinutes <= 0) {
            throw new IllegalArgumentException("slotMinutes must be positive");
        }
    }

    /** True when {@code time} is the start of a whole slot inside the period. */
    public boolean isSlotStart(LocalTime time) {
        if (time.isBefore(start)) {
            return false;
        }
        long minutesFromStart = Duration.between(start, time).toMinutes();
        boolean aligned = minutesFromStart % slotMinutes == 0 && time.getSecond() == 0 && time.getNano() == 0;
        return aligned && !time.plusMinutes(slotMinutes).isAfter(end) && time.plusMinutes(slotMinutes).isAfter(time);
    }
}
