package tz.tante.rent.manager.models.dtos.requests.Tenants;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * Partial update of a tenant profile. Null fields are left unchanged; an empty email clears it.
 * The phone number is intentionally not updatable here.
 */
public record UpdateTenantDTO(
  @Size(max = 255) String firstName,
  @Size(max = 255) String lastName,
  @Email(message = "Email must be valid") @Size(max = 255) String email
)
{
}
