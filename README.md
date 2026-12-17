# Clinic Hub

[![CI](https://github.com/ImonaAbduraximovna/clinic-hub/actions/workflows/ci.yml/badge.svg)](https://github.com/ImonaAbduraximovna/clinic-hub/actions/workflows/ci.yml)

Backend for a multi-doctor clinic: patient records, doctors' weekly schedules, appointment booking without double bookings, visit completion and billing with part payments.

Java 21 · Spring Boot 3 · PostgreSQL · Flyway · Spring Security (JWT) · Testcontainers

> Portfolio project. It is not deployed for a real clinic, but it is built the way I would build one for production.

## What it does

| Area | Features |
|---|---|
| Doctors | Specialty, room, consultation fee, one working period per weekday with its own slot length |
| Patients | Registration with unique phone number, search by name or phone, paging |
| Booking | Free-slot lookup per day, booking only on real slot boundaries inside working hours, no bookings in the past |
| No double booking | A doctor cannot have two patients at once, and a patient cannot be in two rooms at once |
| Visit flow | `BOOKED → CHECKED_IN → COMPLETED`, plus `CANCELLED` and `NO_SHOW`; illegal moves are refused |
| Billing | Completing a visit raises an invoice at the doctor's fee; part payments, no overpayment |
| Roles | `ADMIN` manages doctors, staff and reports · `RECEPTION` registers, books and takes payments · `DOCTOR` sees and completes only their own appointments |
| Reports | Daily totals: visits, cancellations, no-shows, billed vs collected, per-doctor breakdown |

## Design decisions

**Double booking is stopped twice.** The service checks for overlaps first so the user gets a clear `409` message. The database then has the final word: PostgreSQL exclusion constraints (`btree_gist`) forbid overlapping time ranges for the same doctor or the same patient, ignoring cancelled and no-show visits. Two receptionists clicking "Book" at the same second cannot both win.

```sql
CONSTRAINT appointment_doctor_no_overlap EXCLUDE USING gist (
    doctor_id WITH =, tsrange(start_at, end_at) WITH &&
) WHERE (status NOT IN ('CANCELLED', 'NO_SHOW'))
```

**Rules live in the domain.** The status machine is in `AppointmentStatus`, payment rules in `Invoice.pay`, slot arithmetic in `SlotCalculator`. These are plain Java and are unit-tested without Spring.

**Time is injected.** Every "now" comes from a `Clock` in the clinic's time zone (`Asia/Tashkent` by default), so behaviour does not depend on the server's zone.

**Stateless security.** Login returns a signed JWT (HS256) carrying the role and, for doctors, their doctor id. Method-level `@PreAuthorize` rules guard each endpoint, and the service layer enforces "doctors see only their own data".

**Schema is versioned.** Flyway owns the schema; Hibernate only validates it (`ddl-auto: validate`). Optimistic locking (`@Version`) protects appointments and invoices from lost updates.

**Errors are predictable.** All errors are RFC 7807 problem responses: `404` not found, `409` conflict, `422` broken business rule, `400` validation with per-field messages.

## API overview

| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/login` | anyone |
| POST | `/api/users` | admin |
| GET, POST, PUT | `/api/doctors`, `/api/doctors/{id}` | read: staff · write: admin |
| GET | `/api/doctors/{id}/slots?date=` | staff |
| GET, POST, PUT | `/api/patients`, `/api/patients/{id}` | read: staff · write: admin, reception |
| POST | `/api/appointments` | admin, reception |
| GET | `/api/appointments?date=&doctorId=` | staff (doctors get only their own) |
| PATCH | `/api/appointments/{id}/status` | staff (doctors may only complete) |
| GET | `/api/invoices/outstanding` | admin, reception |
| POST | `/api/invoices/{id}/payments` | admin, reception |
| GET | `/api/reports/daily?date=` | admin |

Interactive docs: `http://localhost:8080/swagger-ui.html`. Ready-made requests are in [`http/clinic.http`](http/clinic.http).

## Run it

With Docker:

```bash
docker compose up --build
```

Without Docker for the app (PostgreSQL still needed):

```bash
docker compose up -d db
mvn spring-boot:run
```

Log in with `admin` / `admin12345` (set `ADMIN_USERNAME`, `ADMIN_PASSWORD` and `JWT_SECRET` for any real environment).

## Tests

```bash
mvn verify
```

- Unit tests: slot calculation, status transitions.
- Integration tests boot the whole application against a real PostgreSQL 16 in Docker (Testcontainers): login and 401s, double booking and the free-slot list, patient overlap across doctors, schedule rules, the visit-to-payment flow, and role restrictions for doctors.

CI runs the full suite on every push.

## Project layout

```
src/main/java/uz/imona/clinichub
├── appointment   booking, slots, status machine
├── auth          users, roles, JWT login
├── billing       invoices and payments
├── common        errors and paging
├── config        security, clock, OpenAPI
├── doctor        doctors and weekly schedules
├── patient       patient records
└── report        daily report
```
