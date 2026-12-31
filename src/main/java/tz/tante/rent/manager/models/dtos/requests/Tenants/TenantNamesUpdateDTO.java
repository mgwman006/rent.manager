package tz.tante.rent.manager.models.dtos.requests.Tenants;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record TenantNamesUpdateDTO(
  @Pattern(regexp = "(?s).*\\S.*", message = "First name must not be blank")
  @Size(max = 255) String firstName,
  @Pattern(regexp = "(?s).*\\S.*", message = "Last name must not be blank")
  @Size(max = 255) String lastName
)
{
  public TenantNamesUpdateDTO
  {
    if (firstName != null)
    {
      firstName = firstName.trim();
    }
    if (lastName != null)
    {
      lastName = lastName.trim();
    }
  }
}
