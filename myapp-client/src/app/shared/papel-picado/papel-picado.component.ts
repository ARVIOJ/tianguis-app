import { Component, computed, input } from '@angular/core';

interface Banderin {
  src: string;
  /** Posición horizontal en % del ancho del contenedor. */
  left: number;
  /** Cuánto baja respecto a los extremos, en % del alto. */
  top: number;
  /** Inclinación heredada de la comba de la cuerda. */
  rot: number;
}

/** Cuántos diseños distintos hay recortados en public/img/tianguis. */
const DISENOS = 8;

/**
 * La guirnalda de papel picado.
 *
 * Antes era una sola foto estirada: se veía bien a un ancho y mal a los
 * demás, y la comba de la cuerda quedaba siempre igual. Ahora los ocho
 * banderines son piezas sueltas y la guirnalda se arma aquí, así que se
 * puede repetir, alargar y cambiar de comba sin volver a tocar imágenes.
 *
 * Las posiciones salen de una parábola, que es a lo que se parece una
 * cuerda colgada en distancias cortas. La inclinación de cada banderín es
 * la pendiente de esa curva en su punto, amortiguada: el papel va pegado a
 * la cuerda, pero pesa y tiende a enderezarse.
 */
@Component({
  selector: 'app-papel-picado',
  standalone: true,
  template: `
    <div class="guirnalda" role="presentation" [style.padding-bottom.%]="alto()">
      <svg class="cuerda" [attr.viewBox]="'0 0 100 ' + alto()" preserveAspectRatio="none">
        <path [attr.d]="cuerda()" fill="none" stroke="currentColor" stroke-width="0.35" />
      </svg>

      @for (b of banderines(); track $index) {
        <img
          class="banderin"
          [src]="b.src"
          [style.left.%]="b.left"
          [style.top.%]="b.top"
          [style.width.%]="ancho()"
          [style.transform]="'translateX(-50%) rotate(' + b.rot + 'deg)'"
          alt=""
          loading="lazy"
          draggable="false"
        />
      }
    </div>
  `,
  styles: [
    `
      :host {
        display: block;
        position: relative;
      }

      /* El alto lo calcula el componente (padding-bottom en línea): tiene
         que caber la comba de la cuerda MÁS el banderín colgando. Ponerlo
         a mano aquí hacía que los banderines se desbordaran sobre el
         título en cuanto se tocaba la comba. */
      .guirnalda {
        position: relative;
        width: 100%;
        color: rgba(244, 239, 228, 0.35);
      }

      .cuerda {
        position: absolute;
        inset: 0;
        width: 100%;
        height: 100%;
        overflow: visible;
      }

      .banderin {
        position: absolute;
        transform-origin: 50% 0;
        filter: drop-shadow(0 4px 6px rgba(0, 0, 0, 0.45));
      }
    `,
  ],
})
export class PapelPicadoComponent {
  /** Cuántos banderines se cuelgan. Se repiten los diseños si son más de 8. */
  readonly cuantos = input(9);
  /** Qué tanto cuelga la cuerda, en % del ancho del contenedor. */
  readonly comba = input(7);
  /** Ancho de cada banderín, en % del ancho del contenedor. */
  readonly ancho = input(11);

  /**
   * Alto total en % del ancho: la cuerda baja `comba` y de ahí cuelga el
   * banderín, que es casi cuadrado. Sale de aquí y no del CSS para que
   * cambiar la comba no se lleve entre las patas al título de abajo.
   */
  protected readonly alto = computed(() => 1 + this.comba() + this.ancho() * 1.02 + 1);

  /** Parábola: 0 en los extremos, `comba` en medio. */
  private sag(t: number): number {
    return 4 * this.comba() * t * (1 - t);
  }

  protected readonly cuerda = computed(() => {
    // Una cuadrática con el control al doble de la comba pasa justo por
    // el punto medio que usan los banderines.
    const c = this.comba() * 2;
    return `M 0 1 Q 50 ${1 + c} 100 1`;
  });

  protected readonly banderines = computed<Banderin[]>(() => {
    const n = Math.max(2, this.cuantos());
    const alto = this.alto();
    // Medio banderín de margen: si no, los de los extremos se parten contra
    // el borde del contenedor.
    const margen = this.ancho() / 2;
    const util = 100 - margen * 2;

    return Array.from({ length: n }, (_, i) => {
      const t = i / (n - 1);
      // La pendiente de la parábola en t, normalizada al viewBox.
      const pendiente = (4 * this.comba() * (1 - 2 * t)) / 100;
      return {
        src: `/img/tianguis/banderin-${(i % DISENOS) + 1}.webp`,
        left: margen + t * util,
        top: ((1 + this.sag(t)) / alto) * 100,
        // Amortiguada a la mitad: el papel pesa y no sigue la cuerda del todo.
        rot: -Math.atan(pendiente) * (180 / Math.PI) * 0.5,
      };
    });
  });
}
