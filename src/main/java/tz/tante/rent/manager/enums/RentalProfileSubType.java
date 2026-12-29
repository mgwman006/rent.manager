package tz.tante.rent.manager.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum RentalProfileSubType
{
  AGENT,
  OWNER;

  @JsonCreator
  public static RentalProfileSubType fromString(String value)
  {
    return value == null ? null : valueOf(value);
  }
}
