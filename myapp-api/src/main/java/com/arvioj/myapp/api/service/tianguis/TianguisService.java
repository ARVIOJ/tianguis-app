package com.arvioj.myapp.api.service.tianguis;

import com.arvioj.myapp.api.controller.tianguis.dto.ListingDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.MarketStallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.MatchDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.StallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.SuggestionDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.TradeDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.UpdateStallRequest;
import com.arvioj.myapp.api.repository.closet.ItemRepository;
import com.arvioj.myapp.api.repository.core.OrganizationRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisInterestRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisListingRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisStallRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisTradeRepository;
import com.arvioj.myapp.api.service.closet.AnalyticsService;
import com.arvioj.myapp.api.service.storage.ObjectStorageService;
import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.tianguis.TianguisInterest;
import com.arvioj.myapp.domain.entity.tianguis.TianguisListing;
import com.arvioj.myapp.domain.entity.tianguis.TianguisStall;
import com.arvioj.myapp.domain.entity.tianguis.TianguisTrade;
import com.arvioj.myapp.domain.entity.tianguis.TradeStatus;
import com.arvioj.myapp.domain.exception.BadRequestException;
import com.arvioj.myapp.domain.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * El tianguis: cada closet pone un puesto, saca al mantel la ropa que ya no
 * usa, y los trueques salen de que a dos personas les guste algo del otro.
 *
 * Tres decisiones que valen la pena explicar:
 *
 * 1. **Publicar es voluntario.** La analitica de "sin usar" solo alimenta
 *    sugerencias; nada sale del closet a la vista de otros sin que alguien
 *    lo elija. La unica excepcion es `autoPublishDays`, que la persona
 *    prende a mano sabiendo lo que hace.
 * 2. **El match se deduce, no se guarda.** Existe cuando hay dos "me late"
 *    cruzados. Asi quitar el interes deshace el match solo y no hay dos
 *    verdades que puedan pelearse.
 * 3. **La ubicacion no sale de aqui.** Se guarda redondeada a ~1 km y la
 *    API solo devuelve distancias, nunca coordenadas.
 */
@Service
@RequiredArgsConstructor
public class TianguisService {

    /** Arriba de esto los puestos ya no se consideran "cerca". */
    private static final double MAX_DISTANCE_KM = 60;
    private static final double EARTH_RADIUS_KM = 6371.0;

    private final TianguisStallRepository stallRepository;
    private final TianguisListingRepository listingRepository;
    private final TianguisInterestRepository interestRepository;
    private final TianguisTradeRepository tradeRepository;
    private final ItemRepository itemRepository;
    private final OrganizationRepository organizationRepository;
    private final AnalyticsService analyticsService;
    private final ObjectStorageService objectStorageService;

    /* ================= mi puesto ================= */

    /**
     * Devuelve el puesto de este closet, creandolo la primera vez. Si hay
     * publicacion automatica encendida, la aplica aqui: sin un scheduler,
     * este es el momento natural para ponerse al corriente.
     */
    @Transactional
    public StallDTO myStall(Integer organizationId) {
        TianguisStall stall = getOrCreateStall(organizationId);
        applyAutoPublish(organizationId, stall);
        return toStallDTO(stall);
    }

    @Transactional
    public StallDTO updateStall(Integer organizationId, UpdateStallRequest body) {
        TianguisStall stall = getOrCreateStall(organizationId);

        if (body.name() != null && !body.name().isBlank()) stall.setName(body.name().trim());
        if (body.zone() != null) stall.setZone(body.zone().isBlank() ? null : body.zone().trim());
        if (body.contact() != null) stall.setContact(body.contact().isBlank() ? null : body.contact().trim());
        if (body.open() != null) stall.setOpen(body.open());
        if (body.autoPublishDays() != null) stall.setAutoPublishDays(body.autoPublishDays());

        // Se recorta aunque el cliente ya lo haya hecho: la privacidad de la
        // ubicacion no puede depender de que el cliente se porte bien.
        if (body.lat() != null && body.lng() != null) {
            stall.setLat(coarse(body.lat()));
            stall.setLng(coarse(body.lng()));
        }

        return toStallDTO(stallRepository.save(stall));
    }

