package com.arvioj.myapp.api.controller.closet;

import com.arvioj.myapp.api.controller.closet.dto.CreateLookRequest;
import com.arvioj.myapp.api.controller.closet.dto.LogWearRequest;
import com.arvioj.myapp.api.controller.closet.dto.LookResponseDTO;
import com.arvioj.myapp.api.controller.closet.dto.RateLookRequest;
import com.arvioj.myapp.api.controller.closet.dto.SaveCanvasRequest;
import com.arvioj.myapp.api.service.closet.LookService;
import com.arvioj.myapp.api.service.core.OrganizationAccessService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.entity.closet.WearLog;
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
@RequestMapping("/looks")
@Tag(name = "Looks", description = "Combinaciones de items")
public class LookController {

    private final LookService lookService;
    private final OrganizationAccessService accessService;

    @GetMapping
    @Operation(summary = "Lista los looks del closet indicado en X-Closet-Id")
    public ApiResponse<List<LookResponseDTO>> getAll(@RequestHeader("X-Closet-Id") Integer closetId,
                                                       @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(lookService.findAll(closetId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crea un look a partir de una lista de items")
    public ApiResponse<LookResponseDTO> create(@Valid @RequestBody CreateLookRequest body,
                                                @RequestHeader("X-Closet-Id") Integer closetId,
                                                @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(lookService.create(closetId, body.name(), body.notes(), body.itemIds()));
    }

    @PutMapping("/{id}/canvas")
    @Operation(summary = "Guarda el tablero del look: que recortes lo forman y donde quedo pegado cada uno")
    public ApiResponse<LookResponseDTO> saveCanvas(@PathVariable Integer id,
                                                    @Valid @RequestBody SaveCanvasRequest body,
                                                    @RequestHeader("X-Closet-Id") Integer closetId,
                                                    @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(lookService.saveCanvas(id, closetId, body.pieces()));
    }

    @PatchMapping("/{id}/rating")
    @Operation(summary = "Califica que tan bien salio el look (1-5)")
    public ApiResponse<LookResponseDTO> rate(@PathVariable Integer id, @Valid @RequestBody RateLookRequest body,
                                              @RequestHeader("X-Closet-Id") Integer closetId,
                                              @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(lookService.rate(id, closetId, body.rating()));
    }

    @PostMapping("/{id}/wear")
    @Operation(summary = "Registra que te pusiste este look hoy")
    public ApiResponse<WearLog> logWear(@PathVariable Integer id, @RequestBody(required = false) LogWearRequest body,
                                         @RequestHeader("X-Closet-Id") Integer closetId,
                                         @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        String occasion = body != null ? body.occasion() : null;
        return ApiResponse.ok(lookService.logWear(id, closetId, occasion));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Borra (logicamente) un look, sin tocar las piezas del closet")
    public ApiResponse<Void> delete(@PathVariable Integer id,
                                     @RequestHeader("X-Closet-Id") Integer closetId,
                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        lookService.delete(id, closetId, currentUser);
        return ApiResponse.ok(null);
    }
}
