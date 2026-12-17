package uz.imona.clinichub.billing;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Query("""
            select i from Invoice i join fetch i.appointment a join fetch a.patient join fetch a.doctor
            where i.status in :statuses
            order by i.createdAt
            """)
    List<Invoice> findByStatusIn(@Param("statuses") Collection<InvoiceStatus> statuses);

    @Query("""
            select i from Invoice i join fetch i.appointment a join fetch a.patient join fetch a.doctor
            where i.id = :id
            """)
    Optional<Invoice> findWithDetails(@Param("id") Long id);

    @Query("""
            select i from Invoice i join fetch i.appointment a join fetch a.doctor
            where a.startAt >= :from and a.startAt < :to
            """)
    List<Invoice> findForAppointmentsBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
