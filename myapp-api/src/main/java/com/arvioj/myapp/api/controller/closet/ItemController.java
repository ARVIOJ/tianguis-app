package com.arvioj.myapp.api.controller.closet;

import com.arvioj.myapp.api.controller.closet.dto.CreateItemRequest;
import com.arvioj.myapp.api.service.closet.ItemService;
import com.arvioj.myapp.api.service.core.OrganizationAccessService;
import com.arvioj.myapp.api.service.storage.ObjectStorageService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.closet.ItemCategory;
import com.arvioj.myapp.domain.entity.iam.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/items")
@Tag(name = "Items", description = "Ropa, maquillaje, brochas y fragancias")
public class ItemController {

    private final ItemService itemService;
    private final ObjectStorageService objectStorageService;
    private final OrganizationAccessService accessService;

    @GetMapping
    @Operation(summary = "Lista items del closet indicado en X-Closet-Id, opcionalmente filtrados por categoria")
    public ApiResponse<List<Item>> getAll(@RequestParam(required = false) ItemCategory category,
                                           @RequestHeader("X-Closet-Id") Integer closetId,
                                           @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(itemService.findAll(closetId, category));
    }

    @PostMapping("/upload-url")
    @Operation(summary = "Genera una URL firmada para subir la foto directo a S3 antes de crear el item")
    public ApiResponse<ObjectStorageService.UploadUrl> getUploadUrl(@RequestParam String filename) {
        return ApiResponse.ok(objectStorageService.createUploadUrl(filename));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un item nuevo en el closet indicado en X-Closet-Id")
    public ApiResponse<Item> create(@Valid @RequestBody CreateItemRequest body,
                                     @RequestHeader("X-Closet-Id") Integer closetId,
                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        Item item = itemService.create(
                closetId, body.name(), body.brand(), body.category(), body.photoKey(),
                body.price(), body.purchaseDate(), body.attributes());
        return ApiResponse.ok(item);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borra (logicamente) un item")
    public ApiResponse<Void> delete(@PathVariable Integer id,
                                     @RequestHeader("X-Closet-Id") Integer closetId,
                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        itemService.delete(id, closetId, currentUser);
        return ApiResponse.ok(null);
    }
}
