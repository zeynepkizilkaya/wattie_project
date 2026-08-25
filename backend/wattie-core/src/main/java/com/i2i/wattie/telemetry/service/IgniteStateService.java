package com.i2i.wattie.telemetry.service;

import com.i2i.wattie.telemetry.model.HomeState;
import org.apache.ignite.client.ClientCache;
import org.apache.ignite.client.IgniteClient;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
public class IgniteStateService {

    private static final String CACHE_NAME = "homeStates";

    private final IgniteClient igniteClient;

    public IgniteStateService(IgniteClient igniteClient) {
        this.igniteClient = igniteClient;
    }

    private ClientCache<Long, HomeState> cache() {
        if (igniteClient == null) return null;
        try {
            return igniteClient.getOrCreateCache(CACHE_NAME);
        } catch (Exception e) {
            return null;
        }
    }

    public void initializeHomeState(Long homeId) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return;

        HomeState state = new HomeState(
                homeId,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                false
        );
        state.setAppliancePowerWatts(new HashMap<>());
        state.setAppliancePoweredOn(new HashMap<>());
        cache.put(homeId, state);
    }

    public HomeState getHomeState(Long homeId) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return null;
        return cache.get(homeId);
    }

    public void recordConsumption(
            Long homeId,
            BigDecimal deltaKwh,
            BigDecimal deltaCost
    ) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return;

        HomeState state = cache.get(homeId);
        if (state == null) {
            state = new HomeState(
                    homeId,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    false
            );
            state.setAppliancePowerWatts(new HashMap<>());
            state.setAppliancePoweredOn(new HashMap<>());
        }

        state.setTotalKwh(state.getTotalKwh().add(deltaKwh));
        state.setTotalCost(state.getTotalCost().add(deltaCost));

        if (state.getAppliancePowerWatts() == null) {
            state.setAppliancePowerWatts(new HashMap<>());
        }
        if (state.getAppliancePoweredOn() == null) {
            state.setAppliancePoweredOn(new HashMap<>());
        }

        cache.put(homeId, state);
    }

    public void updateAppliancePower(
            Long homeId,
            Long applianceId,
            BigDecimal watts
    ) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return;

        HomeState state = cache.get(homeId);
        if (state == null) {
            state = new HomeState(
                    homeId,
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    false
            );
        }

        if (state.getAppliancePowerWatts() == null) {
            state.setAppliancePowerWatts(new HashMap<>());
        }

        state.getAppliancePowerWatts().put(applianceId, watts);
        cache.put(homeId, state);
    }

    public Map<Long, BigDecimal> getAppliancePowerWatts(Long homeId) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return new HashMap<>();

        HomeState state = cache.get(homeId);
        if (state == null || state.getAppliancePowerWatts() == null) {
            return new HashMap<>();
        }
        return new HashMap<>(state.getAppliancePowerWatts());
    }

    public void setPenaltyActive(Long homeId, boolean active) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return;

        HomeState state = cache.get(homeId);
        if (state != null) {
            state.setPenaltyActive(active);
            cache.put(homeId, state);
        }
    }

    public void setAppliancePoweredOn(Long homeId, Long applianceId, boolean poweredOn) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return;

        HomeState state = cache.get(homeId);
        if (state == null) {
            state = new HomeState(homeId, BigDecimal.ZERO, BigDecimal.ZERO, false);
        }

        if (state.getAppliancePoweredOn() == null) {
            state.setAppliancePoweredOn(new HashMap<>());
        }

        state.getAppliancePoweredOn().put(applianceId, poweredOn);
        cache.put(homeId, state);
    }

    public boolean isAppliancePoweredOn(Long homeId, Long applianceId) {
        ClientCache<Long, HomeState> cache = cache();
        if (cache == null) return false;

        HomeState state = cache.get(homeId);
        if (state == null || state.getAppliancePoweredOn() == null) {
            return false;
        }
        return Boolean.TRUE.equals(state.getAppliancePoweredOn().get(applianceId));
    }
}