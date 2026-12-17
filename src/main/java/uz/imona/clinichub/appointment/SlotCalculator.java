package uz.imona.clinichub.appointment;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Pure slot arithmetic, kept free of Spring so it is cheap to test. */
public final class SlotCalculator {

    private SlotCalculator() {
    }

    public record Busy(LocalDateTime start, LocalDateTime end) {

        boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
            return start.isBefore(otherEnd) && end.isAfter(otherStart);
        }
    }

    /**
     * Slot start times on {@code date} that do not overlap any busy period and do not
     * start before {@code notBefore} (so today's past slots are never offered).
     */
    public static List<LocalDateTime> freeSlots(LocalDate date, WorkingHours hours, List<Busy> busy,
                                                LocalDateTime notBefore) {
        List<LocalDateTime> free = new ArrayList<>();
        LocalDateTime dayEnd = date.atTime(hours.end());
        LocalDateTime slotStart = date.atTime(hours.start());
        while (!slotStart.plusMinutes(hours.slotMinutes()).isAfter(dayEnd)) {
            LocalDateTime slotEnd = slotStart.plusMinutes(hours.slotMinutes());
            LocalDateTime candidate = slotStart;
            boolean taken = busy.stream().anyMatch(b -> b.overlaps(candidate, slotEnd));
            if (!taken && !candidate.isBefore(notBefore)) {
                free.add(candidate);
            }
            slotStart = slotEnd;
        }
        return free;
    }
}
