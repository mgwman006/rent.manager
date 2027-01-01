package tz.tante.rent.manager.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import tz.tante.rent.manager.configs.security.FeignOAuth2Config;
import tz.tante.rent.manager.models.dtos.ApiResponse;
import tz.tante.rent.manager.models.dtos.requests.viewings.CreateGenericPaymentIntentDTO;
import tz.tante.rent.manager.models.dtos.requests.viewings.VirtualAccountTransactionDTO;
import tz.tante.rent.manager.models.dtos.responses.viewings.PaymentIntentDetailsDTO;
import tz.tante.rent.manager.models.dtos.responses.rentalprofiles.RentalProfileVirtualAccountDetailsDTO;

@FeignClient(
  name = "tante-pay",
  url = "${tante.pay.base.url}",
  configuration = FeignOAuth2Config.class
)
public interface PaymentServiceClient {
  @PostMapping("/v1/payments/intents/{serviceReferenceNumber}/refund/tenant/{tenantId}")
  void requestRefund(@PathVariable("serviceReferenceNumber") String serviceReferenceNumber, @PathVariable("tenantId") Long tenantId, @RequestParam("reason") String reason);

  @PostMapping("/v1/payments/intents")
  ApiResponse<PaymentIntentDetailsDTO> generatePaymentIntent(@RequestBody CreateGenericPaymentIntentDTO dto);

  @PostMapping("/v1/virtual-accounts/rental-profile/{rentalProfileId}")
  ApiResponse<RentalProfileVirtualAccountDetailsDTO> createRentalProfileVirtualAccount(
    @PathVariable("rentalProfileId") Long rentalProfileId);

  @GetMapping("/v1/virtual-accounts/rental-profile/{rentalProfileId}")
  ApiResponse<RentalProfileVirtualAccountDetailsDTO> getRentalProfileVirtualAccount(
    @PathVariable("rentalProfileId") Long rentalProfileId);

  @PostMapping("/v1/virtual-accounts/{id}/credit/rental-profile/{rentalProfileId}")
  ApiResponse<RentalProfileVirtualAccountDetailsDTO> creditRentalProfileVirtualAccount(
    @PathVariable("id") Long id,
    @PathVariable("rentalProfileId") Long rentalProfileId,
    @RequestParam("reference") String reference,
    @RequestBody VirtualAccountTransactionDTO request);
}
