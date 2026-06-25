package com.crime_report.modules.reportCase.business.command;

import java.util.UUID;

public record RejectCaseRoutingRequestCommand(UUID routingRequestId, String reason) {
}
