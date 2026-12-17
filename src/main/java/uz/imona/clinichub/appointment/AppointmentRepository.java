package uz.imona.clinichub.appointment;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @Query("""
            select count(a) from Appointment a
            where a.doctor.id = :doctorId and a.status not in :released
              and a.startAt < :end and a.endAt > :start
            """)
    long countDoctorOverlaps(@Param("doctorId") Long doctorId, @Param("start") LocalDateTime start,
                             @Param("end") LocalDateTime end,
                             @Param("released") Collection<AppointmentStatus> released);

    @Query("""
            select count(a) from Appointment a
            where a.patient.id = :patientId and a.status not in :released
              and a.startAt < :end and a.endAt > :start
            """)
    long countPatientOverlaps(@Param("patientId") Long patientId, @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end,
                              @Param("released") Collection<AppointmentStatus> released);

    @Query("""
            select a from Appointment a join fetch a.doctor join fetch a.patient
            where a.startAt >= :from and a.startAt < :to
            order by a.startAt
            """)
    List<Appointment> findInRange(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select a from Appointment a join fetch a.doctor join fetch a.patient
            where a.doctor.id = :doctorId and a.startAt >= :from and a.startAt < :to
            order by a.startAt
            """)
    List<Appointment> findInRangeForDoctor(@Param("doctorId") Long doctorId,
                                           @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