    /** Apaga la ubicacion sin cerrar el puesto. */
    @Transactional
    public StallDTO forgetLocation(Integer organizationId) {
        TianguisStall stall = getOrCreateStall(organizationId);
        stall.setLat(null);
        stall.setLng(null);
        return toStallDTO(stallRepository.save(stall));
    }

    /** Apaga la publicacion automatica. */
    @Transactional
    public StallDTO stopAutoPublish(Integer organizationId) {
        TianguisStall stall = getOrCreateStall(organizationId);
        stall.setAutoPublishDays(null);
        return toStallDTO(stallRepository.save(stall));
    }

    @Transactional(readOnly = true)
    public List<ListingDTO> myListings(Integer organizationId) {
        TianguisStall stall = requireStall(organizationId);
        List<TianguisListing> listings = listingRepository.findByTsDeletedIsNullAndStallIdOrderByIdDesc(stall.getId());
        Map<Integer, Item> items = itemsById(listings.stream().map(TianguisListing::getItemId).toList());
        Map<Integer, Long> interest = interestCounts(listings);

        return listings.stream()
                .filter(listing -> items.containsKey(listing.getItemId()))
                .map(listing -> toListingDTO(listing, items.get(listing.getItemId()),
                        interest.getOrDefault(listing.getId(), 0L).intValue(), false))
                .toList();
    }

    /**
     * Lo que lleva `days` sin salir del closet y todavia no esta en el
     * puesto. Es una sugerencia: nada se publica hasta que alguien lo diga.
     */
    @Transactional(readOnly = true)
    public List<SuggestionDTO> suggestions(Integer organizationId, int days) {
        TianguisStall stall = requireStall(organizationId);
        Set<Integer> alreadyListed = listingRepository
                .findByTsDeletedIsNullAndStallIdOrderByIdDesc(stall.getId()).stream()
                .map(TianguisListing::getItemId)
                .collect(Collectors.toSet());

        List<AnalyticsService.UnusedItem> unused = analyticsService.unusedItems(organizationId, days);
        Map<Integer, Item> items = itemsById(unused.stream().map(AnalyticsService.UnusedItem::itemId).toList());
        LocalDate today = LocalDate.now();

        return unused.stream()
                .filter(u -> !alreadyListed.contains(u.itemId()))
                .filter(u -> items.containsKey(u.itemId()))
                .map(u -> {
                    Item item = items.get(u.itemId());
                    Long idle = u.lastWorn() == null ? null : ChronoUnit.DAYS.between(u.lastWorn(), today);
                    return new SuggestionDTO(
                            item.getId(), item.getName(), item.getBrand(), item.getCategory(),
                            objectStorageService.getDownloadUrl(item.getPhotoKey()), u.lastWorn(), idle);
                })
                .toList();
    }

    @Transactional
    public ListingDTO publish(Integer organizationId, Integer itemId, String note) {
        TianguisStall stall = getOrCreateStall(organizationId);
        Item item = ownedItem(organizationId, itemId);

        TianguisListing listing = listingRepository
                .findByTsDeletedIsNullAndStallIdAndItemId(stall.getId(), itemId)
                .orElseGet(() -> TianguisListing.builder()
                        .stallId(stall.getId())
                        .itemId(itemId)
                        .build());

        if (listing.isTraded()) {
            throw new BadRequestException("Esa prenda ya se fue en un trueque");
        }

        listing.setNote(note);
        listing.setActive(true);
        TianguisListing saved = listingRepository.save(listing);

        return toListingDTO(saved, item, 0, false);
    }

    /** Baja la prenda del mantel. No borra el item ni el historial de interes. */
    @Transactional
    public void unpublish(Integer organizationId, Integer listingId) {
        TianguisStall stall = requireStall(organizationId);
        TianguisListing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicacion no encontrada"));
        if (!listing.getStallId().equals(stall.getId())) {
            throw new ResourceNotFoundException("Publicacion no encontrada");
        }
        listing.setActive(false);
        listingRepository.save(listing);
    }

    /* ================= el pasillo ================= */

