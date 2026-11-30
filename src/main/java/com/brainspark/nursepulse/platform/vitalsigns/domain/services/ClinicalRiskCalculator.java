package com.brainspark.nursepulse.platform.vitalsigns.domain.services;

import com.brainspark.nursepulse.platform.vitalsigns.domain.model.valueobjects.RiskLevel;

import java.math.BigDecimal;

/**
 * Clinical risk of a vital-sign record (MOB-04). This is the single source of truth: the web
 * and mobile clients only display the value returned by the API.
 * <p>
 * The thresholds are the ones both clients used to apply locally (web
 * {@code vital-sign-assembler.ts}, mobile {@code vital_sign.dart}), evaluated from the most
 * to the least severe level.
 */
public final class ClinicalRiskCalculator {

    private static final BigDecimal TEMP_CRITICAL_HIGH = new BigDecimal("39.5");
    private static final BigDecimal TEMP_CRITICAL_LOW = new BigDecimal("35");
    private static final BigDecimal TEMP_HIGH = new BigDecimal("38");
    private static final BigDecimal TEMP_MEDIUM = new BigDecimal("37.5");

    private ClinicalRiskCalculator() {
    }

    public static RiskLevel calculate(
            Integer heartRate,
            Integer respiratoryRate,
            Integer systolic,
            Integer diastolic,
            Integer oxygenSaturation,
            BigDecimal temperature
    ) {
        if (heartRate == null || respiratoryRate == null || systolic == null
                || diastolic == null || oxygenSaturation == null || temperature == null) {
            return RiskLevel.UNASSESSED;
        }

        boolean critical = oxygenSaturation < 90
                || heartRate >= 130 || heartRate < 40
                || respiratoryRate >= 30 || respiratoryRate < 8
                || systolic >= 180 || systolic < 80
                || diastolic >= 120
                || temperature.compareTo(TEMP_CRITICAL_HIGH) >= 0
                || temperature.compareTo(TEMP_CRITICAL_LOW) < 0;
        if (critical) return RiskLevel.CRITICAL;

        boolean high = oxygenSaturation < 94
                || heartRate >= 110 || heartRate < 50
                || respiratoryRate >= 24
                || systolic >= 160 || systolic < 90
                || diastolic >= 100
                || temperature.compareTo(TEMP_HIGH) >= 0;
        if (high) return RiskLevel.HIGH;

        boolean medium = heartRate >= 100
                || respiratoryRate >= 20
                || systolic >= 140
                || diastolic >= 90
                || oxygenSaturation < 96
                || temperature.compareTo(TEMP_MEDIUM) >= 0;
        if (medium) return RiskLevel.MEDIUM;

        return RiskLevel.LOW;
    }
}
