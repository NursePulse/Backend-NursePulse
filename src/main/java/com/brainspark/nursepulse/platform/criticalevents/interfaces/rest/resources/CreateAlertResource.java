package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.resources;

import com.brainspark.nursepulse.platform.criticalevents.domain.model.valueobjects.AlertSeverity;
import com.brainspark.nursepulse.platform.criticalevents.domain.model.valueobjects.AlertType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Payload to raise a new alert. The actor who raises it ({@code triggeredBy}) is taken from
 * the authenticated identity on the server; a {@code triggeredBy} sent by older clients is ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateAlertResource(
        @NotNull
        @Positive
        Long patientId,

        @NotNull
        AlertType type,

        @NotNull
        AlertSeverity severity,

        @NotBlank
        @Size(max = 255)
        String description
) {
}
