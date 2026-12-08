package com.arvioj.myapp.api.service.tianguis;

import com.arvioj.myapp.api.controller.tianguis.dto.MarketStallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.MatchDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.StallDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.TradeDTO;
import com.arvioj.myapp.api.controller.tianguis.dto.UpdateStallRequest;
import com.arvioj.myapp.api.repository.core.OrganizationRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisInterestRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisListingRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisStallRepository;
import com.arvioj.myapp.api.repository.tianguis.TianguisTradeRepository;
import com.arvioj.myapp.api.service.closet.AnalyticsService;
import com.arvioj.myapp.api.service.storage.ObjectStorageService;
import com.arvioj.myapp.domain.entity.closet.Item;
import com.arvioj.myapp.domain.entity.closet.ItemCategory;
import com.arvioj.myapp.domain.entity.tianguis.TianguisInterest;
import com.arvioj.myapp.domain.entity.tianguis.TianguisListing;
import com.arvioj.myapp.domain.entity.tianguis.TianguisStall;
import com.arvioj.myapp.domain.entity.tianguis.TianguisTrade;
import com.arvioj.myapp.domain.entity.tianguis.TradeStatus;
import com.arvioj.myapp.domain.exception.BadRequestException;
import com.arvioj.myapp.api.repository.closet.ItemRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Las reglas del tianguis, cada una por su lado.
 *
 * Son pruebas de unidad con repositorios simulados a proposito: lo que se
 * esta probando no es que Hibernate sepa guardar, sino las decisiones de
 * negocio -- cuando hay match, cuando un trueque queda hecho, cuando se
 * revela un contacto. Esas viven enteras en el servicio.
 *
 * El reparto es siempre el mismo: yo soy el closet 1 con el puesto 10, y
 * la otra persona es el closet 2 con el puesto 20. Importa que 10 < 20,
 * porque el trueque ordena los dos lados por id (stallA es el menor) para
 * que las dos partes escriban la misma fila.
 */
@ExtendWith(MockitoExtension.class)
class TianguisServiceTest {

    private static final Integer MI_CLOSET = 1;
    private static final Integer SU_CLOSET = 2;
    private static final Integer MI_PUESTO = 10;
    private static final Integer SU_PUESTO = 20;

    private static final Integer MI_PRENDA = 200;
    private static final Integer SU_PRENDA = 100;
    private static final Integer MI_ITEM = 2000;
    private static final Integer SU_ITEM = 1000;

    @Mock private TianguisStallRepository stallRepository;
    @Mock private TianguisListingRepository listingRepository;
    @Mock private TianguisInterestRepository interestRepository;
    @Mock private TianguisTradeRepository tradeRepository;
    @Mock private ItemRepository itemRepository;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private AnalyticsService analyticsService;
    @Mock private ObjectStorageService objectStorageService;

    @InjectMocks private TianguisService service;

    /* ================= match ================= */

