package com.brainspark.nursepulse.platform.vitalsigns.domain;

import com.brainspark.nursepulse.platform.vitalsigns.domain.model.aggregates.VitalSignRecord;
import com.brainspark.nursepulse.platform.vitalsigns.domain.model.valueobjects.BloodPressure;
import com.brainspark.nursepulse.platform.vitalsigns.domain.model.valueobjects.RiskLevel;
import com.brainspark.nursepulse.platform.vitalsigns.domain.services.ClinicalRiskCalculator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** MOB-04: server-side clinical risk with the same thresholds the clients used. Synthetic values. */
class ClinicalRiskCalculatorTest {

    @ParameterizedTest(name = "HR {0}, RR {1}, BP {2}/{3}, SpO2 {4}, T {5} -> {6}")
    @CsvSource({
            // normal
            "80, 16, 120, 80, 98, 36.7, LOW",
            // medium
            "100, 16, 120, 80, 98, 36.7, MEDIUM",
            "80, 20, 120, 80, 98, 36.7, MEDIUM",
            "80, 16, 140, 80, 98, 36.7, MEDIUM",
            "80, 16, 130, 90, 98, 36.7, MEDIUM",
            "80, 16, 120, 80, 95, 36.7, MEDIUM",
            "80, 16, 120, 80, 98, 37.5, MEDIUM",
            // high
            "110, 16, 120, 80, 98, 36.7, HIGH",
            "49, 16, 120, 80, 98, 36.7, HIGH",
            "80, 24, 120, 80, 98, 36.7, HIGH",
            "80, 16, 160, 80, 98, 36.7, HIGH",
            "80, 16, 89, 60, 98, 36.7, HIGH",
            "80, 16, 150, 100, 98, 36.7, HIGH",
            "80, 16, 120, 80, 93, 36.7, HIGH",
            "80, 16, 120, 80, 98, 38.0, HIGH",
            // critical
            "130, 16, 120, 80, 98, 36.7, CRITICAL",
            "39, 16, 120, 80, 98, 36.7, CRITICAL",
            "80, 30, 120, 80, 98, 36.7, CRITICAL",
            "80, 7, 120, 80, 98, 36.7, CRITICAL",
            "80, 16, 180, 80, 98, 36.7, CRITICAL",
            "80, 16, 79, 50, 98, 36.7, CRITICAL",
            "80, 16, 200, 120, 98, 36.7, CRITICAL",
            "80, 16, 120, 80, 89, 36.7, CRITICAL",
            "80, 16, 120, 80, 98, 39.5, CRITICAL",
            "80, 16, 120, 80, 98, 34.9, CRITICAL",
    })
    void classifiesByThresholds(int hr, int rr, int sys, int dia, int spo2, String temp, RiskLevel expected) {
        assertEquals(expected, ClinicalRiskCalculator.calculate(hr, rr, sys, dia, spo2, new BigDecimal(temp)));
    }

    @Test
    void missingValuesAreUnassessed() {
        assertEquals(RiskLevel.UNASSESSED,
                ClinicalRiskCalculator.calculate(80, 16, 120, 80, null, new BigDecimal("36.7")));
    }

    @Test
    void legacyRecordsStoredAsUnassessedExposeTheCalculatedRisk() {
        var legacy = VitalSignRecord.reconstitute(1L, 5L, 1L, 135, 16, new BloodPressure(120, 80), 98,
                new BigDecimal("36.7"), RiskLevel.UNASSESSED, LocalDateTime.now());

        assertEquals(RiskLevel.UNASSESSED, legacy.getRiskLevel());
        assertEquals(RiskLevel.CRITICAL, legacy.effectiveRiskLevel());
    }
}
