package uz.imona.clinichub.patient;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    boolean existsByPhone(String phone);

    boolean existsByPhoneAndIdNot(String phone, Long id);

    @Query("""
            select p from Patient p
            where lower(p.fullName) like lower(concat('%', :q, '%'))
               or p.phone like concat('%', :q, '%')
            """)
    Page<Patient> search(@Param("q") String query, Pageable pageable);
}
