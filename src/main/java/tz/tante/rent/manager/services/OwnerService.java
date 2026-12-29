package tz.tante.rent.manager.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.models.dtos.requests.owners.CreateOwnerDTO;
import tz.tante.rent.manager.models.dtos.responses.owners.OwnerDetailsDTO;
import tz.tante.rent.manager.models.entities.Owner;
import tz.tante.rent.manager.repositories.RentalProfileRepository;

@Service
@RequiredArgsConstructor
public class OwnerService
{
  private final RentalProfileRepository rentalProfileRepository;

  public OwnerDetailsDTO create(CreateOwnerDTO request)
  {
    Owner owner = new Owner();
    owner.setName(request.name());
    owner.setEmail(request.email());
    owner.setPhoneNumber(request.phoneNumber());
    owner.setOrganizationId(request.organizationId());
    owner.setUserAccountId(request.userId());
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
}
