package uz.imona.clinichub.doctor;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    List<Doctor> findByActiveTrueOrderByFullName();

    List<Doctor> findAllByOrderByFullName();
}
