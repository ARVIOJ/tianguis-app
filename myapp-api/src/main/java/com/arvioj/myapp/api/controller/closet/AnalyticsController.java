package com.arvioj.myapp.api.controller.closet;

import com.arvioj.myapp.api.service.closet.AnalyticsService;
import com.arvioj.myapp.api.service.core.OrganizationAccessService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import com.arvioj.myapp.domain.entity.iam.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/analytics")
@Tag(name = "Analytics", description = "Costo por uso y items sin usar")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final OrganizationAccessService accessService;

    @GetMapping("/cost-per-wear")
    @Operation(summary = "Costo por uso de cada item del closet")
    public ApiResponse<List<AnalyticsService.CostPerWear>> costPerWear(@RequestHeader("X-Closet-Id") Integer closetId,
                                                                        @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(analyticsService.costPerWear(closetId));
    }

    @GetMapping("/unused-items")
    @Operation(summary = "Items sin usar en los ultimos N dias (default 60)")
    public ApiResponse<List<AnalyticsService.UnusedItem>> unusedItems(
            @RequestParam(defaultValue = "60") int days,
            @RequestHeader("X-Closet-Id") Integer closetId,
            @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(analyticsService.unusedItems(closetId, days));
    }
}
