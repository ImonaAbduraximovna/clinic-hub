package uz.imona.clinichub.doctor;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Entity
@Table(name = "doctor")
public class Doctor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(nullable = false)
    private String specialty;

    private String room;

    @Column(name = "consultation_fee", nullable = false, precision = 12, scale = 2)
    private BigDecimal consultationFee;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "doctor", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DoctorSchedule> schedule = new ArrayList<>();

    protected Doctor() {
    }

    public Doctor(String fullName, String specialty, String room, BigDecimal consultationFee) {
        this.fullName = fullName;
        this.specialty = specialty;
        this.room = room;
        this.consultationFee = consultationFee;
    }

    /** Replaces the weekly schedule; at most one working period per weekday. */
    public void replaceSchedule(List<DoctorSchedule> items) {
        schedule.clear();
        for (DoctorSchedule item : items) {
            item.attachTo(this);
            schedule.add(item);
        }
    }

    public Optional<DoctorSchedule> scheduleFor(DayOfWeek day) {
        return schedule.stream().filter(item -> item.getDayOfWeek() == day).findFirst();
    }

    public void update(String fullName, String specialty, String room, BigDecimal consultationFee, boolean active) {
        this.fullName = fullName;
        this.specialty = specialty;
        this.room = room;
        this.consultationFee = consultationFee;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getSpecialty() {
        return specialty;
    }

    public String getRoom() {
        return room;
    }

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public boolean isActive() {
        return active;
    }

    public List<DoctorSchedule> getSchedule() {
        return schedule;
    }
}
