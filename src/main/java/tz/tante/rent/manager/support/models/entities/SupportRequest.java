package tz.tante.rent.manager.support.models.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tz.tante.rent.manager.models.entities.BaseEntity;
import tz.tante.rent.manager.support.models.enums.SupportRequestStatus;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "support_requests")
public class SupportRequest extends BaseEntity
{
  @Column(nullable = false)
  private String name;

  @Column
  private String email;

  @Column(nullable = false)
  private String subject;

  @Column(nullable = false, length = 4000)
  private String message;

  @Column(nullable = false)
  private String phoneNumber;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private SupportRequestStatus status = SupportRequestStatus.OPEN;

  @Column(nullable = false, unique = true, length = 40)
  private String reference;

  @Column(name = "assigned_to")
  private Long assignedTo;

  @Column(name = "closed_by")
  private Long closedBy;
}
