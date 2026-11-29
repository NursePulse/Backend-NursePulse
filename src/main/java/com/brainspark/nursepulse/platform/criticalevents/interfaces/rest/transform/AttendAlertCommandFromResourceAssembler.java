package com.brainspark.nursepulse.platform.criticalevents.interfaces.rest.transform;

import com.brainspark.nursepulse.platform.criticalevents.domain.model.commands.AttendAlertCommand;

public final class AttendAlertCommandFromResourceAssembler {

    private AttendAlertCommandFromResourceAssembler() {
    }

    public static AttendAlertCommand toCommandFromResource(Long alertId, String attendedBy) {
        return new AttendAlertCommand(
                alertId,
                attendedBy
        );
    }
}
