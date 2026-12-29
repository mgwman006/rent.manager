package tz.tante.rent.manager.models.dtos.responses.agents;

import tz.tante.rent.manager.enums.RentalProfileSubType;
import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.models.entities.Agent;

import java.math.BigDecimal;

public record AgentDetailsDTO(
  long id,
  String name,
  String phoneNumber,
  String email,
  Long userAccountId,
  Long organizationId,
  BigDecimal viewingServiceFee,
  Long virtualAccountId,
  SubscriptionPackage subscriptionPackage,
  RentalProfileSubType type)
{
  public static AgentDetailsDTO from(Agent agent)
  {
    return new AgentDetailsDTO(
      agent.getId(),
      agent.getName(),
      agent.getPhoneNumber(),
      agent.getEmail(),
      agent.getUserAccountId(),
      agent.getOrganizationId(),
      agent.getViewingServiceFee(),
      agent.getVirtualAccountId(),
      agent.getSubscriptionPackage(),
      agent.getRentalProfileSubType());
  }
}
