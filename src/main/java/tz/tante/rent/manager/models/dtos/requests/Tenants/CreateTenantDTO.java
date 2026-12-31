package tz.tante.rent.manager.models.dtos.requests.Tenants;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateTenantDTO(
  @NotNull(message = "User account ID is required") @Positive Long userAccountId,
  @NotBlank(message = "First name is required") @Size(max = 255) String firstName,
  @NotBlank(message = "Last name is required") @Size(max = 255) String lastName,
  @NotBlank(message = "Phone number is required") @Size(max = 255) String phoneNumber,
  @Email(message = "Email must be valid") @Size(max = 255) String email
)
{
}