    /** Los puestos abiertos de los demas, del mas cerca al mas lejos. */
    @Transactional(readOnly = true)
    public List<MarketStallDTO> market(Integer organizationId) {
        TianguisStall mine = requireStall(organizationId);

        List<TianguisStall> others = stallRepository
                .findByTsDeletedIsNullAndOpenIsTrueAndIdNot(mine.getId()).stream()
                .filter(stall -> withinReach(mine, stall))
                .toList();
        if (others.isEmpty()) return List.of();

        List<TianguisListing> listings = listingRepository
                .findByTsDeletedIsNullAndStallIdInAndActiveIsTrueAndTradedIsFalse(
                        others.stream().map(TianguisStall::getId).toList());
        Map<Integer, Item> items = itemsById(listings.stream().map(TianguisListing::getItemId).toList());
        Set<Integer> liked = myLikedListingIds(mine.getId());
        Map<Integer, Long> interest = interestCounts(listings);

        Map<Integer, List<TianguisListing>> byStall = listings.stream()
                .filter(listing -> items.containsKey(listing.getItemId()))
                .collect(Collectors.groupingBy(TianguisListing::getStallId));

        return others.stream()
                // Un puesto sin nada en el mantel no es un puesto todavia.
                .filter(stall -> byStall.containsKey(stall.getId()))
                .map(stall -> new MarketStallDTO(
                        stall.getId(),
                        stall.getName(),
                        stall.getZone(),
                        distanceKm(mine, stall),
                        byStall.get(stall.getId()).stream()
                                .map(listing -> toListingDTO(listing, items.get(listing.getItemId()),
                                        interest.getOrDefault(listing.getId(), 0L).intValue(),
                                        liked.contains(listing.getId())))
                                .toList()))
                .sorted(Comparator
                        .comparing((MarketStallDTO stall) -> stall.distanceKm() == null)
                        .thenComparing(MarketStallDTO::distanceKm, Comparator.nullsLast(Double::compareTo))
                        .thenComparing(MarketStallDTO::name))
                .toList();
    }

    @Transactional
    public void like(Integer organizationId, Integer listingId) {
        TianguisStall mine = getOrCreateStall(organizationId);
        TianguisListing listing = activeListing(listingId);

        if (listing.getStallId().equals(mine.getId())) {
            throw new BadRequestException("Esa prenda ya es tuya");
        }
        if (interestRepository.findByListingIdAndFromStallId(listingId, mine.getId()).isPresent()) {
            return;
        }
        interestRepository.save(TianguisInterest.builder()
                .listingId(listingId)
                .fromStallId(mine.getId())
                .build());
    }

    @Transactional
    public void unlike(Integer organizationId, Integer listingId) {
        TianguisStall mine = requireStall(organizationId);
        interestRepository.deleteByListingIdAndFromStallId(listingId, mine.getId());
    }

    /* ================= matches y trueques ================= */

