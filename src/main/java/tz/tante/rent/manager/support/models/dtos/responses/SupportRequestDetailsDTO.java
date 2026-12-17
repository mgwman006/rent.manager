package tz.tante.rent.manager.support.models.dtos.responses;

import java.time.LocalDateTime;
import tz.tante.rent.manager.support.models.enums.SupportRequestStatus;

public record SupportRequestDetailsDTO(
  Long id,
  String reference,
  String name,
  String email,
  String phoneNumber,
  String subject,
  String message,
  SupportRequestStatus status,
  LocalDateTime createdAt,
  Long assignedTo,
  Long closedBy
)
{
}
