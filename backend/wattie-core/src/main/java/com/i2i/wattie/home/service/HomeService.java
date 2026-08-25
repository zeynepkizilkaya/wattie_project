package com.i2i.wattie.home.service;

import com.i2i.wattie.ai.service.AiNotificationService;
import com.i2i.wattie.home.dto.ApplianceRequest;
import com.i2i.wattie.home.dto.ApplianceStatusResponse;
import com.i2i.wattie.home.dto.ConsumptionTrendResponse;
import com.i2i.wattie.home.dto.HomeRegistrationRequest;
import com.i2i.wattie.home.dto.HomeResponse;
import com.i2i.wattie.home.dto.HomeStatusResponse;
import com.i2i.wattie.home.entity.Appliance;
import com.i2i.wattie.home.entity.ConsumptionSnapshot;
import com.i2i.wattie.home.entity.EventLog;
import com.i2i.wattie.home.entity.Home;
import com.i2i.wattie.home.repository.ApplianceRepository;
import com.i2i.wattie.home.repository.ConsumptionSnapshotRepository;
import com.i2i.wattie.home.repository.EventLogRepository;
import com.i2i.wattie.home.repository.HomeRepository;
import com.i2i.wattie.telemetry.dto.HomeRegisteredEvent;
import com.i2i.wattie.telemetry.model.HomeState;
import com.i2i.wattie.telemetry.service.IgniteStateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.i2i.wattie.common.config.KafkaTopicConfig.REGISTRATION_TOPIC;

@Slf4j
@Service
@RequiredArgsConstructor
public class HomeService {

    private final HomeRepository homeRepository;
    private final AiNotificationService aiNotificationService;
    private final ApplianceRepository applianceRepository;
    private final ConsumptionSnapshotRepository consumptionSnapshotRepository;
    private final EventLogRepository eventLogRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final IgniteStateService igniteStateService;

    public Map<Long, BigDecimal> getAppliancePower(Long homeId) {
        return igniteStateService.getAppliancePowerWatts(homeId);
    }

    @Transactional
    public HomeResponse registerHome(HomeRegistrationRequest request) {
        Home home = new Home();
        home.setName(request.getName());
        home.setAddress(request.getAddress());
        home.setContactEmail(request.getContactEmail());
        home.setPowerQuotaKwh(request.getPowerQuotaKwh());
        home.setFinancialQuota(request.getFinancialQuota());
        home.setNormalTariffRate(request.getNormalTariffRate());
        home.setPenaltyTariffRate(request.getPenaltyTariffRate());

        Home savedHome = homeRepository.save(home);

        List<Appliance> savedAppliances = request.getAppliances().stream()
                .map(applianceRequest -> {
                    Appliance appliance = new Appliance();
                    appliance.setHome(savedHome);
                    appliance.setName(applianceRequest.getName());
                    appliance.setType(applianceRequest.getType());
                    appliance.setSafeLimitWatts(applianceRequest.getSafeLimitWatts());
                    appliance.setPoweredOn(true);
                    return applianceRepository.save(appliance);
                })
                .toList();

        publishRegistrationEvent(savedHome, savedAppliances);
        igniteStateService.initializeHomeState(savedHome.getId());

        HomeResponse response = new HomeResponse();
        response.setId(savedHome.getId());
        response.setName(savedHome.getName());
        response.setMessage("Home registered successfully");
        return response;
    }

    public HomeStatusResponse getHomeStatus(Long homeId) {
        HomeState state = igniteStateService.getHomeState(homeId);
        if (state == null) {
            throw new IllegalArgumentException("No live state found for home id: " + homeId);
        }
        return new HomeStatusResponse(state.getHomeId(), state.getTotalKwh(), state.getTotalCost(), state.isPenaltyActive());
    }

    public void republishAllHomes() {
        List<Home> homes = homeRepository.findAll();
        log.info("Re-publishing registration events for {} existing home(s) to bootstrap sensor registry.", homes.size());

        for (Home home : homes) {
            List<Appliance> appliances = getHomeAppliances(home.getId());
            publishRegistrationEvent(home, appliances);
            log.info("Re-published registration event for home id={} name='{}' with {} appliance(s).",
                    home.getId(), home.getName(), appliances.size());
        }

        log.info("Sensor registry bootstrap re-publish completed.");
    }