    /**
     * Hay match con un puesto cuando el interes va en los dos sentidos.
     * Se calcula cruzando lo que marque con lo que marcaron de lo mio: no
     * hay tabla de matches que mantener.
     */
    @Transactional(readOnly = true)
    public List<MatchDTO> matches(Integer organizationId) {
        TianguisStall mine = requireStall(organizationId);

        List<TianguisInterest> iLike = interestRepository.findByFromStallId(mine.getId());
        List<TianguisInterest> theyLike = interestRepository.findReceivedByStall(mine.getId());

        Map<Integer, TianguisListing> theirListings =
                listingsById(iLike.stream().map(TianguisInterest::getListingId).toList());
        Map<Integer, TianguisListing> myListings =
                listingsById(theyLike.stream().map(TianguisInterest::getListingId).toList());

        // Lo que me late, agrupado por el puesto dueño de cada prenda.
        Map<Integer, List<TianguisListing>> wantedByStall = iLike.stream()
                .map(interest -> theirListings.get(interest.getListingId()))
                .filter(TianguisService::isOnDisplay)
                .collect(Collectors.groupingBy(TianguisListing::getStallId));

        // Lo mio que les late, agrupado por el puesto que levanto la mano.
        Map<Integer, List<TianguisListing>> offeredByStall = theyLike.stream()
                .filter(interest -> isOnDisplay(myListings.get(interest.getListingId())))
                .collect(Collectors.groupingBy(
                        TianguisInterest::getFromStallId,
                        Collectors.mapping(interest -> myListings.get(interest.getListingId()), Collectors.toList())));

        Set<Integer> matchedStallIds = new HashSet<>(wantedByStall.keySet());
        matchedStallIds.retainAll(offeredByStall.keySet());

        // Al cerrarse un trueque las dos prendas salen del mantel, con lo que
        // el interes cruzado deja de "verse" y el match se esfumaba -- justo
        // cuando hace mas falta, porque ahi es donde se quedan de ver. Los
        // puestos con un trueque vivo se vuelven a meter a la lista.
        List<TianguisTrade> trades = tradeRepository.findByStallAIdOrStallBId(mine.getId(), mine.getId());
        List<TianguisTrade> openTrades = trades.stream()
                .filter(trade -> trade.getStatus() != TradeStatus.CANCELADO)
                .toList();
        openTrades.forEach(trade -> matchedStallIds.add(
                mine.getId().equals(trade.getStallAId()) ? trade.getStallBId() : trade.getStallAId()));

        if (matchedStallIds.isEmpty()) return List.of();

        Map<Integer, TianguisStall> stalls = stallRepository.findByIdIn(matchedStallIds).stream()
                .collect(Collectors.toMap(TianguisStall::getId, Function.identity()));

        // Los items de los trueques ya cerrados tambien se traen aqui: si no,
        // cada nombre saldria en su propia consulta al armar el DTO.
        Map<Integer, TianguisListing> tradeListings = listingsById(openTrades.stream()
                .flatMap(trade -> Stream.of(trade.getListingAId(), trade.getListingBId()))
                .toList());

        Map<Integer, Item> items = itemsById(Stream
                .concat(
                        Stream.concat(wantedByStall.values().stream(), offeredByStall.values().stream())
                                .flatMap(List::stream),
                        tradeListings.values().stream())
                .map(TianguisListing::getItemId)
                .toList());

        return matchedStallIds.stream()
                .map(stalls::get)
                .filter(Objects::nonNull)
                .map(stall -> new MatchDTO(
                        stall.getId(),
                        stall.getName(),
                        stall.getZone(),
                        distanceKm(mine, stall),
                        toListingDTOs(wantedByStall.get(stall.getId()), items, true),
                        toListingDTOs(offeredByStall.get(stall.getId()), items, false),
                        tradesWith(trades, mine.getId(), stall.getId(), items)))
                .sorted(Comparator.comparing(MatchDTO::stallName))
                .toList();
    }

    /**
     * Propone (o confirma) un trueque. Solo se puede sobre un match real:
     * las dos partes tuvieron que haber levantado la mano primero. Cuando
     * los dos confirman, las prendas salen del tianguis.
     */
    @Transactional
    public TradeDTO proposeTrade(Integer organizationId, Integer myListingId, Integer theirListingId) {
        TianguisStall mine = requireStall(organizationId);
        TianguisListing myListing = activeListing(myListingId);
        TianguisListing theirListing = activeListing(theirListingId);

        if (!myListing.getStallId().equals(mine.getId())) {
            throw new BadRequestException("Esa prenda no es de tu puesto");
        }
        if (theirListing.getStallId().equals(mine.getId())) {
            throw new BadRequestException("No puedes cambiar una prenda por otra tuya");
        }
        requireMutualInterest(mine.getId(), myListing, theirListing);

        // stallA siempre es el id menor: asi los dos lados escriben la misma fila.
        boolean iAmA = mine.getId() < theirListing.getStallId();
        Integer listingAId = iAmA ? myListingId : theirListingId;
        Integer listingBId = iAmA ? theirListingId : myListingId;

        TianguisTrade trade = tradeRepository.findByListingAIdAndListingBId(listingAId, listingBId)
                .orElseGet(() -> TianguisTrade.builder()
                        .stallAId(iAmA ? mine.getId() : theirListing.getStallId())
                        .listingAId(listingAId)
                        .stallBId(iAmA ? theirListing.getStallId() : mine.getId())
                        .listingBId(listingBId)
                        .build());

        if (trade.getStatus() == TradeStatus.HECHO) {
            return toTradeDTO(trade, mine.getId(), itemsForTrade(trade));
        }

        if (iAmA) trade.setConfirmedA(true);
        else trade.setConfirmedB(true);
        trade.setStatus(TradeStatus.PENDIENTE);

        if (trade.isConfirmedA() && trade.isConfirmedB()) {
            trade.setStatus(TradeStatus.HECHO);
            trade.setTsClosed(Timestamp.from(Instant.now()));
            closeListing(myListing);
            closeListing(theirListing);
        }

        TianguisTrade saved = tradeRepository.save(trade);
        return toTradeDTO(saved, mine.getId(), itemsForTrade(saved));
    }

