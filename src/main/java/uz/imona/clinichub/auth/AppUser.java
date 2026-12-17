package uz.imona.clinichub.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** Set only for DOCTOR accounts: links the login to a doctor record. */
    @Column(name = "doctor_id")
    private Long doctorId;

    protected AppUser() {
    }

    public AppUser(String username, String passwordHash, Role role, Long doctorId) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.doctorId = doctorId;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public Long getDoctorId() {
        return doctorId;
    }
}