    private void publishRegistrationEvent(Home home, List<Appliance> appliances) {
        List<HomeRegisteredEvent.ApplianceInfo> applianceInfos = appliances.stream()
                .map(a -> new HomeRegisteredEvent.ApplianceInfo(
                        a.getId(), a.getName(), a.getType(), a.getSafeLimitWatts()))
                .collect(Collectors.toList());

        HomeRegisteredEvent event = new HomeRegisteredEvent(home.getId(), home.getName(), applianceInfos);
        kafkaTemplate.send(REGISTRATION_TOPIC, home.getId().toString(), event);
    }

    public List<Home> getAllHomes() {
        return homeRepository.findAll();
    }

    @Transactional
    public List<Appliance> getHomeAppliances(Long homeId) {
        Home home = homeRepository.findById(homeId)
                .orElseThrow(() -> new IllegalArgumentException("Home not found with id: " + homeId));

        List<Appliance> existing = new ArrayList<>(applianceRepository.findByHomeId(homeId));

        // 1. Remove Çamaşır Makinesi / Washing Machine if present
        List<Appliance> toDelete = existing.stream()
                .filter(a -> {
                    String nameOrType = (a.getName() + " " + a.getType()).toLowerCase();
                    return nameOrType.contains("washing") || nameOrType.contains("çamaşır") || nameOrType.contains("camasir");
                })
                .collect(Collectors.toList());

        if (!toDelete.isEmpty()) {
            applianceRepository.deleteAll(toDelete);
            existing.removeAll(toDelete);
        }

        // 2. Ensure each of the 5 canonical devices exists
        record CanonicalSpec(String name, String type, BigDecimal safeLimit) {}
        CanonicalSpec[] specs = new CanonicalSpec[]{
                new CanonicalSpec("Televizyon", "TV", new BigDecimal("200.00")),
                new CanonicalSpec("Buzdolabı", "Refrigerator", new BigDecimal("300.00")),
                new CanonicalSpec("Computer", "Computer", new BigDecimal("500.00")),
                new CanonicalSpec("Oven", "Oven", new BigDecimal("2000.00")),
                new CanonicalSpec("Lights", "Lights", new BigDecimal("100.00"))
        };

        boolean addedAny = false;
        for (CanonicalSpec spec : specs) {
            boolean exists = existing.stream().anyMatch(a -> {
                String nameOrType = (a.getName() + " " + (a.getType() != null ? a.getType() : "")).toLowerCase();
                if (spec.type.equalsIgnoreCase("TV")) return nameOrType.contains("tv") || nameOrType.contains("televizyon");
                if (spec.type.equalsIgnoreCase("Refrigerator")) return nameOrType.contains("refrigerator") || nameOrType.contains("fridge") || nameOrType.contains("buzdolabı") || nameOrType.contains("buzdolabi");
                if (spec.type.equalsIgnoreCase("Computer")) return nameOrType.contains("computer") || nameOrType.contains("pc") || nameOrType.contains("bilgisayar");
                if (spec.type.equalsIgnoreCase("Oven")) return nameOrType.contains("oven") || nameOrType.contains("fırın") || nameOrType.contains("firin");
                if (spec.type.equalsIgnoreCase("Lights")) return nameOrType.contains("light") || nameOrType.contains("ışık") || nameOrType.contains("isik");
                return false;
            });

            if (!exists) {
                Appliance app = new Appliance();
                app.setHome(home);
                app.setName(spec.name);
                app.setType(spec.type);
                app.setSafeLimitWatts(spec.safeLimit);
                app.setPoweredOn(true);
                existing.add(applianceRepository.save(app));
                addedAny = true;
            }
        }

        if (addedAny || !toDelete.isEmpty()) {
            publishRegistrationEvent(home, existing);
        }

        return existing;
    }

