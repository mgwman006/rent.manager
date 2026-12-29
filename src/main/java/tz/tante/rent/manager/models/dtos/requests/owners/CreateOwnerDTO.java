package tz.tante.rent.manager.models.dtos.requests.owners;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tz.tante.rent.manager.enums.SubscriptionPackage;

import java.math.BigDecimal;

public record CreateOwnerDTO(
  @NotBlank(message = "Phone number is required") @Size(max = 255) String phoneNumber,
  @Size(max = 255) String email,
  @NotNull(message = "User account ID is required") @Positive Long userAccountId,
  @Positive Long organizationId,
  @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal viewingServiceFee,
  @NotBlank(message = "Rental profile name is required") @Size(max = 255) String name,
  @NotNull(message = "Subscription package is required") SubscriptionPackage subscriptionPackage)
{
}
