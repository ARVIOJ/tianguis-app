package com.arvioj.myapp.api.service.closet;

import com.arvioj.myapp.api.repository.closet.ItemRepository;
import com.arvioj.myapp.api.repository.closet.WearLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

/**
 * En vez de graficas configurables, calcula directamente los dos numeros
 * que de verdad importan para un closet: costo por uso, y que llevas tiempo
 * sin ponerte. Cuenta tanto el uso directo de un item como el uso
 * indirecto (el item era parte de un look que marcaste como usado).
 */
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final ItemRepository itemRepository;
    private final WearLogRepository wearLogRepository;

    public record CostPerWear(Integer itemId, String name, BigDecimal price, long wears, BigDecimal costPerWear) {}

    public List<CostPerWear> costPerWear(Integer organizationId) {
        Map<Integer, Long> wearsByItem = wearLogRepository.countWearsByItem().stream()
                .collect(Collectors.toMap(
                        row -> ((Number) row[0]).intValue(),
                        row -> ((Number) row[1]).longValue()));

        return itemRepository.findByTsDeletedIsNullAndOrganizationIdOrderByNameAsc(organizationId).stream()
                .filter(item -> item.getPrice() != null)
                .map(item -> {
                    long wears = wearsByItem.getOrDefault(item.getId(), 0L);
                    BigDecimal cost = wears == 0
                            ? item.getPrice()
                            : item.getPrice().divide(BigDecimal.valueOf(wears), 2, RoundingMode.HALF_UP);
                    return new CostPerWear(item.getId(), item.getName(), item.getPrice(), wears, cost);
                })
                .toList();
    }

    public record UnusedItem(Integer itemId, String name, LocalDate lastWorn) {}

    /** Items sin registro de uso (directo o via un look) en los ultimos {@code days} dias. */
    public List<UnusedItem> unusedItems(Integer organizationId, int days) {
        LocalDate cutoff = LocalDate.now().minusDays(days);

        return itemRepository.findByTsDeletedIsNullAndOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(item -> {
                    LocalDate lastWorn = wearLogRepository.findWornDatesForItem(item.getId()).stream()
                            .map(java.sql.Date::toLocalDate)
                            .max(LocalDate::compareTo)
                            .orElse(null);
                    return new UnusedItem(item.getId(), item.getName(), lastWorn);
                })
                .filter(u -> u.lastWorn() == null || u.lastWorn().isBefore(cutoff))
                .toList();
    }
}
