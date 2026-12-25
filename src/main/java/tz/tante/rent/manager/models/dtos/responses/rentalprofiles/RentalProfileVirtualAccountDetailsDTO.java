package tz.tante.rent.manager.models.dtos.responses.rentalprofiles;

import java.math.BigDecimal;

public record RentalProfileVirtualAccountDetailsDTO(
  Long id,
  Long rentalProfileId,
  BigDecimal balance,
  String currency,
  Boolean active,
  String accountType
) {}
