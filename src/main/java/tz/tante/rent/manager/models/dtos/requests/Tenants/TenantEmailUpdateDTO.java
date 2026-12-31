package tz.tante.rent.manager.models.dtos.requests.Tenants;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TenantEmailUpdateDTO(
  @Email(message = "Email must be valid")
  @Pattern(regexp = "(?s).*\\S.*", message = "Email must not be blank")
  @Size(max = 255) String email
)
{
  public TenantEmailUpdateDTO
  {
    if (email != null)
    {
      email = email.trim();
    }
  }
}
