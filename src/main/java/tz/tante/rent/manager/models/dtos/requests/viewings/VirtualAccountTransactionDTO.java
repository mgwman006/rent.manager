package tz.tante.rent.manager.models.dtos.requests.viewings;


import tz.tante.rent.manager.enums.Currency;
import tz.tante.rent.manager.enums.VirtualAccountEntryType;

import java.math.BigDecimal;

public record VirtualAccountTransactionDTO(
  BigDecimal amount,
  Currency currency,
  VirtualAccountEntryType type) 
{}
