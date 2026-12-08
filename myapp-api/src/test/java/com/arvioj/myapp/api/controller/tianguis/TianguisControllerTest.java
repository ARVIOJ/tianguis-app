package com.arvioj.myapp.api.controller.tianguis;

import com.arvioj.myapp.api.controller.tianguis.dto.PublishRequest;
import com.arvioj.myapp.api.repository.core.OrganizationMemberRepository;
import com.arvioj.myapp.api.service.core.OrganizationAccessService;
import com.arvioj.myapp.api.service.tianguis.TianguisService;
import com.arvioj.myapp.domain.entity.core.OrgRole;
import com.arvioj.myapp.domain.entity.core.OrganizationMember;
import com.arvioj.myapp.domain.entity.iam.User;
import com.arvioj.myapp.domain.exception.ForbiddenException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Quien solo puede ver se pasea por el pasillo, pero no mueve ropa.
 *
 * El rol se comprueba en el controller, antes de llamar al servicio, asi
 * que es ahi donde hay que probarlo. El OrganizationAccessService va de
 * verdad (solo con el repositorio simulado) para que lo que se pruebe sea
 * la regla completa: rol VIEWER -> excepcion -> el servicio ni se entera.
 */
@ExtendWith(MockitoExtension.class)
class TianguisControllerTest {

    private static final Integer CLOSET = 1;
    private static final String EMAIL = "mirona@example.com";

    @Mock private OrganizationMemberRepository memberRepository;
    @Mock private TianguisService tianguisService;

    private TianguisController controller;
    private User mirona;

    @BeforeEach
    void setUp() {
        controller = new TianguisController(tianguisService, new OrganizationAccessService(memberRepository));
        mirona = User.builder().email(EMAIL).build();
    }

    @Test
    @DisplayName("un VIEWER no puede publicar: eso mueve ropa que no es suya")
    void elViewerNoPublica() {
        soyMiembroCon(OrgRole.VIEWER);

        assertThatThrownBy(() -> controller.publish(CLOSET, new PublishRequest(42, null), mirona))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("solo lectura");

        verify(tianguisService, never()).publish(anyInt(), anyInt(), any());
    }

    @Test
    @DisplayName("un VIEWER tampoco levanta la mano")
    void elViewerNoDaMeLate() {
        soyMiembroCon(OrgRole.VIEWER);

        assertThatThrownBy(() -> controller.like(100, CLOSET, mirona))
                .isInstanceOf(ForbiddenException.class);

        verify(tianguisService, never()).like(anyInt(), anyInt());
    }

    @Test
    @DisplayName("un VIEWER si puede pasearse por el pasillo")
    void elViewerSiMira() {
        soyMiembroCon(OrgRole.VIEWER);

        assertThatCode(() -> controller.market(CLOSET, mirona)).doesNotThrowAnyException();

        verify(tianguisService).market(CLOSET);
    }

    @Test
    @DisplayName("un EDITOR si publica y si da 'me late'")
    void elEditorSiMueveRopa() {
        soyMiembroCon(OrgRole.EDITOR);

        assertThatCode(() -> controller.publish(CLOSET, new PublishRequest(42, "casi no la usé"), mirona))
                .doesNotThrowAnyException();
        assertThatCode(() -> controller.like(100, CLOSET, mirona)).doesNotThrowAnyException();

        verify(tianguisService).publish(CLOSET, 42, "casi no la usé");
        verify(tianguisService).like(CLOSET, 100);
    }

    private void soyMiembroCon(OrgRole role) {
        when(memberRepository.findByOrganizationIdAndEmailIgnoreCase(CLOSET, EMAIL))
                .thenReturn(Optional.of(OrganizationMember.builder()
                        .organizationId(CLOSET).email(EMAIL).role(role)
                        .build()));
    }
}
