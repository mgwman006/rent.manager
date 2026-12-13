package tz.tante.rent.manager.models.dtos.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;

public record LeaseApplicationCreateDTO(
  @NotNull(message = "Rental profile ID must not be null") Long rentalProfileId,
  @NotNull(message = "Unit ID must not be null") Long unitId,
  @NotNull(message = "Requester user account ID must not be null") Long requesterUserAccountId,
  @NotNull(message = "Requester phone number must not be null") String requesterPhoneNumber,
  @NotBlank(message = "First name must not be blank") String firstName,
  @NotBlank(message = "Last name must not be blank") String lastName,
  String idNumber,
  String notes
)
{
}
