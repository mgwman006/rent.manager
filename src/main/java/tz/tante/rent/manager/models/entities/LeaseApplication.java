package tz.tante.rent.manager.models.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tz.tante.rent.manager.enums.LeaseApplicationStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
  name = "lease_applications",
  indexes = {
    @Index(name = "idx_lease_application_unit_status", columnList = "unitId,status"),
    @Index(name = "idx_lease_application_profile", columnList = "rentalProfileId")
  }
)
public class LeaseApplication extends BaseEntity
{
  @Column(nullable = false, unique = true, length = 60)
  private String reference;

  @Column(nullable = false)
  private Long rentalProfileId;

  @Column(nullable = false)
  private Long unitId;

  @Column(nullable = false)
  private Long requesterUserAccountId;

  @Column(nullable = false)
  private String requesterPhoneNumber;

  @Column(nullable = false)
  private String firstName;

  @Column(nullable = false)
  private String lastName;

  @Column(length = 64)
  private String idNumber;

  @Column(nullable = false)
  private BigDecimal monthlyRent;

  @Column(nullable = false)
  private BigDecimal commissionFee;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private LeaseApplicationStatus status = LeaseApplicationStatus.DRAFT;

  private LocalDateTime paymentExpiresAt;

  @Column(length = 500)
  private String paymentUrl;

  private LocalDateTime paidAt;

  @Column(length = 500)
  private String notes;
}
