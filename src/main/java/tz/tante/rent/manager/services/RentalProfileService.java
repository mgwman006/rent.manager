package tz.tante.rent.manager.services;

import feign.FeignException;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;


import tz.tante.rent.manager.enums.RentalProfileType;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.exceptions.PaymentServiceException;
import tz.tante.rent.manager.exceptions.ResourceExistException;
import tz.tante.rent.manager.exceptions.ResourceNotFoundException;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.CreateRentalProfileDTO;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.UpdateRentalProfileTypeDTO;
import tz.tante.rent.manager.models.dtos.requests.rentalprofiles.UpdateViewingServiceFeeDTO;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.responses.RentReceivingAccountDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileVirtualAccountDetailsDTO;
import tz.tante.rent.manager.models.entities.RentReceivingAccount;
import tz.tante.rent.manager.models.entities.RentalProfile;
import tz.tante.rent.manager.repositories.RentalProfileRepository;
import tz.tante.rent.manager.utilities.Utils;


@Service
@AllArgsConstructor
@Setter
@Getter
public class RentalProfileService
{
  private final RentalProfileRepository rentalProfileRepository;
  private final PaymentServiceClient paymentServiceClient;

  @Transactional
  public RentalProfileDetailsDTO createRentalProfile(CreateRentalProfileDTO createRentalProfileDTO)
  {
    try
    {
      validateNewRentalProfile(createRentalProfileDTO);

      RentalProfile rentalProfile = new RentalProfile();
      rentalProfile.setUserId(createRentalProfileDTO.userId());
      rentalProfile.setOrganizationId(createRentalProfileDTO.organizationId());
      rentalProfile.setPhoneNumber(Utils.normalizePhone(createRentalProfileDTO.phoneNumber()));
      rentalProfile.setEmail(createRentalProfileDTO.email());
      rentalProfile.setName(createRentalProfileDTO.name());
      rentalProfile.setType(createRentalProfileDTO.type());
      rentalProfile.setViewingServiceFee(createRentalProfileDTO.viewingServiceFee());
      rentalProfile  = rentalProfileRepository.save(rentalProfile);

      return getRentalProfileDetailsDTO(rentalProfile);
    }
    catch (Exception exception)
    {
      throw new TanteException(exception.getMessage());
    }
  }

  private void validateNewRentalProfile(CreateRentalProfileDTO createRentalProfileDTO)
  {
    if (createRentalProfileDTO.userId() == null && createRentalProfileDTO.organizationId() == null)
    {
      throw new ResourceNotFoundException("Either userId or organizationId must be provided.");
    }

    if (createRentalProfileDTO.organizationId() != null && createRentalProfileDTO.type() == RentalProfileType.INDIVIDUAL)
    {
      throw new ResourceExistException("Rental profile for organization cannot be of type INDIVIDUAL.");
    }

    Optional<RentalProfile> rentalProfileOptional = rentalProfileRepository.findByPhoneNumber(Utils.normalizePhone(createRentalProfileDTO.phoneNumber()));
    if (rentalProfileOptional.isPresent())
    {
      throw new ResourceExistException("Rental profile with phone number " + createRentalProfileDTO.phoneNumber() + " already exists.");
    }

    rentalProfileOptional = rentalProfileRepository.findByUserId(createRentalProfileDTO.userId());
    if (rentalProfileOptional.isPresent())
    {
      throw new ResourceExistException("Rental profile for user with ID " + createRentalProfileDTO.userId() + " already exists.");
    }

    if (createRentalProfileDTO.organizationId() != null)
    {
      rentalProfileOptional = rentalProfileRepository.findByOrganizationId(createRentalProfileDTO.organizationId());
      if (rentalProfileOptional.isPresent())
      {
        throw new ResourceExistException("Rental profile for organization with ID " + createRentalProfileDTO.organizationId() + " already exists.");
      }
    }
  }

  @Transactional
  public RentalProfileDetailsDTO changeRentalProfileType(Long rentalProfileId, UpdateRentalProfileTypeDTO request)
  {
    RentalProfile rentalProfile = rentalProfileRepository.findById(rentalProfileId)
      .orElseThrow(() -> new ResourceNotFoundException("Rental profile with ID " + rentalProfileId + " not found."));

    RentalProfileType targetType = request.rentalProfileType();
    if (targetType == null || targetType == RentalProfileType.INVALID)
    {
      throw new TanteException("Rental profile type cannot be INVALID.");
    }

    if (targetType == RentalProfileType.INDIVIDUAL)
    {
      if (request.organizationId() != null)
      {
        throw new TanteException("INDIVIDUAL rental profiles cannot be associated with an organization.");
      }
      rentalProfile.setOrganizationId(null);
    }
    else
    {
      Long targetOrganizationId = request.organizationId();

      if (targetOrganizationId == null)
      {
        throw new TanteException("BASIC, BUSINESS, and ENTERPRISE rental profiles require an organization ID.");
      }

      if (rentalProfile.getType() == request.rentalProfileType())
      {
        throw new TanteException("Rental profile is already of type " + targetType + ".");
      }

      rentalProfile.setOrganizationId(targetOrganizationId);
    }

    rentalProfile.setType(targetType);
    rentalProfile = rentalProfileRepository.save(rentalProfile);

    return getRentalProfileDetailsDTO(rentalProfile);
  }

