package tz.tante.rent.manager.models.entities;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import tz.tante.rent.manager.enums.RentalProfileType;

@Entity
@DiscriminatorValue("AGENT")
public class Agent extends RentalProfile
{
  @Override
  public RentalProfileType getRentalProfileType()
  {
    return RentalProfileType.AGENT;
  }
}
