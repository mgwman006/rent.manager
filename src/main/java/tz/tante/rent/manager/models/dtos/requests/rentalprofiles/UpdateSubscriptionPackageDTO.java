package tz.tante.rent.manager.models.dtos.requests.rentalprofiles;

import jakarta.validation.constraints.NotNull;
import tz.tante.rent.manager.enums.SubscriptionPackage;


public record UpdateSubscriptionPackageDTO(
  Long organizationId,

  @NotNull(message = "Rental profile type is required")
  SubscriptionPackage subscriptionPackage)
{
}
