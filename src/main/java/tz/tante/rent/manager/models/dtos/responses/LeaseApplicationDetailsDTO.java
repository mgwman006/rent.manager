package tz.tante.rent.manager.models.dtos.responses;

import tz.tante.rent.manager.enums.LeaseApplicationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LeaseApplicationDetailsDTO(
  Long id,
  String reference,
  Long rentalProfileId,
  Long unitId,
  Long requesterUserAccountId,
  String requesterPhoneNumber,
  String firstName,
  String lastName,
  String idNumber,
  BigDecimal monthlyRent,
  BigDecimal commissionFee,
  LeaseApplicationStatus status,
  LocalDateTime paymentExpiresAt,
  String paymentUrl,
  LocalDateTime paidAt,
  String notes,
  LocalDateTime createdAt
)
{
}
