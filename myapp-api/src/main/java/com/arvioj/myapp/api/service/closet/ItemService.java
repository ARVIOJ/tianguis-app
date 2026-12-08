package com.arvioj.myapp.api.service.closet;

import com.arvioj.myapp.api.repository.closet.ItemRepository;
import com.arvioj.myapp.api.service.storage.ObjectStorageService;
import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.closet.ItemCategory;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;
    private final ObjectStorageService objectStorageService;

    public List<Item> findAll(Integer organizationId, ItemCategory category) {
        List<Item> items = category != null
                ? itemRepository.findByTsDeletedIsNullAndOrganizationIdAndCategoryOrderByNameAsc(organizationId, category)
                : itemRepository.findByTsDeletedIsNullAndOrganizationIdOrderByNameAsc(organizationId);

        items.forEach(item -> item.setPhotoKey(objectStorageService.getDownloadUrl(item.getPhotoKey())));
        return items;
    }

    public Item create(Integer organizationId, String name, String brand, ItemCategory category, String photoKey,
                        BigDecimal price, LocalDate purchaseDate, Map<String, Object> attributes) {
        Item item = Item.builder()
                .organizationId(organizationId)
                .name(name)
                .brand(brand)
                .category(category)
                .photoKey(photoKey)
                .price(price)
                .purchaseDate(purchaseDate)
                .attributes(attributes)
                .active(true)
                .build();
        return itemRepository.save(item);
    }

    public void delete(Integer id, Integer organizationId, User currentUser) {
        Item item = getOwnedOrThrow(id, organizationId);
        itemRepository.softDelete(item, currentUser.getId());
    }

    /** Lanza 404 tanto si el item no existe como si es de otro closet -- no revela que existe. */
    private Item getOwnedOrThrow(Integer id, Integer organizationId) {
        Item item = itemRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Item " + id + " no encontrado"));
        if (!item.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("Item " + id + " no encontrado");
        }
        return item;
    }
}
