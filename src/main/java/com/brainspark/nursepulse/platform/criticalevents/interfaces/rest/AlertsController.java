package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest;

import com.brainspark.nursepulse.platform.criticalevents.application.commandservices.AlertCommandService;
import com.brainspark.nursepulse.platform.criticalevents.application.queryservices.AlertQueryService;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.queries.GetAlertByIdQuery;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.queries.GetAlertsByPatientIdQuery;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.queries.GetAllAlertsQuery;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.resources.CloseAlertResource;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.resources.CreateAlertResource;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform.AlertResourceFromEntityAssembler;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform.AttendAlertCommandFromResourceAssembler;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform.CloseAlertCommandFromResourceAssembler;
import com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform.CreateAlertCommandFromResourceAssembler;
import com.brainspark.nursepulse.platform.iam.interfaces.acl.IamContextFacade;
import com.brainspark.nursepulse.platform.shared.interfaces.rest.resources.ErrorResource;
import com.brainspark.nursepulse.platform.shared.interfaces.rest.transform.ResponseEntityAssembler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping(value = "/api/v1/alerts", produces = APPLICATION_JSON_VALUE)
@Tag(name = "Alerts", description = "Critical event alert management endpoints")
public class AlertsController {

    private final AlertCommandService alertCommandService;
    private final AlertQueryService alertQueryService;
    private final IamContextFacade iamContextFacade;

    public AlertsController(
            AlertCommandService alertCommandService,
            AlertQueryService alertQueryService,
            IamContextFacade iamContextFacade
    ) {
        this.alertCommandService = alertCommandService;
        this.alertQueryService = alertQueryService;
        this.iamContextFacade = iamContextFacade;
    }

    @PostMapping(consumes = APPLICATION_JSON_VALUE)
    @Operation(summary = "Raise an alert",
            description = "triggeredBy is taken from the authenticated user, never from the payload.")
    public ResponseEntity<?> createAlert(
            @RequestBody @Valid CreateAlertResource resource,
            Authentication authentication
    ) {
        var actor = resolveAuthenticatedActor(authentication);
        if (actor.isEmpty()) return unauthenticatedActor();

        var command = CreateAlertCommandFromResourceAssembler.toCommandFromResource(resource, actor.get());
        var result = alertCommandService.handle(command);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                AlertResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.CREATED
        );
    }

    @GetMapping
    public ResponseEntity<?> getAllAlerts() {
        var query = new GetAllAlertsQuery();
        var result = alertQueryService.handle(query);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                alerts -> alerts.stream()
                        .map(AlertResourceFromEntityAssembler::toResourceFromEntity)
                        .toList(),
                HttpStatus.OK
        );
    }

    @GetMapping("/patients/{patientId}")
    public ResponseEntity<?> getAlertsByPatientId(@PathVariable Long patientId) {
        var query = new GetAlertsByPatientIdQuery(patientId);
        var result = alertQueryService.handle(query);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                alerts -> alerts.stream()
                        .map(AlertResourceFromEntityAssembler::toResourceFromEntity)
                        .toList(),
                HttpStatus.OK
        );
    }

    @GetMapping("/{alertId}")
    public ResponseEntity<?> getAlertById(@PathVariable Long alertId) {
        var query = new GetAlertByIdQuery(alertId);
        var result = alertQueryService.handle(query);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                AlertResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.OK
        );
    }

    /**
     * Marks an OPEN alert as ATTENDED. The request has no body: attendedBy is the
     * authenticated user and attendedAt is set by the server. Any body sent by an older
     * client is ignored, so the actor cannot be forged.
     */
    @PatchMapping("/{alertId}/attend")
    @PreAuthorize("hasAnyRole('NURSE', 'DOCTOR', 'ADMIN')")
    @Operation(summary = "Attend an alert",
            description = "OPEN -> ATTENDED. attendedBy/attendedAt come from the authenticated user and the server clock.")
    public ResponseEntity<?> attendAlert(
            @PathVariable Long alertId,
            Authentication authentication
    ) {
        var actor = resolveAuthenticatedActor(authentication);
        if (actor.isEmpty()) return unauthenticatedActor();

        var command = AttendAlertCommandFromResourceAssembler.toCommandFromResource(alertId, actor.get());
        var result = alertCommandService.handle(command);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                AlertResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.OK
        );
    }

    /**
     * Closes an alert (TB-US-07). Only doctors and administrators may close. closedBy is the
     * authenticated user and closedAt is set by the server; the payload only carries the
     * mandatory resolution notes.
     */
    @PatchMapping(value = "/{alertId}/close", consumes = APPLICATION_JSON_VALUE)
    @PreAuthorize("hasAnyRole('DOCTOR', 'ADMIN')")
    @Operation(summary = "Close an alert",
            description = "-> CLOSED with mandatory resolution notes. closedBy/closedAt come from the authenticated user and the server clock.")
    public ResponseEntity<?> closeAlert(
            @PathVariable Long alertId,
            @RequestBody @Valid CloseAlertResource resource,
            Authentication authentication
    ) {
        var actor = resolveAuthenticatedActor(authentication);
        if (actor.isEmpty()) return unauthenticatedActor();

        var command = CloseAlertCommandFromResourceAssembler.toCommandFromResource(alertId, resource, actor.get());
        var result = alertCommandService.handle(command);

        return ResponseEntityAssembler.toResponseEntityFromResult(
                result,
                AlertResourceFromEntityAssembler::toResourceFromEntity,
                HttpStatus.OK
        );
    }

    /**
     * Returns the username of the authenticated principal, but only when it maps to a
     * registered user in the IAM context. Never trusts names or ids sent by the client.
     */
    private Optional<String> resolveAuthenticatedActor(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) return Optional.empty();
        var username = authentication.getName();
        if (username == null || username.isBlank()) return Optional.empty();
        var userId = iamContextFacade.fetchUserIdByUsername(username);
        return userId != null && userId > 0 ? Optional.of(username) : Optional.empty();
    }

    private static ResponseEntity<ErrorResource> unauthenticatedActor() {
        return new ResponseEntity<>(
                new ErrorResource("UNAUTHENTICATED_ACTOR",
                        "The authenticated user could not be resolved.", null),
                HttpStatus.UNAUTHORIZED
        );
    }
}