    @Test
    @DisplayName("el match sale de dos 'me late' cruzados, y se deshace al quitar uno")
    void matchCruzadoYSuDeshacer() {
        TianguisStall miPuesto = puesto(MI_PUESTO, MI_CLOSET, "Mi puesto");
        TianguisStall suPuesto = puesto(SU_PUESTO, SU_CLOSET, "Ropero de Ana");
        TianguisListing suPrenda = prenda(SU_PRENDA, SU_PUESTO, SU_ITEM);
        TianguisListing miPrenda = prenda(MI_PRENDA, MI_PUESTO, MI_ITEM);

        // Lo que a ellos les late de lo mio vive en una lista mutable: quitarle
        // el interes a media prueba es exactamente lo que hace un "ya no me late".
        List<TianguisInterest> lesLateLoMio = new ArrayList<>(List.of(meLate(MI_PRENDA, SU_PUESTO)));

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET)).thenReturn(Optional.of(miPuesto));
        when(interestRepository.findByFromStallId(MI_PUESTO)).thenReturn(List.of(meLate(SU_PRENDA, MI_PUESTO)));
        when(interestRepository.findReceivedByStall(MI_PUESTO)).thenReturn(lesLateLoMio);
        when(listingRepository.findAllById(Set.of(SU_PRENDA))).thenReturn(List.of(suPrenda));
        when(listingRepository.findAllById(Set.of(MI_PRENDA))).thenReturn(List.of(miPrenda));
        when(itemRepository.findAllById(Set.of(SU_ITEM, MI_ITEM)))
                .thenReturn(List.of(item(SU_ITEM, SU_CLOSET, "Falda de mezclilla"),
                        item(MI_ITEM, MI_CLOSET, "Tenis blancos")));
        when(stallRepository.findByIdIn(Set.of(SU_PUESTO))).thenReturn(List.of(suPuesto));
        when(tradeRepository.findByStallAIdOrStallBId(MI_PUESTO, MI_PUESTO)).thenReturn(List.of());

        List<MatchDTO> conMatch = service.matches(MI_CLOSET);

        assertThat(conMatch).singleElement().satisfies(match -> {
            assertThat(match.stallId()).isEqualTo(SU_PUESTO);
            assertThat(match.stallName()).isEqualTo("Ropero de Ana");
            assertThat(match.theirs()).extracting(listing -> listing.name())
                    .containsExactly("Falda de mezclilla");
            assertThat(match.mine()).extracting(listing -> listing.name())
                    .containsExactly("Tenis blancos");
        });

        // La otra persona se arrepiente: ya no le late nada mio.
        lesLateLoMio.clear();

        assertThat(service.matches(MI_CLOSET))
                .as("sin interes de los dos lados no queda match que mostrar")
                .isEmpty();
    }

    /* ================= trueque ================= */

    @Test
    @DisplayName("el trueque queda HECHO solo cuando los dos confirman")
    void elTruequeNecesitaLasDosConfirmaciones() {
        TianguisStall miPuesto = puesto(MI_PUESTO, MI_CLOSET, "Mi puesto");
        TianguisStall suPuesto = puesto(SU_PUESTO, SU_CLOSET, "Ropero de Ana");
        TianguisListing miPrenda = prenda(MI_PRENDA, MI_PUESTO, MI_ITEM);
        TianguisListing suPrenda = prenda(SU_PRENDA, SU_PUESTO, SU_ITEM);

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET)).thenReturn(Optional.of(miPuesto));
        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(SU_CLOSET)).thenReturn(Optional.of(suPuesto));
        when(listingRepository.findById(MI_PRENDA)).thenReturn(Optional.of(miPrenda));
        when(listingRepository.findById(SU_PRENDA)).thenReturn(Optional.of(suPrenda));
        hayInteresCruzado();
        conPrendasYItemsDelTrueque(miPrenda, suPrenda);

        // El trueque se guarda una vez y se vuelve a leer desde la otra orilla:
        // los dos lados tienen que caer en la misma fila.
        List<TianguisTrade> guardado = new ArrayList<>();
        when(tradeRepository.findByListingAIdAndListingBId(MI_PRENDA, SU_PRENDA))
                .thenAnswer(invocation -> guardado.stream().findFirst());
        when(tradeRepository.save(any())).thenAnswer(invocation -> {
            TianguisTrade trade = invocation.getArgument(0);
            trade.setId(7);
            guardado.clear();
            guardado.add(trade);
            return trade;
        });

        TradeDTO conMiPalabra = service.proposeTrade(MI_CLOSET, MI_PRENDA, SU_PRENDA);

        assertThat(conMiPalabra.status()).isEqualTo(TradeStatus.PENDIENTE);
        assertThat(conMiPalabra.confirmedByMe()).isTrue();
        assertThat(conMiPalabra.confirmedByThem()).isFalse();
        assertThat(miPrenda.isTraded())
                .as("con una sola confirmacion las prendas siguen en el mantel")
                .isFalse();
        assertThat(suPrenda.isTraded()).isFalse();

        // Ahora confirma la otra persona, que ve el trueque al reves.
        TradeDTO cerrado = service.proposeTrade(SU_CLOSET, SU_PRENDA, MI_PRENDA);

        assertThat(cerrado.status()).isEqualTo(TradeStatus.HECHO);
        assertThat(cerrado.confirmedByMe()).isTrue();
        assertThat(cerrado.confirmedByThem()).isTrue();
        assertThat(miPrenda.isTraded())
                .as("al cerrarse el trueque las dos prendas salen del tianguis")
                .isTrue();
        assertThat(miPrenda.isActive()).isFalse();
        assertThat(suPrenda.isTraded()).isTrue();
        assertThat(suPrenda.isActive()).isFalse();
    }

    /* ================= la cita ================= */

    @Test
    @DisplayName("nadie confirma su propia cita, y proponer de nuevo reinicia la confirmacion")
    void laCitaLaConfirmaElOtroLado() {
        TianguisTrade trade = truequeHecho();

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET))
                .thenReturn(Optional.of(puesto(MI_PUESTO, MI_CLOSET, "Mi puesto")));
        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(SU_CLOSET))
                .thenReturn(Optional.of(puesto(SU_PUESTO, SU_CLOSET, "Ropero de Ana")));
        when(tradeRepository.findById(7)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        conPrendasYItemsDelTrueque(prenda(MI_PRENDA, MI_PUESTO, MI_ITEM), prenda(SU_PRENDA, SU_PUESTO, SU_ITEM));

        LocalDateTime sabado = LocalDateTime.of(2027, 1, 9, 12, 30);
        TradeDTO propuesta = service.proposeMeetup(MI_CLOSET, 7, "  Metro Zapata  ", sabado, "  afuera  ");

        assertThat(propuesta.meetPlace()).isEqualTo("Metro Zapata");
        assertThat(propuesta.meetNote()).isEqualTo("afuera");
        assertThat(propuesta.meetProposedByMe()).isTrue();
        assertThat(propuesta.meetConfirmed()).isFalse();

        assertThatThrownBy(() -> service.confirmMeetup(MI_CLOSET, 7))
                .as("la cita la propuse yo: me toca esperar")
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("propusiste");

        TradeDTO confirmada = service.confirmMeetup(SU_CLOSET, 7);
        assertThat(confirmada.meetConfirmed()).isTrue();
        assertThat(confirmada.meetProposedByMe())
                .as("desde el otro lado la propuesta no es suya")
                .isFalse();

        // Cambiar de lugar tira la confirmacion anterior: ese "si" era para
        // el Metro Zapata, no para el Parque Hundido.
        TradeDTO reagendada = service.proposeMeetup(
                SU_CLOSET, 7, "Parque Hundido", sabado.plusDays(1), null);

        assertThat(reagendada.meetPlace()).isEqualTo("Parque Hundido");
        assertThat(reagendada.meetNote()).isNull();
        assertThat(reagendada.meetConfirmed()).isFalse();
        assertThat(trade.getMeetByStallId()).isEqualTo(SU_PUESTO);
    }

    @Test
    @DisplayName("no se puede quedar de verse antes de cerrar el trueque")
    void sinTruequeCerradoNoHayCita() {
        TianguisTrade pendiente = truequeHecho();
        pendiente.setStatus(TradeStatus.PENDIENTE);
        pendiente.setConfirmedB(false);

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET))
                .thenReturn(Optional.of(puesto(MI_PUESTO, MI_CLOSET, "Mi puesto")));
        when(tradeRepository.findById(7)).thenReturn(Optional.of(pendiente));

        assertThatThrownBy(() -> service.proposeMeetup(
                MI_CLOSET, 7, "Metro Zapata", LocalDateTime.of(2027, 1, 9, 12, 30), null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Primero cierren el trueque");
    }

    /* ================= el contacto ================= */

    @Test
    @DisplayName("el contacto no viaja mientras el trueque no este HECHO")
    void elContactoNoViajaConTruequePendiente() {
        TianguisStall miPuesto = puesto(MI_PUESTO, MI_CLOSET, "Mi puesto");
        TianguisListing miPrenda = prenda(MI_PRENDA, MI_PUESTO, MI_ITEM);
        TianguisListing suPrenda = prenda(SU_PRENDA, SU_PUESTO, SU_ITEM);

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET)).thenReturn(Optional.of(miPuesto));
        when(listingRepository.findById(MI_PRENDA)).thenReturn(Optional.of(miPrenda));
        when(listingRepository.findById(SU_PRENDA)).thenReturn(Optional.of(suPrenda));
        hayInteresCruzado();
        conPrendasYItemsDelTrueque(miPrenda, suPrenda);
        when(tradeRepository.findByListingAIdAndListingBId(MI_PRENDA, SU_PRENDA)).thenReturn(Optional.empty());
        when(tradeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        TradeDTO pendiente = service.proposeTrade(MI_CLOSET, MI_PRENDA, SU_PRENDA);

        assertThat(pendiente.status()).isEqualTo(TradeStatus.PENDIENTE);
        assertThat(pendiente.theirContact()).isNull();
        verify(stallRepository, never()).findById(any());
    }

    @Test
    @DisplayName("el contacto aparece cuando el trueque ya quedo HECHO")
    void elContactoApareceConElTruequeHecho() {
        TianguisTrade trade = truequeHecho();
        TianguisStall suPuesto = puesto(SU_PUESTO, SU_CLOSET, "Ropero de Ana");
        suPuesto.setContact("WhatsApp 55 1234 5678");

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET))
                .thenReturn(Optional.of(puesto(MI_PUESTO, MI_CLOSET, "Mi puesto")));
        when(stallRepository.findById(SU_PUESTO)).thenReturn(Optional.of(suPuesto));
        when(tradeRepository.findById(7)).thenReturn(Optional.of(trade));
        when(tradeRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        conPrendasYItemsDelTrueque(prenda(MI_PRENDA, MI_PUESTO, MI_ITEM), prenda(SU_PRENDA, SU_PUESTO, SU_ITEM));

        TradeDTO conCita = service.proposeMeetup(
                MI_CLOSET, 7, "Metro Zapata", LocalDateTime.of(2027, 1, 9, 12, 30), null);

        assertThat(conCita.status()).isEqualTo(TradeStatus.HECHO);
        assertThat(conCita.theirContact()).isEqualTo("WhatsApp 55 1234 5678");
    }

    /* ================= ubicacion ================= */

    @Test
    @DisplayName("la ubicacion se recorta a dos decimales antes de guardarla")
    void laUbicacionSeRecortaEnElServidor() {
        TianguisStall miPuesto = puesto(MI_PUESTO, MI_CLOSET, "Mi puesto");

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET)).thenReturn(Optional.of(miPuesto));
        when(stallRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(listingRepository.findByTsDeletedIsNullAndStallIdAndActiveIsTrueAndTradedIsFalse(MI_PUESTO))
                .thenReturn(List.of());

        // Coordenadas finas, como las entrega el navegador sin recortar.
        StallDTO guardado = service.updateStall(MI_CLOSET, new UpdateStallRequest(
                null, "Coyoacan", null, 19.432608, -99.133209, null, null));

        ArgumentCaptor<TianguisStall> captor = ArgumentCaptor.forClass(TianguisStall.class);
        verify(stallRepository).save(captor.capture());

        assertThat(captor.getValue().getLat())
                .as("dos decimales son ~1 km: suficiente para 'queda cerca'")
                .isEqualTo(19.43);
        assertThat(captor.getValue().getLng()).isEqualTo(-99.13);
        assertThat(guardado.hasLocation()).isTrue();
    }

    @Test
    @DisplayName("la API devuelve distancias, nunca coordenadas")
    void laApiSoloDevuelveDistancias() {
        TianguisStall miPuesto = puesto(MI_PUESTO, MI_CLOSET, "Mi puesto");
        miPuesto.setLat(19.43);
        miPuesto.setLng(-99.13);
        TianguisStall suPuesto = puesto(SU_PUESTO, SU_CLOSET, "Ropero de Ana");
        suPuesto.setLat(19.50);
        suPuesto.setLng(-99.13);
        TianguisListing suPrenda = prenda(SU_PRENDA, SU_PUESTO, SU_ITEM);

        when(stallRepository.findByTsDeletedIsNullAndOrganizationId(MI_CLOSET)).thenReturn(Optional.of(miPuesto));
        when(stallRepository.findByTsDeletedIsNullAndOpenIsTrueAndIdNot(MI_PUESTO)).thenReturn(List.of(suPuesto));
        when(listingRepository.findByTsDeletedIsNullAndStallIdInAndActiveIsTrueAndTradedIsFalse(List.of(SU_PUESTO)))
                .thenReturn(List.of(suPrenda));
        when(itemRepository.findAllById(Set.of(SU_ITEM)))
                .thenReturn(List.of(item(SU_ITEM, SU_CLOSET, "Falda de mezclilla")));
        when(interestRepository.findByFromStallId(MI_PUESTO)).thenReturn(List.of());
        when(interestRepository.countByListingIds(Set.of(SU_PRENDA))).thenReturn(List.of());

        List<MarketStallDTO> pasillo = service.market(MI_CLOSET);

        assertThat(pasillo).singleElement().satisfies(stall ->
                assertThat(stall.distanceKm())
                        .as("0.07 grados de latitud son ~7.8 km, redondeados a un decimal")
                        .isEqualTo(7.8));

        // La garantia de verdad es estructural: si el DTO no tiene donde
        // meter las coordenadas, no hay descuido que las filtre.
        assertThat(camposDe(MarketStallDTO.class)).doesNotContain("lat", "lng");
        assertThat(camposDe(StallDTO.class)).doesNotContain("lat", "lng");
    }

    /* ================= utilerias ================= */

    /** El interes cruzado que `proposeTrade` exige antes de dejar pasar nada. */
    private void hayInteresCruzado() {
        when(interestRepository.findByListingIdAndFromStallId(SU_PRENDA, MI_PUESTO))
                .thenReturn(Optional.of(meLate(SU_PRENDA, MI_PUESTO)));
        when(interestRepository.findByListingIdAndFromStallId(MI_PRENDA, SU_PUESTO))
                .thenReturn(Optional.of(meLate(MI_PRENDA, SU_PUESTO)));
    }

    /** Lo que el servicio relee para armar el TradeDTO. */
    private void conPrendasYItemsDelTrueque(TianguisListing miPrenda, TianguisListing suPrenda) {
        when(listingRepository.findAllById(Set.of(MI_PRENDA, SU_PRENDA)))
                .thenReturn(List.of(miPrenda, suPrenda));
        when(itemRepository.findAllById(Set.of(MI_ITEM, SU_ITEM)))
                .thenReturn(List.of(item(MI_ITEM, MI_CLOSET, "Tenis blancos"),
                        item(SU_ITEM, SU_CLOSET, "Falda de mezclilla")));
    }

    private static TianguisTrade truequeHecho() {
        return TianguisTrade.builder()
                .id(7)
                .stallAId(MI_PUESTO).listingAId(MI_PRENDA)
                .stallBId(SU_PUESTO).listingBId(SU_PRENDA)
                .confirmedA(true).confirmedB(true)
                .status(TradeStatus.HECHO)
                .build();
    }

    private static TianguisStall puesto(Integer id, Integer closetId, String nombre) {
        return TianguisStall.builder()
                .id(id).organizationId(closetId).name(nombre).open(true)
                .build();
    }

    private static TianguisListing prenda(Integer id, Integer puestoId, Integer itemId) {
        return TianguisListing.builder()
                .id(id).stallId(puestoId).itemId(itemId).active(true).traded(false)
                .build();
    }

    private static TianguisInterest meLate(Integer prendaId, Integer desdePuesto) {
        return TianguisInterest.builder().listingId(prendaId).fromStallId(desdePuesto).build();
    }

    private static Item item(Integer id, Integer closetId, String nombre) {
        return Item.builder()
                .id(id).organizationId(closetId).name(nombre).category(ItemCategory.ROPA)
                .build();
    }

    private static List<String> camposDe(Class<?> record) {
        return java.util.Arrays.stream(record.getRecordComponents())
                .map(RecordComponent::getName)
                .toList();
    }
}
