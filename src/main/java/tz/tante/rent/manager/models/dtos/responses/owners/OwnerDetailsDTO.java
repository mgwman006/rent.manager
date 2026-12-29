package tz.tante.rent.manager.models.dtos.responses.owners;

import tz.tante.rent.manager.models.entities.Owner;
import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.enums.RentalProfileSubType;

import java.math.BigDecimal;

public record OwnerDetailsDTO(
  long id,
  String name,
  String phoneNumber,
  String email,
  Long userAccountId,
  Long organizationId,
  BigDecimal viewingServiceFee,
  Long virtualAccountId,
  SubscriptionPackage subscriptionPackage,
  RentalProfileSubType type)
{
  public static OwnerDetailsDTO from(Owner owner)
  {
    return new OwnerDetailsDTO(owner.getId(), owner.getName(), owner.getPhoneNumber(), owner.getEmail(),
      owner.getUserAccountId(), owner.getOrganizationId(), owner.getViewingServiceFee(), owner.getVirtualAccountId(),
      owner.getSubscriptionPackage(), owner.getRentalProfileSubType());
  }
}
