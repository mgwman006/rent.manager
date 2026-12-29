package tz.tante.rent.manager.services;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.enums.SubscriptionPackage;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.models.dtos.requests.owners.CreateOwnerDTO;
import tz.tante.rent.manager.models.dtos.responses.owners.OwnerDetailsDTO;
import tz.tante.rent.manager.models.entities.Owner;
import tz.tante.rent.manager.repositories.RentalProfileRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OwnerService
{
  private final RentalProfileRepository rentalProfileRepository;

  public OwnerDetailsDTO create(CreateOwnerDTO request)
  {
    if (rentalProfileRepository.findByUserAccountId(request.userAccountId()).isPresent())
    {
      throw new ResourceExistException("Rental profile for user with ID " + request.userAccountId() + " already exists.");
    }

    Owner owner = new Owner();
    owner.setName(request.name());
    owner.setEmail(request.email());
    owner.setPhoneNumber(request.phoneNumber());
    owner.setOrganizationId(request.organizationId());
    owner.setUserAccountId(request.userAccountId());
    owner.setSubscriptionPackage(request.subscriptionPackage());
    owner.setViewingServiceFee(request.viewingServiceFee());

    return OwnerDetailsDTO.from(rentalProfileRepository.save(owner));
  }

  public OwnerDetailsDTO get(Long id)
  {
    Owner owner = rentalProfileRepository.findById(id)
      .filter(Owner.class::isInstance)
      .map(Owner.class::cast)
      .orElseThrow(() -> new ResourceNotFoundException("Owner with ID " + id + " not found."));
    return OwnerDetailsDTO.from(owner);
  }

  @Transactional
  public List<OwnerDetailsDTO> getAllOwnersByUserAccountIdOrOrganizationId(Long userAccountId, Long organizationId)
  {
    List<Owner> agents = rentalProfileRepository.findByUserAccountIdOrOrganizationId(userAccountId, organizationId)
      .stream()
      .filter(profile -> profile instanceof Owner &&
        ((profile.getUserAccountId() != null &&
        profile.getUserAccountId().equals(userAccountId)) ||
        (profile.getOrganizationId() != null &&
          profile.getOrganizationId().equals(organizationId) &&
          profile.getSubscriptionPackage() != SubscriptionPackage.INDIVIDUAL))
      )
      .map(profile -> (Owner) profile)
      .toList();

    return agents.stream()
      .map(OwnerDetailsDTO::from)
      .toList();
  }
}
