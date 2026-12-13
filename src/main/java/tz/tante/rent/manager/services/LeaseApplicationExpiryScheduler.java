package tz.tante.rent.manager.services;

import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@AllArgsConstructor
public class LeaseApplicationExpiryScheduler
{
  private static final Logger LOGGER = LoggerFactory.getLogger(LeaseApplicationExpiryScheduler.class);

  private final LeaseApplicationService leaseApplicationService;

  @Scheduled(fixedDelayString = "${lease.application.expiry-scan-ms:60000}")
  public void expireApplications()
  {
    int expired = leaseApplicationService.expireUnpaidApplications();
    if (expired > 0)
    {
      LOGGER.info("Expired {} unpaid lease applications.", expired);
    }
  }
}
