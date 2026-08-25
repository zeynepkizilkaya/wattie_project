package com.i2i.wattie.home.controller;

import com.i2i.wattie.home.dto.ApplianceRequest;
import com.i2i.wattie.home.dto.ApplianceStatusResponse;
import com.i2i.wattie.home.dto.ConsumptionTrendResponse;
import com.i2i.wattie.home.dto.HomeRegistrationRequest;
import com.i2i.wattie.home.dto.HomeResponse;
import com.i2i.wattie.home.dto.HomeStatusResponse;
import com.i2i.wattie.home.dto.PowerControlRequest;
import com.i2i.wattie.home.entity.EventLog;
import com.i2i.wattie.home.entity.Home;
import com.i2i.wattie.home.service.HomeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/homes")
@RequiredArgsConstructor
@Tag(name = "Home Management")
public class HomeController {

    private final HomeService homeService;

    @PostMapping
    @Operation(summary = "Register a new home with its appliances")
    public ResponseEntity<HomeResponse> registerHome(@Valid @RequestBody HomeRegistrationRequest request) {
        HomeResponse response = homeService.registerHome(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @Operation(summary = "Get list of all registered homes")
    public ResponseEntity<List<Home>> getAllHomes() {
        return ResponseEntity.ok(homeService.getAllHomes());
    }

    @GetMapping("/{homeId}/status")
    @Operation(summary = "Get live home status from in-memory state")
    public ResponseEntity<HomeStatusResponse> getStatus(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.getHomeStatus(homeId));
    }

    @GetMapping("/{homeId}/appliance-power")
    @Operation(summary = "Get live appliance power values from in-memory state")
    public ResponseEntity<Map<Long, BigDecimal>> getAppliancePower(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.getAppliancePower(homeId));
    }

    @GetMapping("/{homeId}/appliances")
    @Operation(summary = "Get list of all appliances in a home with live status")
    public ResponseEntity<List<ApplianceStatusResponse>> getAppliances(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.getHomeAppliancesWithStatus(homeId));
    }

    @PostMapping("/{homeId}/appliances")
    @Operation(summary = "Add a new appliance to an existing home")
    public ResponseEntity<ApplianceRequest> addAppliance(
            @PathVariable Long homeId,
            @Valid @RequestBody ApplianceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(homeService.addApplianceToHome(homeId, request));
    }

    @PatchMapping("/{homeId}/appliances/{applianceId}/power")
    @Operation(summary = "Turn an appliance on or off")
    public ResponseEntity<ApplianceStatusResponse> setAppliancePower(
            @PathVariable Long homeId,
            @PathVariable Long applianceId,
            @RequestBody PowerControlRequest request) {
        boolean poweredOn = request != null && Boolean.TRUE.equals(request.getPoweredOn());
        return ResponseEntity.ok(homeService.setAppliancePower(homeId, applianceId, poweredOn));
    }

    @GetMapping("/{homeId}/events")
    @Operation(summary = "Get all event logs and AI recommendations for a home")
    public ResponseEntity<List<EventLog>> getEvents(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.getHomeEvents(homeId));
    }

    @GetMapping("/{homeId}/trend")
    @Operation(summary = "Get historical daily consumption trend for a home")
    public ResponseEntity<List<ConsumptionTrendResponse>> getTrend(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.getConsumptionTrend(homeId));
    }

    @PostMapping("/{homeId}/advisory/generate")
    @Operation(summary = "Generate a new AI advisory for a home")
    public ResponseEntity<EventLog> generateAdvisory(@PathVariable Long homeId) {
        return ResponseEntity.ok(homeService.generateAdvisory(homeId));
    }
}