    /**
     * Propone donde y cuando verse. Solo tiene sentido sobre un trueque ya
     * cerrado: antes de eso no hay nada que entregar. Proponer siempre
     * reinicia la confirmacion -- si la otra persona ya habia dicho que si a
     * otro lugar, ese si ya no vale.
     */
    @Transactional
    public TradeDTO proposeMeetup(Integer organizationId, Integer tradeId,
                                   String place, LocalDateTime at, String note) {
        TianguisStall mine = requireStall(organizationId);
        TianguisTrade trade = participantTrade(tradeId, mine.getId());

        if (trade.getStatus() != TradeStatus.HECHO) {
            throw new BadRequestException("Primero cierren el trueque; ya despues se ponen de acuerdo");
        }

        trade.setMeetPlace(place.trim());
        trade.setMeetAt(at);
        trade.setMeetNote(note == null || note.isBlank() ? null : note.trim());
        trade.setMeetByStallId(mine.getId());
        trade.setMeetConfirmed(false);

        return toTradeDTO(tradeRepository.save(trade), mine.getId(), itemsForTrade(trade));
    }

    /** Acepta la cita que propuso el otro. Nadie confirma su propia propuesta. */
    @Transactional
    public TradeDTO confirmMeetup(Integer organizationId, Integer tradeId) {
        TianguisStall mine = requireStall(organizationId);
        TianguisTrade trade = participantTrade(tradeId, mine.getId());

        if (trade.getMeetPlace() == null || trade.getMeetAt() == null) {
            throw new BadRequestException("Todavia nadie ha propuesto donde verse");
        }
        if (mine.getId().equals(trade.getMeetByStallId())) {
            throw new BadRequestException("Esa cita la propusiste tu: falta que la confirmen del otro lado");
        }

        trade.setMeetConfirmed(true);
        return toTradeDTO(tradeRepository.save(trade), mine.getId(), itemsForTrade(trade));
    }

    @Transactional
    public TradeDTO cancelTrade(Integer organizationId, Integer tradeId) {
        TianguisStall mine = requireStall(organizationId);
        TianguisTrade trade = participantTrade(tradeId, mine.getId());

        if (trade.getStatus() == TradeStatus.HECHO) {
            throw new BadRequestException("Ese trueque ya se cerro");
        }

        trade.setStatus(TradeStatus.CANCELADO);
        trade.setTsClosed(Timestamp.from(Instant.now()));
        return toTradeDTO(tradeRepository.save(trade), mine.getId(), itemsForTrade(trade));
    }

    /* ================= interno ================= */

    private void requireMutualInterest(Integer myStallId, TianguisListing myListing, TianguisListing theirListing) {
        boolean iWantTheirs = interestRepository
                .findByListingIdAndFromStallId(theirListing.getId(), myStallId).isPresent();
        boolean theyWantMine = interestRepository
                .findByListingIdAndFromStallId(myListing.getId(), theirListing.getStallId()).isPresent();

        if (!iWantTheirs || !theyWantMine) {
            throw new BadRequestException("Todavia no hay match: a las dos partes les tiene que latir algo");
        }
    }

    private void closeListing(TianguisListing listing) {
        listing.setTraded(true);
        listing.setActive(false);
        listingRepository.save(listing);
    }

    private TianguisStall getOrCreateStall(Integer organizationId) {
        return stallRepository.findByTsDeletedIsNullAndOrganizationId(organizationId)
                .orElseGet(() -> {
                    String name = organizationRepository.findById(organizationId)
                            .map(org -> org.getName())
                            .orElse("Mi puesto");
                    return stallRepository.save(TianguisStall.builder()
                            .organizationId(organizationId)
                            .name(name)
                            .open(false)
                            .build());
                });
    }

    private TianguisStall requireStall(Integer organizationId) {
        return stallRepository.findByTsDeletedIsNullAndOrganizationId(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Este closet todavia no tiene puesto"));
    }

    private TianguisListing activeListing(Integer listingId) {
        TianguisListing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResourceNotFoundException("Publicacion no encontrada"));
        if (!isOnDisplay(listing)) {
            throw new BadRequestException("Esa prenda ya no esta en el tianguis");
        }
        return listing;
    }