  public RentalProfileDetailsDTO getRentalProfile(Long rentalProfileId)
  {
    RentalProfile rentalProfile = findRentalProfileById(rentalProfileId);
    return getRentalProfileDetailsDTO(rentalProfile);
  }

  @Transactional
  public RentalProfileDetailsDTO updateViewingServiceFee(Long rentalProfileId, UpdateViewingServiceFeeDTO request)
  {
    RentalProfile profile = findRentalProfileById(rentalProfileId);
    BigDecimal fee = request == null ? null : request.viewingServiceFee();
    if (fee == null || fee.signum() < 0 || fee.scale() > 2 || fee.precision() - fee.scale() > 10)
    {
      throw new TanteException("Viewing service fee must be nonnegative with at most 10 integer and 2 fractional digits.");
    }
    profile.setViewingServiceFee(fee);
    profile = rentalProfileRepository.save(profile);
    return getRentalProfileDetailsDTO(profile);
  }

  @Transactional
  public RentalProfileVirtualAccountDetailsDTO createVirtualAccount(Long rentalProfileId)
  {
    RentalProfile profile = findRentalProfileById(rentalProfileId);
    if (profile.getVirtualAccountId() != null)
    {
      throw new TanteException("Virtual account already exists for this rental profile.");
    }

    ApiResponse<RentalProfileVirtualAccountDetailsDTO> response;
    try
    {
      response = paymentServiceClient.createRentalProfileVirtualAccount(profile.getId());
    }
    catch (FeignException exception)
    {
      throw new PaymentServiceException("Tante Pay virtual account creation failed.", exception);
    }

    if (response == null || !response.isSuccess() || response.getStatusCode() < 200 || response.getStatusCode() >= 300)
    {
      throw new PaymentServiceException("Tante Pay returned an unsuccessful or invalid virtual account response.");
    }

    RentalProfileVirtualAccountDetailsDTO account = response.getData();

    profile.setVirtualAccountId(account.id());
    rentalProfileRepository.save(profile);

    return account;
  }

  private RentalProfile findRentalProfileById(Long rentalProfileId)
  {
    return rentalProfileRepository.findById(rentalProfileId)
      .orElseThrow(() -> new ResourceNotFoundException("Rental profile with ID " + rentalProfileId + " not found."));
  }

  public List<RentalProfileDetailsDTO> getAllRentalProfilesByUserIdOrOrganizationId(Long userId, Long organizationId)
  {
    List<RentalProfile> rentalProfiles = rentalProfileRepository.findByUserIdOrOrganizationId(userId, organizationId)
      .stream()
      .filter(profile -> (
          profile.getUserId() != null &&
          profile.getUserId().equals(userId)
      ) || (
          profile.getOrganizationId() != null &&
          profile.getOrganizationId().equals(organizationId) &&
          profile.getType() != RentalProfileType.INDIVIDUAL
      ))
      .toList();
    return rentalProfiles.stream()
      .map(RentalProfileService::getRentalProfileDetailsDTO)
      .toList();
  }

  private static RentalProfileDetailsDTO getRentalProfileDetailsDTO(RentalProfile rentalProfile)
  {
    RentReceivingAccount rentReceivingAccount = null;
    if (rentalProfile.getRentReceivingAccounts() != null)
    {
      rentReceivingAccount = rentalProfile.getRentReceivingAccounts()
        .stream()
        .filter(RentReceivingAccount::isDefault)
        .findFirst()
        .orElse(null);
    }

    return new RentalProfileDetailsDTO(
      rentalProfile.getId(),
      rentalProfile.getName(),
      rentalProfile.getPhoneNumber(),
      rentalProfile.getEmail(),
      rentalProfile.getUserId(),
      rentalProfile.getOrganizationId(),
      rentalProfile.getViewingServiceFee(),
      rentalProfile.getVirtualAccountId(),
      rentalProfile.getType(),
      rentReceivingAccount == null ? null : new RentReceivingAccountDetailsDTO(
        rentReceivingAccount.getId(),
        rentReceivingAccount.getAccountNumber(),
        rentReceivingAccount.getBankName(),
        rentReceivingAccount.getMobileMoneyNumber(),
        rentReceivingAccount.getMobileMoneyProvider(),
        rentReceivingAccount.getPaymentMethod(),
        rentReceivingAccount.isDefault())
    );
  }
}