    @Transactional
    public List<ApplianceStatusResponse> getHomeAppliancesWithStatus(Long homeId) {
        List<Appliance> appliances = getHomeAppliances(homeId);
        Map<Long, BigDecimal> powerMap = igniteStateService.getAppliancePowerWatts(homeId);

        return appliances.stream().map(appliance -> {
            ApplianceStatusResponse dto = new ApplianceStatusResponse();
            dto.setId(appliance.getId());
            dto.setName(appliance.getName());
            dto.setType(appliance.getType());
            dto.setSafeLimitWatts(appliance.getSafeLimitWatts());
            dto.setPoweredOn(Boolean.TRUE.equals(appliance.getPoweredOn()));
            dto.setCurrentWatts(powerMap.getOrDefault(appliance.getId(), BigDecimal.ZERO));
            return dto;
        }).collect(Collectors.toList());
    }

    @Transactional
    public ApplianceRequest addApplianceToHome(Long homeId, ApplianceRequest request) {
        Home home = homeRepository.findById(homeId)
                .orElseThrow(() -> new IllegalArgumentException("Home not found with id: " + homeId));

        Appliance appliance = new Appliance();
        appliance.setHome(home);
        appliance.setName(request.getName());
        appliance.setType(request.getType());
        appliance.setSafeLimitWatts(request.getSafeLimitWatts());
        appliance.setPoweredOn(true);

        Appliance savedAppliance = applianceRepository.save(appliance);
        publishRegistrationEvent(home, List.of(savedAppliance));
        return request;
    }

    @Transactional
    public ApplianceStatusResponse setAppliancePower(Long homeId, Long applianceId, boolean poweredOn) {
        Appliance appliance = applianceRepository.findById(applianceId)
                .orElseThrow(() -> new IllegalArgumentException("Appliance not found with id: " + applianceId));

        if (appliance.getHome() == null || !homeId.equals(appliance.getHome().getId())) {
            throw new IllegalArgumentException("Appliance does not belong to home id: " + homeId);
        }

        appliance.setPoweredOn(poweredOn);
        Appliance saved = applianceRepository.save(appliance);

        igniteStateService.setAppliancePoweredOn(homeId, applianceId, poweredOn);

        Map<Long, BigDecimal> powerMap = igniteStateService.getAppliancePowerWatts(homeId);

        ApplianceStatusResponse dto = new ApplianceStatusResponse();
        dto.setId(saved.getId());
        dto.setName(saved.getName());
        dto.setType(saved.getType());
        dto.setSafeLimitWatts(saved.getSafeLimitWatts());
        dto.setPoweredOn(poweredOn);
        dto.setCurrentWatts(powerMap.getOrDefault(saved.getId(), BigDecimal.ZERO));
        return dto;
    }

    public List<EventLog> getHomeEvents(Long homeId) {
        return eventLogRepository.findByHomeIdOrderByCreatedAtDesc(homeId);
    }

    public List<ConsumptionTrendResponse> getConsumptionTrend(Long homeId) {
        return consumptionSnapshotRepository.findByHomeIdOrderBySnapshotDateAsc(homeId)
                .stream()
                .collect(Collectors.toMap(
                        ConsumptionSnapshot::getSnapshotDate,
                        Function.identity(),
                        (first, second) -> first.getCreatedAt().isAfter(second.getCreatedAt()) ? first : second
                ))
                .values()
                .stream()
                .sorted(Comparator.comparing(ConsumptionSnapshot::getSnapshotDate))
                .map(snapshot -> {
                    ConsumptionTrendResponse response = new ConsumptionTrendResponse();
                    response.setDate(snapshot.getSnapshotDate());
                    response.setTotalKwh(snapshot.getTotalKwh());
                    response.setTotalCost(snapshot.getTotalCost());
                    return response;
                })
                .toList();
    }

    @Transactional
    public EventLog generateAdvisory(Long homeId) {
        Home home = homeRepository.findById(homeId)
                .orElseThrow(() -> new IllegalArgumentException("Home not found"));

        EventLog event = new EventLog();
        event.setHome(home);
        event.setEventType("MANUAL_AI");
        event.setDetails("Kullanıcı manuel AI analizi başlattı.");

        event = eventLogRepository.save(event);

        aiNotificationService.notify(
                homeId,
                "MANUAL_AI",
                "Kullanıcı manuel AI analizi başlattı.",
                event
        );

        return eventLogRepository.findById(event.getId()).orElse(event);
    }
}