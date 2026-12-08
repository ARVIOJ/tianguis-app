import { Component, input } from '@angular/core';

/** Los stickers que se pueden pegar en el tapete. */
export const STICKER_KINDS = [
  'tijeras',
  'carrete',
  'alfiler',
  'boton',
  'cinta',
  'gancho',
  'etiqueta',
  'polaroid',
  'chincheta',
  'estrella',
  'corazon',
  'flor',
] as const;

export type StickerKind = (typeof STICKER_KINDS)[number];

export const STICKER_LABELS: Record<StickerKind, string> = {
  tijeras: 'Tijeras',
  carrete: 'Carrete de hilo',
  alfiler: 'Seguro',
  boton: 'Botón',
  cinta: 'Cinta métrica',
  gancho: 'Gancho',
  etiqueta: 'Etiqueta',
  polaroid: 'Polaroid',
  chincheta: 'Tachuela',
  estrella: 'Estrella',
  corazon: 'Corazón',
  flor: 'Cempasúchil',
};

export function isStickerKind(value: unknown): value is StickerKind {
  return typeof value === 'string' && (STICKER_KINDS as readonly string[]).includes(value);
}

/**
 * Los adornos del tapete: tijeras, carretes, tachuelas, un cempasúchil.
 *
 * Son objetos de mesa de costura, no iconos de interfaz -- por eso van
 * dibujados como calcomanías de vinil (color plano, sombra corta) y el
 * filtro `#vSticker` les pone el borde blanco troquelado que tiene una
 * calcomanía de verdad. Van en SVG y no en imágenes para que escalen sin
 * pixelearse y no metan binarios al repo.
 */
