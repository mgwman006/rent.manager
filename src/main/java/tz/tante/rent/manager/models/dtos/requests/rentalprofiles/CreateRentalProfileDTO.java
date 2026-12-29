package tz.tante.rent.manager.models.dtos.requests.rentalprofiles;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.enums.RentalProfileSubType;

import java.math.BigDecimal;

@Schema(description = "Data Transfer Object for creating a new rental profile.")
public record CreateRentalProfileDTO(

  @NotBlank(message = "Phone number is required")
  @Size(max = 255)
  String phoneNumber,

  @Size(max = 255)
  String email,

  @NotNull(message = "User ID is required")
  @Positive
  Long userId,

  @Positive
  Long organizationId,

  @DecimalMin("0.00")
  @Digits(integer = 10, fraction = 2)
  BigDecimal viewingServiceFee,

  @NotBlank(message = "Rental profile name is required")
  @Size(max = 255)
  String name,

  @NotNull(message = "Rental profile type is required")
  SubscriptionPackage type,

  @NotNull(message = "Rental profile subtype is required")
  RentalProfileSubType profileSubtype)
{
  public CreateRentalProfileDTO
  {
    viewingServiceFee = viewingServiceFee == null ? BigDecimal.ZERO : viewingServiceFee;
  }
}
