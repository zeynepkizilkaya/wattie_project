package com.i2i.wattie.home.dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Appliance response enriched with live state from Ignite:
 * poweredOn (on/off toggle state) and currentWatts (live power reading).
 */
@Getter
@Setter
public class ApplianceStatusResponse {

    private Long id;
    private String name;
    private String type;
    private BigDecimal safeLimitWatts;

    /** Live on/off state stored in Ignite (set via PATCH /power). */
    private boolean poweredOn;

    /** Live power reading in watts from Ignite telemetry. */
    private BigDecimal currentWatts;
}
