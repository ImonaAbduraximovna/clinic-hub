package uz.imona.clinichub.appointment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class SlotCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2030, 3, 4);
    private static final WorkingHours NINE_TO_TWELVE = new WorkingHours(LocalTime.of(9, 0), LocalTime.of(12, 0), 30);

    @Test
    void emptyDayOffersEverySlot() {
        List<LocalDateTime> slots = SlotCalculator.freeSlots(DAY, NINE_TO_TWELVE, List.of(), DAY.atStartOfDay());

        assertThat(slots).hasSize(6);
        assertThat(slots.get(0)).isEqualTo(DAY.atTime(9, 0));
        assertThat(slots.get(5)).isEqualTo(DAY.atTime(11, 30));
    }

    @Test
    void bookedSlotsAreSkipped() {
        List<SlotCalculator.Busy> busy = List.of(
                new SlotCalculator.Busy(DAY.atTime(9, 30), DAY.atTime(10, 0)),
                new SlotCalculator.Busy(DAY.atTime(11, 0), DAY.atTime(11, 30)));

        List<LocalDateTime> slots = SlotCalculator.freeSlots(DAY, NINE_TO_TWELVE, busy, DAY.atStartOfDay());

        assertThat(slots).containsExactly(
                DAY.atTime(9, 0), DAY.atTime(10, 0), DAY.atTime(10, 30), DAY.atTime(11, 30));
    }

    @Test
    void slotsBeforeNowAreNotOffered() {
        List<LocalDateTime> slots = SlotCalculator.freeSlots(DAY, NINE_TO_TWELVE, List.of(), DAY.atTime(10, 15));

        assertThat(slots).containsExactly(DAY.atTime(10, 30), DAY.atTime(11, 0), DAY.atTime(11, 30));
    }

    @Test
    void lastPartialSlotIsDropped() {
        WorkingHours uneven = new WorkingHours(LocalTime.of(9, 0), LocalTime.of(10, 10), 30);

        assertThat(SlotCalculator.freeSlots(DAY, uneven, List.of(), DAY.atStartOfDay()))
                .containsExactly(DAY.atTime(9, 0), DAY.atTime(9, 30));
    }

    @Test
    void slotStartMustBeAlignedAndFitInsideHours() {
        assertThat(NINE_TO_TWELVE.isSlotStart(LocalTime.of(9, 0))).isTrue();
        assertThat(NINE_TO_TWELVE.isSlotStart(LocalTime.of(11, 30))).isTrue();
        assertThat(NINE_TO_TWELVE.isSlotStart(LocalTime.of(9, 10))).isFalse();
        assertThat(NINE_TO_TWELVE.isSlotStart(LocalTime.of(8, 30))).isFalse();
        assertThat(NINE_TO_TWELVE.isSlotStart(LocalTime.of(12, 0))).isFalse();
    }
}
