package services;

import org.junit.jupiter.api.Test;
import tz.tante.rent.manager.services.LeaseApplicationService;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LeaseApplicationServiceTest
{
  @Test
  void chargesOneMonthBelowThreshold()
  {
    assertEquals(
      new BigDecimal("499999"),
      LeaseApplicationService.calculateCommission(new BigDecimal("499999"))
    );
  }

  @Test
  void chargesHalfMonthAtThreshold()
  {
    assertEquals(
      new BigDecimal("250000.0"),
      LeaseApplicationService.calculateCommission(new BigDecimal("500000"))
    );
  }

  @Test
  void chargesHalfMonthAboveThreshold()
  {
    assertEquals(
      new BigDecimal("400000.0"),
      LeaseApplicationService.calculateCommission(new BigDecimal("800000"))
    );
  }
}