@Component({
  selector: 'app-sticker',
  standalone: true,
  template: `
    <svg
      class="sticker"
      viewBox="0 0 100 100"
      [attr.aria-label]="label()"
      [attr.role]="label() ? 'img' : 'presentation'"
      xmlns="http://www.w3.org/2000/svg"
    >
      @switch (kind()) {
        @case ('tijeras') {
          <g>
            <path d="M22 18 L60 62 L74 78" stroke="#b9bec6" stroke-width="9" fill="none" stroke-linecap="round" />
            <path d="M78 18 L40 62 L26 78" stroke="#cfd4da" stroke-width="9" fill="none" stroke-linecap="round" />
            <circle cx="30" cy="84" r="12" fill="none" stroke="#d8402f" stroke-width="8" />
            <circle cx="70" cy="84" r="12" fill="none" stroke="#d8402f" stroke-width="8" />
            <circle cx="50" cy="60" r="5" fill="#8b9099" />
          </g>
        }
        @case ('carrete') {
          <g>
            <rect x="20" y="16" width="60" height="10" rx="4" fill="#8a6a45" />
            <rect x="20" y="76" width="60" height="10" rx="4" fill="#8a6a45" />
            <rect x="30" y="26" width="40" height="50" fill="#e4007c" />
            <path d="M30 34 H70 M30 44 H70 M30 54 H70 M30 64 H70" stroke="#b8006a" stroke-width="3" />
            <path d="M70 40 Q88 46 84 66" stroke="#e4007c" stroke-width="4" fill="none" stroke-linecap="round" />
          </g>
        }
        @case ('alfiler') {
          <g>
            <path
              d="M26 30 Q18 50 26 70 Q34 86 60 84 L80 82"
              stroke="#c2c8d0"
              stroke-width="8"
              fill="none"
              stroke-linecap="round"
            />
            <path d="M32 42 L80 66" stroke="#e2e7ec" stroke-width="6" stroke-linecap="round" />
            <path d="M74 58 L88 72 L78 88 Z" fill="#9aa1aa" />
            <circle cx="27" cy="34" r="7" fill="#8b9099" />
          </g>
        }
        @case ('boton') {
          <g>
            <circle cx="50" cy="52" r="34" fill="#c9a96a" />
            <circle cx="50" cy="52" r="26" fill="none" stroke="#a8894e" stroke-width="3" />
            <circle cx="40" cy="42" r="5" fill="#7d6435" />
            <circle cx="60" cy="42" r="5" fill="#7d6435" />
            <circle cx="40" cy="62" r="5" fill="#7d6435" />
            <circle cx="60" cy="62" r="5" fill="#7d6435" />
          </g>
        }
        @case ('cinta') {
          <g>
            <path d="M8 40 Q50 20 92 40 L92 62 Q50 42 8 62 Z" fill="#f0b429" />
            <path
              d="M20 36 v10 M32 33 v12 M44 31 v14 M56 31 v14 M68 33 v12 M80 36 v10"
              stroke="#8a6410"
              stroke-width="3"
            />
            <text x="50" y="60" font-family="Archivo, sans-serif" font-size="13" font-weight="700" fill="#8a6410" text-anchor="middle">
              90
            </text>
          </g>
        }
        @case ('gancho') {
          <g>
            <path d="M50 18 Q62 22 58 34" stroke="#c2c8d0" stroke-width="6" fill="none" stroke-linecap="round" />
            <path d="M50 34 L14 72 Q10 80 20 80 L80 80 Q90 80 86 72 Z" fill="none" stroke="#c2c8d0" stroke-width="7" stroke-linejoin="round" />
          </g>
        }
        @case ('etiqueta') {
          <g>
            <path d="M18 40 L58 14 L88 60 L48 86 Z" fill="#ece5d6" />
            <circle cx="34" cy="40" r="7" fill="#14110d" />
            <path d="M34 40 Q20 20 6 14" stroke="#a89c8a" stroke-width="4" fill="none" stroke-linecap="round" />
            <text
              x="60"
              y="60"
              font-family="Anton, sans-serif"
              font-size="26"
              fill="#d8402f"
              text-anchor="middle"
              transform="rotate(33 60 60)"
            >
              $
            </text>
          </g>
        }
        @case ('polaroid') {
          <g>
            <rect x="16" y="12" width="68" height="80" rx="2" fill="#f6f2e9" />
            <rect x="23" y="19" width="54" height="52" fill="#2b3d52" />
            <path d="M23 60 L40 44 L52 56 L64 46 L77 60 v11 H23 Z" fill="#4d6b7d" />
            <circle cx="63" cy="31" r="6" fill="#c9a96a" />
            <path d="M31 82 H58" stroke="#b9ac91" stroke-width="3" stroke-linecap="round" />
          </g>
        }
        @case ('chincheta') {
          <g>
            <path d="M50 78 L50 96" stroke="#8b9099" stroke-width="4" stroke-linecap="round" />
            <ellipse cx="50" cy="48" rx="30" ry="28" fill="#d8402f" />
            <ellipse cx="41" cy="38" rx="10" ry="8" fill="#ea7a6d" />
            <rect x="38" y="70" width="24" height="10" rx="4" fill="#a72d20" />
          </g>
        }
        @case ('estrella') {
          <path
            d="M50 10 L61 38 L91 40 L68 59 L76 88 L50 72 L24 88 L32 59 L9 40 L39 38 Z"
            fill="#f0b429"
          />
        }
        @case ('corazon') {
          <path
            d="M50 86 C10 58 14 26 34 20 C44 17 50 26 50 32 C50 26 56 17 66 20 C86 26 90 58 50 86 Z"
            fill="#e4007c"
          />
        }
        @case ('flor') {
          <g>
            @for (petal of petals; track petal) {
              <ellipse
                cx="50"
                cy="26"
                rx="11"
                ry="20"
                fill="#f0872a"
                [attr.transform]="'rotate(' + petal + ' 50 52)'"
              />
            }
            <circle cx="50" cy="52" r="14" fill="#c95a14" />
            <circle cx="50" cy="52" r="7" fill="#8a3c08" />
          </g>
        }
      }
    </svg>
  `,
  styles: [
    `
      :host {
        display: block;
        width: 100%;
        /* El SVG es cuadrado: sin esto, dentro del tapete (alto automático)
           la calcomanía colapsa a cero de alto. */
        aspect-ratio: 1;
        pointer-events: none;
      }

      .sticker {
        display: block;
        width: 100%;
        height: 100%;
        /* El borde blanco troquelado, igual que una calcomanía de verdad */
        filter: url(#vSticker);
        overflow: visible;
      }
    `,
  ],
})
export class StickerComponent {
  readonly kind = input.required<StickerKind>();
  /** Vacío = decorativo; con texto se anuncia a lectores de pantalla. */
  readonly label = input('');

  /** El cempasúchil son ocho pétalos girados alrededor del centro. */
  protected readonly petals = [0, 45, 90, 135, 180, 225, 270, 315];
}
