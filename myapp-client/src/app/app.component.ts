import { DOCUMENT } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { PaperFiltersComponent } from './shared/paper-filters/paper-filters.component';
import { AuthService } from '@services/auth.service';
import { ClosetContextService } from '@services/closet-context.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, PaperFiltersComponent, FormsModule],
  template: `
    <!-- Los filtros que rasgan las orillas viven aquí: se declaran una vez
         y cualquier <img> de la app los usa desde CSS. -->
    <app-paper-filters />

    @if (showNav()) {
      <nav class="nav">
        <span class="nav-brand">Vestidor <small>Clóset</small></span>
        <a class="nav-link" routerLink="/items" routerLinkActive="active">Clóset</a>
        <a class="nav-link" routerLink="/looks" routerLinkActive="active">Looks</a>
        <a class="nav-link" routerLink="/analytics" routerLinkActive="active">Analítica</a>
        <a class="nav-link nav-link--tianguis" routerLink="/tianguis" routerLinkActive="active">
          Tianguis
        </a>

        @if (closetContext.organizations().length > 0) {
          <select
            class="nav-closet-select"
            [ngModel]="closetContext.currentClosetId()"
            (ngModelChange)="closetContext.select($event)"
          >
            @for (org of closetContext.organizations(); track org.id) {
              <option [value]="org.id">{{ org.name }}</option>
            }
          </select>
        }
        <a class="nav-link" routerLink="/closet-settings" routerLinkActive="active">Compartir</a>

        <span class="nav-spacer"></span>
        <a class="nav-logout" href="#" (click)="logout($event)">Cerrar sesión</a>
      </nav>
    }

    <router-outlet />
  `,
})
export class AppComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly closetContext = inject(ClosetContextService);

  /** `router.url` todavía es '/' cuando se construye el shell, así que el
   *  primer valor se toma del navegador: si no, el cintillo parpadea encima
   *  del login antes de la primera navegación. */
  private readonly url = signal(inject(DOCUMENT).location.pathname);

  /** El login ocupa la pantalla completa: ahí el cintillo estorba. */
  readonly showNav = computed(() => !this.url().startsWith('/login'));

  constructor() {
    this.router.events
      .pipe(filter((event): event is NavigationEnd => event instanceof NavigationEnd))
      .subscribe((event) => this.url.set(event.urlAfterRedirects));
  }

  logout(event: Event): void {
    event.preventDefault();
    this.authService.logout();
    this.closetContext.clear();
    this.router.navigateByUrl('/login');
  }
}
