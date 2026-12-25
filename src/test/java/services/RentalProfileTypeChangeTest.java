package services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.enums.RentalProfileType;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.UpdateRentalProfileTypeDTO;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.services.RentalProfileService;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RentalProfileTypeChangeTest
{
  @Mock private RentalProfileRepository rentalProfileRepository;
  @Mock private PaymentServiceClient paymentServiceClient;

  @Test
  void upgradesIndividualToBusiness()
  {
    RentalProfileService service = new RentalProfileService(rentalProfileRepository, paymentServiceClient);
    RentalProfile profile = profile(1L, null, RentalProfileType.INDIVIDUAL);
    when(rentalProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
    when(rentalProfileRepository.save(profile)).thenReturn(profile);

    service.changeRentalProfileType(1L, new UpdateRentalProfileTypeDTO(99L, RentalProfileType.BUSINESS));

    assertEquals(RentalProfileType.BUSINESS, profile.getType());
    assertEquals(99L, profile.getOrganizationId());
  }

  @Test
  void downgradesEnterpriseToBusiness()
  {
    RentalProfileService service = new RentalProfileService(rentalProfileRepository, paymentServiceClient);
    RentalProfile profile = profile(1L, 99L, RentalProfileType.ENTERPRISE);
    when(rentalProfileRepository.findById(1L)).thenReturn(Optional.of(profile));
    when(rentalProfileRepository.save(profile)).thenReturn(profile);

    service.changeRentalProfileType(1L, new UpdateRentalProfileTypeDTO(99L, RentalProfileType.BUSINESS));

    assertEquals(RentalProfileType.BUSINESS, profile.getType());
    assertEquals(99L, profile.getOrganizationId());
  }

  @Test
  void rejectsInvalidType()
  {
    RentalProfileService service = new RentalProfileService(rentalProfileRepository, paymentServiceClient);
    RentalProfile profile = profile(1L, null, RentalProfileType.INDIVIDUAL);
    when(rentalProfileRepository.findById(1L)).thenReturn(Optional.of(profile));

    assertThrows(TanteException.class,
      () -> service.changeRentalProfileType(1L, new UpdateRentalProfileTypeDTO(null, RentalProfileType.INVALID)));
  }

  @Test
  void downgradesOrganizationProfileToIndividual()
  {
    RentalProfileService service = new RentalProfileService(rentalProfileRepository, paymentServiceClient);
    RentalProfile profile = profile(1L, 99L, RentalProfileType.BUSINESS);
    when(rentalProfileRepository.findById(1L)).thenReturn(Optional.of(profile));

    when(rentalProfileRepository.save(profile)).thenReturn(profile);

    service.changeRentalProfileType(
      1L,
      new UpdateRentalProfileTypeDTO(null, RentalProfileType.INDIVIDUAL)
    );

    assertEquals(RentalProfileType.INDIVIDUAL, profile.getType());
    assertEquals(null, profile.getOrganizationId());
  }

  private RentalProfile profile(Long id, Long organizationId, RentalProfileType type)
  {
    RentalProfile profile = new RentalProfile();
    profile.setId(id);
    profile.setOrganizationId(organizationId);
    profile.setType(type);
    profile.setUserId(id);
    profile.setPhoneNumber("+2557000000" + id);
    return profile;
  }
}
