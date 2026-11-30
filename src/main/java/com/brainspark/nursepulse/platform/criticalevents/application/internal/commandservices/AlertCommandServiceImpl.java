package com.brainspark.nursepulse.platform.criticalevents.application.internal.commandservices;

import com.brainspark.nursepulse.platform.auditlogs.domain.model.aggregates.AuditLog;
import com.brainspark.nursepulse.platform.auditlogs.domain.model.commands.CreateAuditLogCommand;
import com.brainspark.nursepulse.platform.auditlogs.domain.model.valueobjects.AuditActionType;
import com.brainspark.nursepulse.platform.auditlogs.domain.model.valueobjects.AuditedEntityType;
import com.brainspark.nursepulse.platform.auditlogs.domain.services.AuditLogCommandService;
import com.brainspark.nursepulse.platform.criticalevents.application.commandservices.AlertCommandService;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.aggregates.Alert;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.AttendAlertCommand;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.CloseAlertCommand;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.CreateAlertCommand;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.valueobjects.AlertSeverity;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.valueobjects.AlertStatus;
import com.brainspark.nursepulse.platform.criticalevents.domain.repositories.AlertRepository;
import com.brainspark.nursepulse.platform.iam.domain.model.aggregates.User;
import com.brainspark.nursepulse.platform.iam.domain.repositories.UserRepository;
import com.brainspark.nursepulse.platform.shared.application.notifications.SmsNotificationService;
import com.brainspark.nursepulse.platform.shared.application.result.ApplicationError;
import com.brainspark.nursepulse.platform.shared.application.result.Result;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
public class AlertCommandServiceImpl implements AlertCommandService {

    private static final ObjectMapper METADATA_MAPPER = new ObjectMapper();

    private final AlertRepository alertRepository;
    private final SmsNotificationService smsNotificationService;
    private final UserRepository userRepository;
    private final AuditLogCommandService auditLogCommandService;

    public AlertCommandServiceImpl(
            AlertRepository alertRepository,
            SmsNotificationService smsNotificationService,
            UserRepository userRepository,
            AuditLogCommandService auditLogCommandService
    ) {
        this.alertRepository = alertRepository;
        this.smsNotificationService = smsNotificationService;
        this.userRepository = userRepository;
        this.auditLogCommandService = auditLogCommandService;
    }

    @Override
    public Result<Alert, ApplicationError> handle(CreateAlertCommand command) {
        try {
            var alert = new Alert(command);
            var savedAlert = alertRepository.save(alert);

            if (savedAlert.getSeverity() == AlertSeverity.CRITICAL) {
                userRepository.findAll().stream()
                        .filter(u -> u.getRoles() != null && u.getRoles().stream().anyMatch(r -> "ROLE_DOCTOR".equals(r.getStringName())))
                        .filter(u -> u.getPhone() != null && !u.getPhone().isBlank())
                        .forEach(doctor -> smsNotificationService.sendCriticalAlertSms(
                                doctor.getPhone(),
                                "Alerta critica en paciente #" + savedAlert.getPatientId() + ": " + savedAlert.getDescription()
                        ));
            }

            return Result.success(savedAlert);
        } catch (RuntimeException exception) {
            return Result.failure(ApplicationError.businessRuleViolation(
                    "create alert",
                    exception.getMessage()
            ));
        }
    }

    /**
     * OPEN -> ATTENDED. The state change and its audit entry are written in the same
     * transaction: if the audit entry cannot be stored the alert is not updated either.
     */
    @Override
    @Transactional
    public Result<Alert, ApplicationError> handle(AttendAlertCommand command) {
        try {
            var alertOptional = alertRepository.findById(command.alertId());

            if (alertOptional.isEmpty()) {
                return Result.failure(ApplicationError.notFound(
                        "Alert",
                        "Alert with id %s was not found.".formatted(command.alertId())
                ));
            }

            var alert = alertOptional.get();
            var previousStatus = alert.getStatus();
            alert.attend(command);
            var updatedAlert = alertRepository.save(alert);

            var metadata = baseMetadata(updatedAlert, previousStatus);
            metadata.put("description", "Alerta #%s atendida por %s".formatted(updatedAlert.getId(), updatedAlert.getAttendedBy()));
            metadata.put("event", "ALERT_ATTENDED");
            metadata.put("attendedBy", updatedAlert.getAttendedBy());
            metadata.put("attendedAt", String.valueOf(updatedAlert.getAttendedAt()));
            recordAudit(updatedAlert, AuditActionType.ALERT_ACKNOWLEDGED, updatedAlert.getAttendedBy(), metadata);

            return Result.success(updatedAlert);
        } catch (RuntimeException exception) {
            markRollbackOnly();
            return Result.failure(ApplicationError.businessRuleViolation(
                    "attend alert",
                    exception.getMessage()
            ));
        }
    }

