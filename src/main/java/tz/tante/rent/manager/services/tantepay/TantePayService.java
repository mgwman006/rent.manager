package tz.tante.rent.manager.services.tantepay;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tz.tante.rent.manager.clients.PaymentServiceClient;
import tz.tante.rent.manager.enums.TanteService;
import tz.tante.rent.manager.enums.ViewingPaymentStatus;
import tz.tante.rent.manager.exceptions.TanteException;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateGenericPaymentIntentDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.VirtualAccountTransactionDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileVirtualAccountDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.entities.Tenant;
import tz.tante.rent.manager.models.entities.ViewingBooking;
import tz.tante.rent.manager.repositories.TenantRepository;

@Slf4j
@Service
@AllArgsConstructor
public class TantePayService
{
  private final PaymentServiceClient paymentServiceClient;
  private final TenantRepository tenantRepository;

  public RentalProfileVirtualAccountDetailsDTO getRentalProfileVirtualAccount(Long rentalProfileId)
  {
    RentalProfileVirtualAccountDetailsDTO virtualAccount = null;
    ApiResponse<RentalProfileVirtualAccountDetailsDTO> response = paymentServiceClient.getRentalProfileVirtualAccount(rentalProfileId);
    if (response == null || !response.isSuccess() || response.getData() == null)
    {
      log.error("Failed to retrieve rental profile virtual account for rentalProfileId {}. Response: {}", rentalProfileId, response);
    }
    else
    {
      virtualAccount = response.getData();
    }
    return virtualAccount;
  }

  public RentalProfileVirtualAccountDetailsDTO creditRentalProfileVirtualAccount(Long virtualAccountId, Long rentalProfileId, String reference, VirtualAccountTransactionDTO creditDTO)
  {
    RentalProfileVirtualAccountDetailsDTO virtualAccount = null;
    ApiResponse<RentalProfileVirtualAccountDetailsDTO> response = paymentServiceClient.creditRentalProfileVirtualAccount(virtualAccountId, rentalProfileId, reference, creditDTO);
    if (response == null || !response.isSuccess() || response.getData() == null)
    {
      log.error("Failed to credit rental profile virtual account for rentalProfileId {}. Response: {}", rentalProfileId, response);
    }
    else
    {
      virtualAccount = response.getData();
    }
    return virtualAccount;
  }

  public void requestRefundIfPaid(ViewingBooking booking, Long tenantId, String reason)
  {
    if (booking.getPaymentStatus() == ViewingPaymentStatus.PAID)
    {
      try
      {
        paymentServiceClient.requestRefund(booking.getReference(), tenantId, reason);
      }
      catch (Exception exception)
      {
        log.error("Could not request refund for booking {}: {}", booking.getReference(), exception.getMessage());
      }
    }
  }

  public PaymentIntentDetailsDTO generatePaymentIntent(ViewingBooking booking, String callbackUrl, Long paymentIntentExpiryMinutes)
  {
    PaymentIntentDetailsDTO intent = null;
    try
    {
      ApiResponse<PaymentIntentDetailsDTO> response = paymentServiceClient.generatePaymentIntent(
        new CreateGenericPaymentIntentDTO(
          booking.getFee(),
          "TZS",
          TanteService.VIEWING_BOOKING,
          booking.getReference(),
          callbackUrl,
          paymentIntentExpiryMinutes
        )
      );
      intent = unwrapResponse(response);
    }
    catch (Exception ex)
    {
      log.warn("Unable to fetch tantepay payment URL for booking {}: {}", booking.getReference(), ex.getMessage());
    }
    return intent;
  }

  private <T> T unwrapResponse(ApiResponse<T> response)
  {
    if (response == null || !response.isSuccess() || response.getData() == null)
    {
      String message = response != null && response.getMessage() != null ? response.getMessage() : "Unable to process response.";
      throw new TanteException(message);
    }
    return response.getData();
  }
}


