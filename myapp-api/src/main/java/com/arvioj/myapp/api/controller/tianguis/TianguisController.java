package com.arvioj.myapp.api.controller.tianguis;

import com.arvioj.myapp.api.controller.tianguis.dto.ListingDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.MarketStallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.MatchDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.ProposeMeetupRequest;
import com.arvioj.myapp.api.controller.tianguis.dto.ProposeTradeRequest;
import com.arvioj.myapp.api.controller.tianguis.dto.PublishRequest;
import com.arvioj.myapp.api.controller.tianguis.dto.StallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.SuggestionDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.TradeDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.UpdateStallRequest;
import com.arvioj.myapp.api.service.core.OrganizationAccessService;
import com.arvioj.myapp.api.service.tianguis.TianguisService;
import com.arvioj.myapp.domain.dto.ApiResponse;
import com.arvioj.myapp.domain.entity.iam.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * El tianguis siempre se mira desde un closet: el X-Closet-Id dice desde
 * que puesto estas parado.
 *
 * Quien solo puede ver (VIEWER) puede pasearse por el pasillo, pero no
 * publicar, ni levantar la mano, ni cerrar trueques -- eso mueve ropa que
 * no es suya.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/tianguis")
@Tag(name = "Tianguis", description = "Puestos, trueques y matches entre closets")
public class TianguisController {

    private final TianguisService tianguisService;
    private final OrganizationAccessService accessService;

    /* ---------------- mi puesto ---------------- */

    @GetMapping("/stall")
    @Operation(summary = "Mi puesto (se crea la primera vez que se consulta)")
    public ApiResponse<StallDTO> myStall(@RequestHeader("X-Closet-Id") Integer closetId,
                                          @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.myStall(closetId));
    }

    @PatchMapping("/stall")
    @Operation(summary = "Cambia el nombre, el rumbo, la ubicacion o si el puesto esta abierto")
    public ApiResponse<StallDTO> updateStall(@RequestHeader("X-Closet-Id") Integer closetId,
                                              @Valid @RequestBody UpdateStallRequest body,
                                              @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.updateStall(closetId, body));
    }

    @DeleteMapping("/stall/location")
    @Operation(summary = "Olvida la ubicacion del puesto sin cerrarlo")
    public ApiResponse<StallDTO> forgetLocation(@RequestHeader("X-Closet-Id") Integer closetId,
                                                 @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.forgetLocation(closetId));
    }

    @DeleteMapping("/stall/auto-publish")
    @Operation(summary = "Apaga la publicacion automatica de ropa sin usar")
    public ApiResponse<StallDTO> stopAutoPublish(@RequestHeader("X-Closet-Id") Integer closetId,
                                                  @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.stopAutoPublish(closetId));
    }

    @GetMapping("/listings")
    @Operation(summary = "Lo que tengo sobre el mantel")
    public ApiResponse<List<ListingDTO>> myListings(@RequestHeader("X-Closet-Id") Integer closetId,
                                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.myListings(closetId));
    }

    @GetMapping("/suggestions")
    @Operation(summary = "Ropa sin usar que podria irse al puesto (solo sugerencia)")
    public ApiResponse<List<SuggestionDTO>> suggestions(@RequestHeader("X-Closet-Id") Integer closetId,
                                                         @RequestParam(defaultValue = "90") int days,
                                                         @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.suggestions(closetId, days));
    }

    @PostMapping("/listings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Saca una prenda del closet al puesto")
    public ApiResponse<ListingDTO> publish(@RequestHeader("X-Closet-Id") Integer closetId,
                                            @Valid @RequestBody PublishRequest body,
                                            @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.publish(closetId, body.itemId(), body.note()));
    }

    @DeleteMapping("/listings/{id}")
    @Operation(summary = "Baja una prenda del mantel")
    public ApiResponse<Void> unpublish(@PathVariable Integer id,
                                        @RequestHeader("X-Closet-Id") Integer closetId,
                                        @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        tianguisService.unpublish(closetId, id);
        return ApiResponse.ok(null);
    }

    /* ---------------- el pasillo ---------------- */

    @GetMapping("/market")
    @Operation(summary = "Los puestos abiertos de los demas, del mas cerca al mas lejos")
    public ApiResponse<List<MarketStallDTO>> market(@RequestHeader("X-Closet-Id") Integer closetId,
                                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.market(closetId));
    }

    @PostMapping("/listings/{id}/like")
    @Operation(summary = "Me late esa prenda")
    public ApiResponse<Void> like(@PathVariable Integer id,
                                   @RequestHeader("X-Closet-Id") Integer closetId,
                                   @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        tianguisService.like(closetId, id);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/listings/{id}/like")
    @Operation(summary = "Ya no me late")
    public ApiResponse<Void> unlike(@PathVariable Integer id,
                                     @RequestHeader("X-Closet-Id") Integer closetId,
                                     @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        tianguisService.unlike(closetId, id);
        return ApiResponse.ok(null);
    }

    /* ---------------- trueques ---------------- */

    @GetMapping("/matches")
    @Operation(summary = "Puestos donde el interes va en los dos sentidos")
    public ApiResponse<List<MatchDTO>> matches(@RequestHeader("X-Closet-Id") Integer closetId,
                                                @AuthenticationPrincipal User currentUser) {
        accessService.requireMember(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.matches(closetId));
    }

    @PostMapping("/trades")
    @Operation(summary = "Propone o confirma un trueque; con las dos confirmaciones se cierra")
    public ApiResponse<TradeDTO> proposeTrade(@RequestHeader("X-Closet-Id") Integer closetId,
                                               @Valid @RequestBody ProposeTradeRequest body,
                                               @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.proposeTrade(closetId, body.myListingId(), body.theirListingId()));
    }

    @PostMapping("/trades/{id}/meetup")
    @Operation(summary = "Propone donde y cuando entregarse las prendas (solo con el trueque cerrado)")
    public ApiResponse<TradeDTO> proposeMeetup(@PathVariable Integer id,
                                                @RequestHeader("X-Closet-Id") Integer closetId,
                                                @Valid @RequestBody ProposeMeetupRequest body,
                                                @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.proposeMeetup(closetId, id, body.place(), body.at(), body.note()));
    }

    @PostMapping("/trades/{id}/meetup/confirm")
    @Operation(summary = "Acepta la cita que propuso la otra persona")
    public ApiResponse<TradeDTO> confirmMeetup(@PathVariable Integer id,
                                                @RequestHeader("X-Closet-Id") Integer closetId,
                                                @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.confirmMeetup(closetId, id));
    }

    @DeleteMapping("/trades/{id}")
    @Operation(summary = "Cancela un trueque que todavia no se cierra")
    public ApiResponse<TradeDTO> cancelTrade(@PathVariable Integer id,
                                              @RequestHeader("X-Closet-Id") Integer closetId,
                                              @AuthenticationPrincipal User currentUser) {
        accessService.requireEditor(closetId, currentUser.getEmail());
        return ApiResponse.ok(tianguisService.cancelTrade(closetId, id));
    }
}