    /**
     * -> CLOSED with mandatory resolution notes (TB-US-07). Writes one authoritative audit
     * entry (TB-US-08) in the same transaction as the state change.
     * <p>
     * The audit action is {@link AuditActionType#UPDATE} with {@code event=ALERT_CLOSED} in the
     * metadata: the production MySQL column for action_type is a native ENUM generated by
     * Hibernate, and {@code ddl-auto=update} does not widen it, so a new enum constant would
     * fail to insert there without a manual migration.
     */
    @Override
    @Transactional
    public Result<Alert, ApplicationError> handle(CloseAlertCommand command) {
        try {
            var alertOptional = alertRepository.findById(command.alertId());

            if (alertOptional.isEmpty()) {
                return Result.failure(ApplicationError.notFound(
                        "Alert",
                        "Alert with id %s was not found.".formatted(command.alertId())
                ));
            }

            var alert = alertOptional.get();
            var previousStatus = alert.getStatus();
            alert.close(command);
            var updatedAlert = alertRepository.save(alert);

            var metadata = baseMetadata(updatedAlert, previousStatus);
            metadata.put("description", "Alerta #%s cerrada por %s. Motivo: %s".formatted(
                    updatedAlert.getId(), updatedAlert.getClosedBy(), updatedAlert.getResolutionNotes()));
            metadata.put("event", "ALERT_CLOSED");
            metadata.put("closedBy", updatedAlert.getClosedBy());
            metadata.put("closedAt", String.valueOf(updatedAlert.getClosedAt()));
            metadata.put("resolutionNotes", updatedAlert.getResolutionNotes());
            recordAudit(updatedAlert, AuditActionType.UPDATE, updatedAlert.getClosedBy(), metadata);

            return Result.success(updatedAlert);
        } catch (RuntimeException exception) {
            markRollbackOnly();
            return Result.failure(ApplicationError.businessRuleViolation(
                    "close alert",
                    exception.getMessage()
            ));
        }
    }

    private Map<String, Object> baseMetadata(Alert alert, AlertStatus previousStatus) {
        var metadata = new LinkedHashMap<String, Object>();
        metadata.put("source", "backend");
        metadata.put("alertId", alert.getId());
        metadata.put("patientId", alert.getPatientId());
        metadata.put("severity", String.valueOf(alert.getSeverity()));
        metadata.put("previousStatus", String.valueOf(previousStatus));
        metadata.put("newStatus", String.valueOf(alert.getStatus()));
        return metadata;
    }

    private void recordAudit(Alert alert, AuditActionType actionType, String actor, Map<String, Object> metadata) {
        // Internal user id resolved from the IAM repository using the authenticated username.
        userRepository.findByUsername(actor).map(User::getId)
                .ifPresent(userId -> metadata.put("actorUserId", userId));

        var command = new CreateAuditLogCommand(
                alert.getPatientId(),
                AuditedEntityType.ALERT,
                String.valueOf(alert.getId()),
                actionType,
                actor,
                null,
                toJson(metadata)
        );

        if (auditLogCommandService.handle(command) instanceof Result.Failure<AuditLog, ApplicationError> failure) {
            throw new IllegalStateException("Audit entry could not be stored: " + failure.error().details());
        }
    }

    private static String toJson(Map<String, Object> metadata) {
        try {
            return METADATA_MAPPER.writeValueAsString(metadata);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Audit metadata could not be serialized", exception);
        }
    }

    /** Rolls back the surrounding transaction (no-op when called outside of one, e.g. unit tests). */
    private static void markRollbackOnly() {
        try {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } catch (NoTransactionException ignored) {
            // not running inside a Spring-managed transaction
        }
    }
}
