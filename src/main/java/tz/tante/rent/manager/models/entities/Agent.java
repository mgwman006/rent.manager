package tz.tante.rent.manager.models.entities;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import tz.tante.rent.manager.enums.RentalProfileSubType;

@Entity
@DiscriminatorValue("AGENT")
public class Agent extends RentalProfile
{
  @Override
  public RentalProfileSubType getRentalProfileSubType()
  {
    return RentalProfileSubType.AGENT;
  }
}
