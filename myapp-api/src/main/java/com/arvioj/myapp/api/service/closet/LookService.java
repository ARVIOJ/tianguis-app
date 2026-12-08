package com.arvioj.myapp.api.service.closet;

import com.arvioj.myapp.api.controller.closet.dto.ItemSummaryDTO;
import com.arvioj.myapp.api.controller.closet.dto.LookResponseDTO;
import com.arvioj.myapp.api.controller.closet.dto.SaveCanvasRequest;
import com.arvioj.myapp.api.repository.closet.ItemRepository;
import com.arvioj.myapp.api.repository.closet.LookRepository;
import com.arvioj.myapp.api.repository.closet.WearLogRepository;
import com.arvioj.myapp.api.service.storage.ObjectStorageService;
import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.closet.Look;
import com.arvioj.myapp.domain.entity.closet.WearLog;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LookService {

    private final LookRepository lookRepository;
    private final ItemRepository itemRepository;
    private final WearLogRepository wearLogRepository;
    private final ObjectStorageService objectStorageService;

    @Transactional(readOnly = true)
    public List<LookResponseDTO> findAll(Integer organizationId) {
        return lookRepository.findAllActiveWithItems(organizationId).stream()
                .map(this::toResponseDTO)
                .toList();
    }

    @Transactional
    public LookResponseDTO create(Integer organizationId, String name, String notes, List<Integer> itemIds) {
        Look look = Look.builder()
                .organizationId(organizationId)
                .name(name)
                .notes(notes)
                .items(ownedItems(organizationId, itemIds))
                .build();
        return toResponseDTO(lookRepository.save(look));
    }

    /**
     * Guarda el tablero completo. El lienzo manda: los items del look se
     * vuelven a armar a partir de las piezas pegadas, asi que arrastrar un
     * recorte al tapete lo agrega y quitarlo lo saca, sin un segundo
     * endpoint que se pueda desincronizar.
     */
    @Transactional
    public LookResponseDTO saveCanvas(Integer lookId, Integer organizationId, List<SaveCanvasRequest.Piece> pieces) {
        Look look = getOwnedOrThrow(lookId, organizationId);

        List<SaveCanvasRequest.Piece> incoming = pieces != null ? pieces : List.of();

        // Solo las piezas de prenda cuentan para la lista de items del look;
        // los stickers son adorno del tapete y no pertenecen a nadie.
        List<Integer> requestedItemIds = incoming.stream()
                .filter(piece -> piece.kindOrDefault() == SaveCanvasRequest.PieceKind.ITEM)
                .map(SaveCanvasRequest.Piece::itemId)
                .filter(Objects::nonNull)
                .toList();

        Set<Item> items = ownedItems(organizationId, requestedItemIds);
        Set<Integer> allowed = items.stream().map(Item::getId).collect(Collectors.toSet());

        // Se descartan las piezas cuyo item ya no existe o no es de este
        // closet, y los stickers sin tipo: el tablero no puede guardar una
        // referencia que no le corresponde ni un adorno que no sabe dibujar.
        List<Map<String, Object>> stored = incoming.stream()
                .filter(piece -> isStorable(piece, allowed))
                .map(LookService::toStoredPiece)
                .toList();

        look.setItems(items);
        look.setCanvas(Map.of("pieces", stored));
        return toResponseDTO(lookRepository.save(look));
    }

    @Transactional
    public LookResponseDTO rate(Integer lookId, Integer organizationId, Integer rating) {
        Look look = getOwnedOrThrow(lookId, organizationId);
        look.setRating(rating);
        look.getItems().size();
        return toResponseDTO(lookRepository.save(look));
    }

    /** Registra que te pusiste el look hoy -- alimenta el costo-por-uso. */
    public WearLog logWear(Integer lookId, Integer organizationId, String occasion) {
        getOwnedOrThrow(lookId, organizationId);
        WearLog wearLog = WearLog.builder()
                .lookId(lookId)
                .wornAt(LocalDate.now())
                .occasion(occasion)
                .build();
        return wearLogRepository.save(wearLog);
    }

    @Transactional
    public void delete(Integer lookId, Integer organizationId, User currentUser) {
        Look look = getOwnedOrThrow(lookId, organizationId);
        lookRepository.softDelete(look, currentUser.getId());
    }

    /** Lanza 404 tanto si el look no existe como si es de otro closet -- no revela que existe. */
    private Look getOwnedOrThrow(Integer lookId, Integer organizationId) {
        Look look = lookRepository.findById(lookId)
                .orElseThrow(() -> new ResourceNotFoundException("Look " + lookId + " no encontrado"));
        if (!look.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("Look " + lookId + " no encontrado");
        }
        return look;
    }

    /** Solo los items que existen, siguen vivos y son de este closet. */
    private Set<Item> ownedItems(Integer organizationId, List<Integer> itemIds) {
        if (itemIds == null || itemIds.isEmpty()) return new HashSet<>();
        return new HashSet<>(itemRepository.findByTsDeletedIsNullAndOrganizationIdAndIdIn(organizationId, itemIds));
    }

    /** Una prenda vale si es de este closet; un sticker, si trae tipo. */
    private static boolean isStorable(SaveCanvasRequest.Piece piece, Set<Integer> allowedItemIds) {
        return switch (piece.kindOrDefault()) {
            case ITEM -> piece.itemId() != null && allowedItemIds.contains(piece.itemId());
            case STICKER -> piece.sticker() != null;
        };
    }

    private static Map<String, Object> toStoredPiece(SaveCanvasRequest.Piece piece) {
        SaveCanvasRequest.PieceKind kind = piece.kindOrDefault();

        Map<String, Object> stored = new LinkedHashMap<>();
        stored.put("kind", kind.name());
        if (kind == SaveCanvasRequest.PieceKind.ITEM) {
            stored.put("itemId", piece.itemId());
        } else {
            stored.put("sticker", piece.sticker().name());
        }
        stored.put("x", piece.x());
        stored.put("y", piece.y());
        stored.put("rot", piece.rot());
        stored.put("scale", piece.scale());
        stored.put("z", piece.z());
        return stored;
    }

    private LookResponseDTO toResponseDTO(Look look) {
        List<ItemSummaryDTO> items = new ArrayList<>(look.getItems()).stream()
                .sorted(Comparator.comparing(Item::getId))
                .map(item -> new ItemSummaryDTO(
                        item.getId(),
                        item.getName(),
                        item.getCategory(),
                        objectStorageService.getDownloadUrl(item.getPhotoKey())))
                .toList();

        return new LookResponseDTO(
                look.getId(), look.getName(), look.getNotes(), look.getRating(), items, look.getCanvas());
    }
}
