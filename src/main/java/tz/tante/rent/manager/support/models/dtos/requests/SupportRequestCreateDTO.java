package tz.tante.rent.manager.support.models.dtos.requests;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SupportRequestCreateDTO(
  @NotBlank String name,
  @Email String email,
  @NotBlank String phoneNumber,
  @NotBlank String subject,
  @NotBlank String message
)
{
}
