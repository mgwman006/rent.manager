package tz.tante.rent.manager.models.dtos.requests.rentalprofiles;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import tz.tante.rent.manager.enums.RentalProfileType;

import java.math.BigDecimal;

@Schema(description = "Data Transfer Object for creating a new rental profile.")
public record CreateRentalProfileDTO(

  @NotNull(message = "Phone number is required")
  String phoneNumber,

  String email,

  Long userId,

  Long organizationId,

  @DecimalMin("0.00")
  @Digits(integer = 10, fraction = 2)
  BigDecimal viewingServiceFee,

  @NotBlank(message = "Rental profile name is required")
  String name,

  @NotNull(message = "Rental profile type is required")
  RentalProfileType type)
{
  public CreateRentalProfileDTO
  {
    viewingServiceFee = viewingServiceFee == null ? BigDecimal.ZERO : viewingServiceFee;
  }
}
