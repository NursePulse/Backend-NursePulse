package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest;

import com.brainspark.nursepulse.platform.auditlogs.domain.model.valueobjects.AuditActionType;
import com.brainspark.nursepulse.platform.auditlogs.domain.model.valueobjects.AuditedEntityType;
import com.brainspark.nursepulse.platform.auditlogs.infrastructure.persistence.jpa.repositories.AuditLogRepository;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.valueobjects.AlertStatus;
import com.brainspark.nursepulse.platform.criticalevents.domain.repositories.AlertRepository;
import com.brainspark.nursepulse.platform.iam.domain.model.aggregates.User;
import com.brainspark.nursepulse.platform.iam.domain.model.entities.Role;
import com.brainspark.nursepulse.platform.iam.domain.model.valueobjects.Roles;
import com.brainspark.nursepulse.platform.iam.domain.repositories.RoleRepository;
import com.brainspark.nursepulse.platform.iam.domain.repositories.UserRepository;
import com.brainspark.nursepulse.platform.iam.infrastructure.tokens.jwt.BearerTokenService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

/**
 * Integration tests for the alert attend/close endpoints (EC-07, TB-US-07, TB-US-08).
 * Real HTTP layer, Spring Security (JWT filter included), services and H2 database.
 * All data is synthetic.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AlertEndpointsIntegrationTest {

    private static final String NURSE = "nurse.synthetic";
    private static final String DOCTOR = "doctor.synthetic";
    private static final String ADMIN = "admin.synthetic";

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private AlertRepository alertRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private BearerTokenService tokenService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = webAppContextSetup(context).apply(springSecurity()).build();
        createUser(NURSE, "910000001", Roles.ROLE_NURSE);
        createUser(DOCTOR, "910000002", Roles.ROLE_DOCTOR);
        createUser(ADMIN, "910000003", Roles.ROLE_ADMIN);
    }

    private void createUser(String username, String phone, Roles roleName) {
        var role = roleRepository.findByName(roleName).orElseGet(() -> roleRepository.save(new Role(roleName)));
        userRepository.save(new User(username, "hash", "Synthetic", "User", username + "@example.test",
                phone, 30, List.of(role)));
    }

    private RequestPostProcessor nurse() { return user(NURSE).authorities(() -> "ROLE_NURSE"); }
    private RequestPostProcessor doctor() { return user(DOCTOR).authorities(() -> "ROLE_DOCTOR"); }
    private RequestPostProcessor admin() { return user(ADMIN).authorities(() -> "ROLE_ADMIN"); }

    private String bearer(String username) {
        return "Bearer " + tokenService.generateToken(username);
    }

    /** Creates an OPEN alert exactly like the web client does (no triggeredBy in the payload). */
    private long createOpenAlert() throws Exception {
        var response = mvc.perform(post("/api/v1/alerts").with(nurse())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":4242,"type":"CARDIAC","severity":"CRITICAL",
                                 "description":"Sintetico: FC 150 lpm"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.triggeredBy").value(NURSE))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private long createAttendedAlert() throws Exception {
        var id = createOpenAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend").with(nurse())).andExpect(status().isOk());
        return id;
    }

    private String closeBody(String notes) {
        return "{\"resolutionNotes\":\"" + notes + "\"}";
    }

    // 1, 2, 3, 4
    @Test
    @DisplayName("TC-07-01: a nurse attends an OPEN alert with a real JWT and no body; actor and time come from the server")
    void nurseAttendsOpenAlertWithJwtAndNoBody() throws Exception {
        var id = createOpenAlert();
        var before = LocalDateTime.now().minusSeconds(1);

        mvc.perform(patch("/api/v1/alerts/" + id + "/attend")
                        .header(HttpHeaders.AUTHORIZATION, bearer(NURSE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("ATTENDED"))
                .andExpect(jsonPath("$.attendedBy").value(NURSE))
                .andExpect(jsonPath("$.attendedAt", notNullValue()))
                .andExpect(jsonPath("$.closedBy", nullValue()))
                .andExpect(jsonPath("$.closedAt", nullValue()));

        var stored = alertRepository.findById(id).orElseThrow();
        assertEquals(AlertStatus.ATTENDED, stored.getStatus());
        assertEquals(NURSE, stored.getAttendedBy());
        assertNotNull(stored.getAttendedAt());
        assertFalse(stored.getAttendedAt().isBefore(before));
    }

    @Test
    @DisplayName("Attend accepts the legacy empty JSON body too")
    void attendAcceptsEmptyJsonBody() throws Exception {
        var id = createOpenAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend").with(nurse())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATTENDED"));
    }

    @Test
    @DisplayName("Attend does not close the alert and cannot be repeated")
    void attendTwiceIsRejected() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend").with(nurse()))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));
        assertEquals(AlertStatus.ATTENDED, alertRepository.findById(id).orElseThrow().getStatus());
    }

    // 5
    @Test
    @DisplayName("An unknown alert cannot be attended or closed (404)")
    void unknownAlertAnswers404() throws Exception {
        mvc.perform(patch("/api/v1/alerts/999999/attend").with(nurse()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
        mvc.perform(patch("/api/v1/alerts/999999/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Motivo")))
                .andExpect(status().isNotFound());
        assertEquals(0, auditLogRepository.count());
    }

    // 6
    @Test
    @DisplayName("Unauthenticated requests are rejected with 401 and change nothing")
    void unauthenticatedRequestsAnswer401() throws Exception {
        var id = createOpenAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/alerts/" + id + "/close")
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Motivo")))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-valid-token"))
                .andExpect(status().isUnauthorized());
        assertEquals(AlertStatus.OPEN, alertRepository.findById(id).orElseThrow().getStatus());
    }

    @Test
    @DisplayName("A token whose user is not registered cannot act on alerts")
    void tokenForUnknownUserIsRejected() throws Exception {
        var id = createOpenAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/attend")
                        .with(user("ghost.user").authorities(() -> "ROLE_NURSE")))
                .andExpect(status().isUnauthorized());
        assertEquals(AlertStatus.OPEN, alertRepository.findById(id).orElseThrow().getStatus());
    }

    // 7
    @Test
    @DisplayName("TC-07-03: a nurse cannot close alerts (403) and the alert stays as it was")
    void nurseCannotCloseAlerts() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close")
                        .header(HttpHeaders.AUTHORIZATION, bearer(NURSE))
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Intento sin permiso")))
                .andExpect(status().isForbidden());
        var stored = alertRepository.findById(id).orElseThrow();
        assertEquals(AlertStatus.ATTENDED, stored.getStatus());
        assertNull(stored.getClosedBy());
        assertNull(stored.getResolutionNotes());
    }

    // 8
    @Test
    @DisplayName("TC-07-02: a doctor closes an alert with a valid reason; closedBy/closedAt/notes are stored")
    void doctorClosesAlertWithValidReason() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close")
                        .header(HttpHeaders.AUTHORIZATION, bearer(DOCTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(closeBody("  Ritmo sinusal recuperado tras tratamiento  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedBy").value(DOCTOR))
                .andExpect(jsonPath("$.closedAt", notNullValue()))
                .andExpect(jsonPath("$.resolutionNotes").value("Ritmo sinusal recuperado tras tratamiento"))
                .andExpect(jsonPath("$.attendedBy").value(NURSE));

        var stored = alertRepository.findById(id).orElseThrow();
        assertEquals(AlertStatus.CLOSED, stored.getStatus());
        assertEquals(DOCTOR, stored.getClosedBy());
        assertNotNull(stored.getClosedAt());
    }

    // 9
    @Test
    @DisplayName("An administrator closes an alert with a valid reason")
    void adminClosesAlertWithValidReason() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Falsa alarma confirmada")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.closedBy").value(ADMIN));
    }

    // 10
    @Test
    @DisplayName("Empty, blank or missing reasons and reasons over 255 characters are rejected (400)")
    void invalidReasonsAreRejected() throws Exception {
        var id = createAttendedAlert();
        for (var body : List.of("{\"resolutionNotes\":\"\"}", "{\"resolutionNotes\":\"    \"}", "{}",
                closeBody("x".repeat(256)))) {
            mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("x".repeat(255))))
                .andExpect(status().isOk());
    }

    // 11
    @Test
    @DisplayName("The same alert cannot be closed twice; the first closure is preserved")
    void alertCannotBeClosedTwice() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Primera resolucion")))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Segunda resolucion")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE_VIOLATION"));

        var stored = alertRepository.findById(id).orElseThrow();
        assertEquals(DOCTOR, stored.getClosedBy());
        assertEquals("Primera resolucion", stored.getResolutionNotes());
        assertEquals(1, auditLogRepository.findAll().stream()
                .filter(log -> log.getEntityId().equals(String.valueOf(id)))
                .filter(log -> log.getActionType() == AuditActionType.UPDATE)
                .count());
    }

    // 12
    @Test
    @DisplayName("The actor cannot be forged through the payload (attendedBy/closedBy/triggeredBy are ignored)")
    void actorCannotBeForgedThroughThePayload() throws Exception {
        var created = mvc.perform(post("/api/v1/alerts").with(nurse())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"patientId":4242,"type":"FALL","severity":"HIGH",
                                 "description":"Sintetico: caida","triggeredBy":"forged.creator"}"""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.triggeredBy").value(NURSE))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        mvc.perform(patch("/api/v1/alerts/" + id + "/attend").with(nurse())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"attendedBy\":\"forged.nurse\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attendedBy").value(NURSE));

        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"closedBy\":\"forged.doctor\",\"resolutionNotes\":\"Paciente estable\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closedBy").value(DOCTOR));

        var stored = alertRepository.findById(id).orElseThrow();
        assertEquals(NURSE, stored.getTriggeredBy());
        assertEquals(NURSE, stored.getAttendedBy());
        assertEquals(DOCTOR, stored.getClosedBy());
        assertTrue(auditLogRepository.findAll().stream().noneMatch(log -> log.getPerformedBy().startsWith("forged")));
    }

    // 13 + TB-US-08
    @Test
    @DisplayName("TC-08-01/TC-08-02: data persists on re-read and the audit trail has one entry per action")
    void dataPersistsAndAuditTrailIsComplete() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Saturacion normalizada")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/alerts/" + id).with(nurse()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"))
                .andExpect(jsonPath("$.attendedBy").value(NURSE))
                .andExpect(jsonPath("$.attendedAt", notNullValue()))
                .andExpect(jsonPath("$.closedBy").value(DOCTOR))
                .andExpect(jsonPath("$.closedAt", notNullValue()))
                .andExpect(jsonPath("$.resolutionNotes").value("Saturacion normalizada"));
        mvc.perform(get("/api/v1/alerts").with(doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == %d)].status".formatted(id)).value("CLOSED"));

        mvc.perform(get("/api/v1/audit-logs/entities/ALERT/" + id).with(doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entityType").value("ALERT"))
                .andExpect(jsonPath("$.entityId").value(String.valueOf(id)))
                .andExpect(jsonPath("$.eventCount").value(2));

        var trail = auditLogRepository.findAll().stream()
                .filter(log -> log.getEntityType() == AuditedEntityType.ALERT)
                .filter(log -> log.getEntityId().equals(String.valueOf(id)))
                .toList();
        assertEquals(2, trail.size(), "exactly one audit entry for attend and one for close");

        var attend = trail.stream().filter(log -> log.getActionType() == AuditActionType.ALERT_ACKNOWLEDGED).findFirst().orElseThrow();
        assertEquals(NURSE, attend.getPerformedBy());
        assertEquals(4242L, attend.getPatientId());

        var close = trail.stream().filter(log -> log.getActionType() == AuditActionType.UPDATE).findFirst().orElseThrow();
        assertEquals(DOCTOR, close.getPerformedBy());
        assertNotNull(close.getPerformedAt());
        assertEquals(4242L, close.getPatientId());
        var metadata = close.getMetadata().getValue();
        assertTrue(metadata.contains("\"event\":\"ALERT_CLOSED\""), metadata);
        assertTrue(metadata.contains("\"resolutionNotes\":\"Saturacion normalizada\""), metadata);
        assertTrue(metadata.contains("\"closedBy\":\"" + DOCTOR + "\""), metadata);
        assertTrue(metadata.contains("\"actorUserId\""), metadata);
    }

    @Test
    @DisplayName("Doctors can read the closure audit entry through the API; nurses cannot")
    void auditReadPermissionsAreUnchanged() throws Exception {
        var id = createAttendedAlert();
        mvc.perform(patch("/api/v1/alerts/" + id + "/close").with(doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(closeBody("Motivo sintetico")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/audit-logs").param("entityType", "ALERT").param("entityId", String.valueOf(id))
                        .with(doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].metadata", containsString("Motivo sintetico")));
        mvc.perform(get("/api/v1/audit-logs").with(nurse())).andExpect(status().isForbidden());
    }
}
