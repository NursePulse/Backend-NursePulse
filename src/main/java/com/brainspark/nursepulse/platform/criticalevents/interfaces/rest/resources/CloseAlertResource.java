package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.resources;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload to close (resolve) an alert.
 * <p>
 * The person responsible for the closure is never read from this payload: it is taken
 * from the authenticated identity on the server. Unknown fields sent by older clients
 * (for example {@code closedBy}) are ignored so they cannot be used to forge the actor.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CloseAlertResource(
        @NotBlank
        @Size(max = 255)
        String resolutionNotes
) {
}