    private static boolean isOnDisplay(TianguisListing listing) {
        return listing != null && !listing.isDeleted() && listing.isActive() && !listing.isTraded();
    }

    /**
     * Publica sola la ropa que lleve mas de `autoPublishDays` sin usarse.
     * Solo corre si la persona prendio la opcion.
     */
    private void applyAutoPublish(Integer organizationId, TianguisStall stall) {
        Integer days = stall.getAutoPublishDays();
        if (days == null) return;

        Set<Integer> alreadyListed = listingRepository
                .findByTsDeletedIsNullAndStallIdOrderByIdDesc(stall.getId()).stream()
                .map(TianguisListing::getItemId)
                .collect(Collectors.toSet());

        analyticsService.unusedItems(organizationId, days).stream()
                .map(AnalyticsService.UnusedItem::itemId)
                .filter(itemId -> !alreadyListed.contains(itemId))
                .forEach(itemId -> listingRepository.save(TianguisListing.builder()
                        .stallId(stall.getId())
                        .itemId(itemId)
                        .active(true)
                        .build()));
    }

    private Item ownedItem(Integer organizationId, Integer itemId) {
        Item item = itemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Item " + itemId + " no encontrado"));
        if (item.isDeleted() || !item.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("Item " + itemId + " no encontrado");
        }
        return item;
    }

    private Map<Integer, Item> itemsById(Collection<Integer> itemIds) {
        if (itemIds.isEmpty()) return Map.of();
        return itemRepository.findAllById(new HashSet<>(itemIds)).stream()
                .filter(item -> !item.isDeleted())
                .collect(Collectors.toMap(Item::getId, Function.identity()));
    }

    private Map<Integer, TianguisListing> listingsById(Collection<Integer> listingIds) {
        if (listingIds.isEmpty()) return Map.of();
        return listingRepository.findAllById(new HashSet<>(listingIds)).stream()
                .collect(Collectors.toMap(TianguisListing::getId, Function.identity()));
    }

    private Set<Integer> myLikedListingIds(Integer stallId) {
        return interestRepository.findByFromStallId(stallId).stream()
                .map(TianguisInterest::getListingId)
                .collect(Collectors.toSet());
    }

    private Map<Integer, Long> interestCounts(List<TianguisListing> listings) {
        if (listings.isEmpty()) return Map.of();
        Set<Integer> ids = listings.stream().map(TianguisListing::getId).collect(Collectors.toSet());
        return interestRepository.countByListingIds(ids).stream()
                .collect(Collectors.toMap(
                        row -> ((Number) row[0]).intValue(),
                        row -> ((Number) row[1]).longValue()));
    }

    private List<ListingDTO> toListingDTOs(List<TianguisListing> listings, Map<Integer, Item> items, boolean likedByMe) {
        if (listings == null) return List.of();
        return listings.stream()
                .filter(listing -> items.containsKey(listing.getItemId()))
                .map(listing -> toListingDTO(listing, items.get(listing.getItemId()), 0, likedByMe))
                .toList();
    }

    private ListingDTO toListingDTO(TianguisListing listing, Item item, int interestCount, boolean likedByMe) {
        return new ListingDTO(
                listing.getId(),
                item.getId(),
                item.getName(),
                item.getBrand(),
                item.getCategory(),
                objectStorageService.getDownloadUrl(item.getPhotoKey()),
                listing.getNote(),
                listing.isActive(),
                listing.isTraded(),
                interestCount,
                likedByMe);
    }

    private StallDTO toStallDTO(TianguisStall stall) {
        int published = listingRepository
                .findByTsDeletedIsNullAndStallIdAndActiveIsTrueAndTradedIsFalse(stall.getId()).size();
        return new StallDTO(
                stall.getId(), stall.getName(), stall.getZone(), stall.getContact(), stall.hasLocation(),
                stall.isOpen(), stall.getAutoPublishDays(), published);
    }

    private List<TradeDTO> tradesWith(List<TianguisTrade> trades, Integer myStallId, Integer theirStallId,
                                       Map<Integer, Item> items) {
        return trades.stream()
                .filter(trade -> trade.getStallAId().equals(theirStallId) || trade.getStallBId().equals(theirStallId))
                .filter(trade -> trade.getStatus() != TradeStatus.CANCELADO)
                .map(trade -> toTradeDTO(trade, myStallId, items))
                .toList();
    }

