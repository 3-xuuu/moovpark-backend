package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;

/** One durable delivery marker per tenant, credit period and warning threshold. */
@Entity
@Table(name = "ai_credit_alert_deliveries", uniqueConstraints = @UniqueConstraint(
        name = "uk_ai_credit_alert_period_threshold",
        columnNames = {"root_partner_id", "period_start", "threshold_percent"}))
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class AiCreditAlertDelivery extends BaseEntity {

    @Column(name = "root_partner_id", nullable = false)
    private Integer rootPartnerId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "threshold_percent", nullable = false)
    private Integer thresholdPercent;
}
