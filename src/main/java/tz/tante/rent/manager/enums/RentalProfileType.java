package tz.tante.rent.manager.enums;

public enum RentalProfileType
{
  INVALID("Invalid Rental Profile Type"),
  INDIVIDUAL("Individual Landlord/Agent with a single user and without a registered business"),
  BASIC("Growing rental operator with up to 3 organization users"),
  BUSINESS("Registered Agency Business with up to 10 organization users"),
  ENTERPRISE("Registered Agency at Enterprise level with unlimited organization users");


  private String description;

  RentalProfileType(String description)
  {
    this.description = description;
  }

  public String getDescription()
  {
    return description;
  }

  public static RentalProfileType fromString(String givenType)
  {
    RentalProfileType type = RentalProfileType.INVALID;
    for (RentalProfileType value : RentalProfileType.values())
    {
      if (value.name().equalsIgnoreCase(givenType))
      {
        type = value;
        break;
      }
    }
    return type;
  }
}
