package tz.tante.rent.manager.services;


import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.models.dtos.requests.agents.CreateAgentDTO;
import tz.tante.rent.manager.models.dtos.responses.agents.AgentDetailsDTO;
import tz.tante.rent.manager.models.entities.Agent;
import tz.tante.rent.manager.repositories.RentalProfileRepository;

import java.util.List;


@Service
@RequiredArgsConstructor
public class AgentService
{
  private final RentalProfileRepository rentalProfileRepository;

  public AgentDetailsDTO create(CreateAgentDTO request)
  {
    if (rentalProfileRepository.findByUserAccountId(request.userAccountId()).isPresent())
    {
      throw new ResourceExistException("Rental profile for user with ID " + request.userAccountId() + " already exists.");
    }

    Agent agent = new Agent();
    agent.setName(request.name());
    agent.setEmail(request.email());
    agent.setPhoneNumber(request.phoneNumber());
    agent.setOrganizationId(request.organizationId());
    agent.setUserAccountId(request.userAccountId());
    agent.setSubscriptionPackage(request.subscriptionPackage());
    agent.setViewingServiceFee(request.viewingServiceFee());

    agent = rentalProfileRepository.save(agent);

    return AgentDetailsDTO.from(agent);
  }

  public AgentDetailsDTO get(Long id)
  {
    Agent profile = rentalProfileRepository.findById(id)
      .filter(p -> p instanceof Agent)
      .map(p -> (Agent) p)
      .orElseThrow(() -> new ResourceNotFoundException("Agent with ID " + id + " not found."));
    return AgentDetailsDTO.from(profile);
  }

  @Transactional
  public List<AgentDetailsDTO> getAllAgentsByUserAccountIdOrOrganizationId(Long userAccountId, Long organizationId)
  {
    List<Agent> agents = rentalProfileRepository.findByUserAccountIdOrOrganizationId(userAccountId, organizationId)
      .stream()
      .filter(profile -> (profile instanceof Agent &&
                                      profile.getUserAccountId() != null &&
                                      profile.getUserAccountId().equals(userAccountId)) ||
                                      (profile.getOrganizationId() != null &&
                                        profile.getOrganizationId().equals(organizationId) &&
                                        profile.getSubscriptionPackage() != SubscriptionPackage.INDIVIDUAL)
      )
      .map(profile -> (Agent) profile)
      .toList();

    return agents.stream()
      .map(AgentDetailsDTO::from)
      .toList();
  }
}
