package com.i2i.wattie.telemetry.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class HomeState implements Serializable {

    private Long homeId;

    private BigDecimal totalKwh;

    private BigDecimal totalCost;

    private boolean penaltyActive;

    // applianceId -> current power in watts
    private Map<Long, BigDecimal> appliancePowerWatts = new HashMap<>();

    // applianceId -> powered on/off state
    private Map<Long, Boolean> appliancePoweredOn = new HashMap<>();

    public HomeState(
            Long homeId,
            BigDecimal totalKwh,
            BigDecimal totalCost,
            boolean penaltyActive
    ) {
        this.homeId = homeId;
        this.totalKwh = totalKwh;
        this.totalCost = totalCost;
        this.penaltyActive = penaltyActive;
        this.appliancePowerWatts = new HashMap<>();
        this.appliancePoweredOn = new HashMap<>();
    }
}