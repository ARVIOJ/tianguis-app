import { Component, computed, input, signal } from '@angular/core';

/**
 * Una prenda como recorte de papel: la foto sin fondo, con la orilla
 * rasgada que dibuja el filtro SVG de <app-paper-filters>.
 *
 * Si la foto todavía tiene fondo el filtro igual funciona -- rasga el
 * rectángulo entero, que es justo como se ve una hoja arrancada de una
 * revista. Por eso no hace falta distinguir los dos casos aquí.
 */
@Component({
  selector: 'app-paper-cutout',
  standalone: true,
  template: `
    @if (src() && !failed()) {
      <img
        [class]="'cutout cutout--torn-' + variantIndex()"
        [src]="src()"
        [alt]="alt()"
        loading="lazy"
        draggable="false"
        (error)="failed.set(true)"
      />
    } @else {
      <span class="cutout-fallback" aria-hidden="true">{{ initial() }}</span>
      <span class="sr-only">{{ alt() }}</span>
    }

    @if (tape()) {
      <span class="tape tape--tl"></span>
      <span class="tape tape--tr"></span>
    }
  `,
  styles: [
    `
      :host {
        position: relative;
        display: grid;
        place-items: center;
        width: 100%;
        height: 100%;
      }

      .cutout-fallback {
        display: grid;
        place-items: center;
        width: 78%;
        aspect-ratio: 3 / 4;
        background: var(--paper-warm);
        color: #8c8272;
        font-family: var(--font-display);
        font-size: 2.6rem;
        box-shadow: var(--lift-1);
        /* mismo lenguaje: una hoja en blanco, rasgada a mano */
        clip-path: polygon(
          2% 3%, 40% 0%, 72% 4%, 100% 1%, 97% 34%, 100% 68%, 98% 97%,
          63% 100%, 31% 96%, 3% 99%, 0% 61%, 4% 33%
        );
      }
    `,
  ],
})
export class PaperCutoutComponent {
  /** URL de la foto. Si viene vacía se dibuja una hoja en blanco con la inicial. */
  readonly src = input<string | null | undefined>(null);
  readonly alt = input('');
  /** Pega el recorte con dos tiras de cinta. */
  readonly tape = input(false);
  /** Un número estable (el id del item) para repartir las tres variantes de rasgado. */
  readonly seed = input(0);

  protected readonly failed = signal(false);

  protected readonly variantIndex = computed(() => (Math.abs(this.seed()) % 3) + 1);

  protected readonly initial = computed(() => this.alt().trim().charAt(0).toUpperCase() || '·');
}
