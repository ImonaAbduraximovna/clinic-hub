package uz.imona.clinichub.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Runs the real API against a real PostgreSQL, so the exclusion constraints,
 * Flyway migrations and JWT security are all exercised.
 */
@Testcontainers
@SpringBootTest(properties = {
        "app.bootstrap.admin-username=admin",
        "app.bootstrap.admin-password=admin-test-pass"
})
@AutoConfigureMockMvc
class ClinicApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final AtomicInteger PHONE = new AtomicInteger(901000000);
    private static final LocalDate TOMORROW = LocalDate.now(ZoneId.of("Asia/Tashkent")).plusDays(1);

    @Autowired
    MockMvc mvc;

    String adminToken;

    @BeforeEach
    void logIn() throws Exception {
        adminToken = login("admin", "admin-test-pass");
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/doctors")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"nope-nope\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void doubleBookingIsRejectedAndCancellationFreesTheSlot() throws Exception {
        long doctor = createDoctor("Dr. Karimova", "150000.00");
        long first = createPatient("Aziza Rahimova");
        long second = createPatient("Bekzod Tursunov");
        String tenAm = TOMORROW + "T10:00";

        long appointment = book(doctor, first, tenAm).andExpect(status().isCreated()).id();

        book(doctor, second, tenAm).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("This slot is already taken"));

        String slots = authorized(get("/api/doctors/" + doctor + "/slots").param("date", TOMORROW.toString()))
                .andExpect(status().isOk()).body();
        List<String> free = JsonPath.read(slots, "$");
        assertThat(free).noneMatch(slot -> slot.startsWith(TOMORROW + "T10:00"))
                .anyMatch(slot -> slot.startsWith(TOMORROW + "T10:30"));

        changeStatus(appointment, "CANCELLED").andExpect(status().isOk());

        book(doctor, second, tenAm).andExpect(status().isCreated());
    }

    @Test
    void patientCannotBeInTwoRoomsAtOnce() throws Exception {
        long cardiologist = createDoctor("Dr. Saidov", "120000.00");
        long dentist = createDoctor("Dr. Ergasheva", "90000.00");
        long patient = createPatient("Malika Usmonova");

        book(cardiologist, patient, TOMORROW + "T11:00").andExpect(status().isCreated());
        book(dentist, patient, TOMORROW + "T11:00").andExpect(status().isConflict());
    }

    @Test
    void startTimesOutsideTheScheduleAreRejected() throws Exception {
        long doctor = createDoctor("Dr. Nazarov", "100000.00");
        long patient = createPatient("Jasur Aliyev");

        book(doctor, patient, TOMORROW + "T10:10").andExpect(status().isUnprocessableEntity());
        book(doctor, patient, TOMORROW + "T07:00").andExpect(status().isUnprocessableEntity());
        book(doctor, patient, LocalDate.now(ZoneId.of("Asia/Tashkent")).minusDays(1) + "T10:00")
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void completedVisitRaisesAnInvoiceThatCanBePaidInParts() throws Exception {
        long doctor = createDoctor("Dr. Yusupova", "200000.00");
        long patient = createPatient("Dilnoza Karimova");
        long appointment = book(doctor, patient, TOMORROW + "T14:00").andExpect(status().isCreated()).id();

        changeStatus(appointment, "COMPLETED").andExpect(status().isUnprocessableEntity());
        changeStatus(appointment, "CHECKED_IN").andExpect(status().isOk());

        String completed = authorized(patch("/api/appointments/" + appointment + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\",\"diagnosis\":\"Seasonal allergy\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnosis").value("Seasonal allergy")).body();
        assertThat(completed).contains("COMPLETED");

        String outstanding = authorized(get("/api/invoices/outstanding")).andExpect(status().isOk()).body();
        List<Integer> invoiceIds = JsonPath.read(outstanding,
                "$[?(@.appointmentId == " + appointment + ")].id");
        assertThat(invoiceIds).hasSize(1);
        long invoice = invoiceIds.get(0);

        pay(invoice, "250000").andExpect(status().isUnprocessableEntity());
        pay(invoice, "50000").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PARTIALLY_PAID"));
        String paid = pay(invoice, "150000").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID")).body();
        Number balance = JsonPath.read(paid, "$.balance");
        assertThat(new BigDecimal(balance.toString())).isEqualByComparingTo("0");
    }

    @Test
    void doctorSeesOnlyOwnAppointmentsAndCannotManageStaff() throws Exception {
        long doctor = createDoctor("Dr. Hasanov", "110000.00");
        long other = createDoctor("Dr. Qodirova", "110000.00");
        long patientA = createPatient("Olim Sobirov");
        long patientB = createPatient("Nodira Azimova");
        book(doctor, patientA, TOMORROW + "T09:00").andExpect(status().isCreated());
        long foreign = book(other, patientB, TOMORROW + "T09:00").andExpect(status().isCreated()).id();

        authorized(post("/api/users").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"hasanov\",\"password\":\"doctor-pass-1\",\"role\":\"DOCTOR\",\"doctorId\":"
                        + doctor + "}"))
                .andExpect(status().isCreated());
        String doctorToken = login("hasanov", "doctor-pass-1");

        String list = mvc.perform(get("/api/appointments").param("date", TOMORROW.toString())
                        .header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        List<Integer> doctorIds = JsonPath.read(list, "$[*].doctorId");
        assertThat(doctorIds).isNotEmpty().allMatch(id -> id == doctor);

        mvc.perform(get("/api/appointments/" + foreign).header("Authorization", "Bearer " + doctorToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/doctors").header("Authorization", "Bearer " + doctorToken)
                        .contentType(MediaType.APPLICATION_JSON).content(doctorJson("Dr. Fake", "1.00")))
                .andExpect(status().isForbidden());
    }

    @Test
    void duplicatePhoneIsRejected() throws Exception {
        String phone = "+998" + PHONE.incrementAndGet();
        String body = "{\"fullName\":\"Sardor\",\"phone\":\"" + phone + "\"}";
        authorized(post("/api/patients").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        authorized(post("/api/patients").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    // ---- helpers ----

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private long createDoctor(String name, String fee) throws Exception {
        return authorized(post("/api/doctors").contentType(MediaType.APPLICATION_JSON).content(doctorJson(name, fee)))
                .andExpect(status().isCreated()).id();
    }

    /** Works every day 09:00-17:00 in 30-minute slots, so tests never depend on the weekday. */
    private static String doctorJson(String name, String fee) {
        StringBuilder schedule = new StringBuilder();
        String[] days = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"};
        for (int i = 0; i < days.length; i++) {
            if (i > 0) {
                schedule.append(',');
            }
            schedule.append("{\"dayOfWeek\":\"").append(days[i])
                    .append("\",\"start\":\"09:00\",\"end\":\"17:00\",\"slotMinutes\":30}");
        }
        return "{\"fullName\":\"" + name + "\",\"specialty\":\"Therapist\",\"room\":\"101\","
                + "\"consultationFee\":" + fee + ",\"schedule\":[" + schedule + "]}";
    }

    private long createPatient(String name) throws Exception {
        String body = "{\"fullName\":\"" + name + "\",\"phone\":\"+998" + PHONE.incrementAndGet() + "\"}";
        return authorized(post("/api/patients").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).id();
    }

    private Result book(long doctor, long patient, String startAt) throws Exception {
        return authorized(post("/api/appointments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"doctorId\":" + doctor + ",\"patientId\":" + patient + ",\"startAt\":\"" + startAt + "\"}"));
    }

    private Result changeStatus(long appointment, String status) throws Exception {
        return authorized(patch("/api/appointments/" + appointment + "/status")
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"));
    }

    private Result pay(long invoice, String amount) throws Exception {
        return authorized(post("/api/invoices/" + invoice + "/payments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":" + amount + "}"));
    }

    private Result authorized(MockHttpServletRequestBuilder request) throws Exception {
        return new Result(mvc.perform(request.header("Authorization", "Bearer " + adminToken)));
    }

    /** Small wrapper so tests can chain expectations and then read the id or body. */
    private record Result(ResultActions actions) {

        Result andExpect(org.springframework.test.web.servlet.ResultMatcher matcher) throws Exception {
            actions.andExpect(matcher);
            return this;
        }

        String body() throws Exception {
            return actions.andReturn().getResponse().getContentAsString();
        }

        long id() throws Exception {
            Number id = JsonPath.read(body(), "$.id");
            return id.longValue();
        }
    }
}
