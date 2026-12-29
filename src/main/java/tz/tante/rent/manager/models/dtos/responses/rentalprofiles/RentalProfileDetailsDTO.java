package tz.tante.rent.manager.models.dtos.responses.rentalprofiles;

import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.enums.RentalProfileSubType;
import tz.tante.rent.manager.models.dtos.responses.RentReceivingAccountDetailsDTO;

import java.math.BigDecimal;

public record RentalProfileDetailsDTO(
  long id,
  String name,
  String phoneNumber,
  String email,
  Long userId,
  Long organizationId,
  BigDecimal viewingServiceFee,
  Long virtualAccountId,
  SubscriptionPackage type,
  RentReceivingAccountDetailsDTO rentReceivingAccount,
  RentalProfileSubType profileSubtype)
{
}