    private Map<Integer, Item> itemsForTrade(TianguisTrade trade) {
        Map<Integer, TianguisListing> listings = listingsById(List.of(trade.getListingAId(), trade.getListingBId()));
        return itemsById(listings.values().stream().map(TianguisListing::getItemId).toList());
    }

    /** Lanza 404 si el trueque no existe o si no es de este puesto. */
    private TianguisTrade participantTrade(Integer tradeId, Integer myStallId) {
        TianguisTrade trade = tradeRepository.findById(tradeId)
                .orElseThrow(() -> new ResourceNotFoundException("Trueque no encontrado"));
        if (!myStallId.equals(trade.getStallAId()) && !myStallId.equals(trade.getStallBId())) {
            throw new ResourceNotFoundException("Trueque no encontrado");
        }
        return trade;
    }

    /** El mismo trueque se cuenta al reves segun de que lado del mostrador estes. */
    private TradeDTO toTradeDTO(TianguisTrade trade, Integer myStallId, Map<Integer, Item> items) {
        boolean iAmA = myStallId.equals(trade.getStallAId());
        Integer myListingId = iAmA ? trade.getListingAId() : trade.getListingBId();
        Integer theirListingId = iAmA ? trade.getListingBId() : trade.getListingAId();
        Integer theirStallId = iAmA ? trade.getStallBId() : trade.getStallAId();

        Map<Integer, TianguisListing> listings = listingsById(List.of(myListingId, theirListingId));
        return new TradeDTO(
                trade.getId(),
                myListingId,
                theirListingId,
                itemName(listings.get(myListingId), items),
                itemName(listings.get(theirListingId), items),
                iAmA ? trade.isConfirmedA() : trade.isConfirmedB(),
                iAmA ? trade.isConfirmedB() : trade.isConfirmedA(),
                trade.getStatus(),
                trade.getMeetPlace(),
                trade.getMeetAt(),
                trade.getMeetNote(),
                myStallId.equals(trade.getMeetByStallId()),
                trade.isMeetConfirmed(),
                // El contacto solo se revela con el trueque cerrado: antes de
                // eso no es asunto de nadie.
                trade.getStatus() == TradeStatus.HECHO ? contactOf(theirStallId) : null);
    }

    private String contactOf(Integer stallId) {
        return stallRepository.findById(stallId)
                .map(TianguisStall::getContact)
                .filter(contact -> contact != null && !contact.isBlank())
                .orElse(null);
    }

    private String itemName(TianguisListing listing, Map<Integer, Item> items) {
        if (listing == null) return "Prenda";
        Item item = items.get(listing.getItemId());
        if (item != null) return item.getName();
        return Optional.ofNullable(itemsById(List.of(listing.getItemId())).get(listing.getItemId()))
                .map(Item::getName)
                .orElse("Prenda");
    }

    /* ---------- ubicacion ---------- */

    /** Recorta a dos decimales: ~1 km, suficiente para "queda cerca". */
    private static Double coarse(Double value) {
        if (value == null) return null;
        return BigDecimal.valueOf(value)
                .setScale(TianguisStall.LOCATION_DECIMALS, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static boolean withinReach(TianguisStall mine, TianguisStall other) {
        Double distance = distanceKm(mine, other);
        // Sin ubicacion de alguno de los dos no hay como filtrar: se muestra
        // igual, porque un tianguis sin puestos no le sirve a nadie.
        return distance == null || distance <= MAX_DISTANCE_KM;
    }

    /** Haversine, redondeado a un decimal. Null si a alguno le falta ubicacion. */
    private static Double distanceKm(TianguisStall a, TianguisStall b) {
        if (!a.hasLocation() || !b.hasLocation()) return null;

        double dLat = Math.toRadians(b.getLat() - a.getLat());
        double dLng = Math.toRadians(b.getLng() - a.getLng());
        double lat1 = Math.toRadians(a.getLat());
        double lat2 = Math.toRadians(b.getLat());

        double h = Math.pow(Math.sin(dLat / 2), 2)
                + Math.pow(Math.sin(dLng / 2), 2) * Math.cos(lat1) * Math.cos(lat2);
        double km = 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
        return Math.round(km * 10) / 10.0;
    }
}
