package com.i2i.wattie.telemetry.service;

import com.i2i.wattie.home.entity.Home;
import com.i2i.wattie.home.repository.HomeRepository;
import com.i2i.wattie.home.service.HomeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class IgniteStateInitializer {

    private final HomeRepository homeRepository;
    private final IgniteStateService igniteStateService;
    private final HomeService homeService;

    @EventListener(ApplicationReadyEvent.class)
    public void initializeExistingHomes() {

        List<Home> homes = homeRepository.findAll();

        for (Home home : homes) {
            Long homeId = home.getId();

            if (igniteStateService.getHomeState(homeId) == null) {
                igniteStateService.initializeHomeState(homeId);

                log.info("Ignite state initialized for existing home: {}", homeId);
            }
        }

        log.info("Ignite state initialization completed. Homes: {}", homes.size());

        // wattie-sensors'in ApplianceRegistry'sini bootstrap etmek için
        // mevcut tüm home+appliance bilgisini Kafka'ya yeniden yayınla.
        // Sensor service restart sonrası committed offset'in ötesindeki
        // yeni mesajları tüketeceğinden registry eksiksiz dolmuş olur.
        homeService.republishAllHomes();
    }
}