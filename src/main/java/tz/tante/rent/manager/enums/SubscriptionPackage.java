package tz.tante.rent.manager.enums;

public enum SubscriptionPackage
{
  INVALID("Invalid Rental Profile Type"),
  INDIVIDUAL("Individual Landlord/Agent with a single user and without a registered business"),
  BASIC("Growing rental operator with up to 3 organization users"),
  BUSINESS("Registered Agency Business with up to 10 organization users"),
  ENTERPRISE("Registered Agency at Enterprise level with unlimited organization users");


  private String description;

  SubscriptionPackage(String description)
  {
    this.description = description;
  }

  public String getDescription()
  {
    return description;
  }

  public static SubscriptionPackage fromString(String givenType)
  {
    SubscriptionPackage type = SubscriptionPackage.INVALID;
    for (SubscriptionPackage value : SubscriptionPackage.values())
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
