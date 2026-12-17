package uz.imona.clinichub.auth;

public enum Role {
    /** Manages doctors, staff accounts and prices. */
    ADMIN,
    /** Front desk: registers patients, books, checks in and takes payments. */
    RECEPTION,
    /** Sees and completes only their own appointments. */
    DOCTOR
}
