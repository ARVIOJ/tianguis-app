import { Component } from '@angular/core';

/**
 * Los filtros SVG que convierten una foto en un recorte de papel.
 *
 * Se montan una sola vez en el shell (AppComponent). Cualquier <img> los usa
 * desde CSS con `filter: url(#vTorn1)` -- ver `.cutout--torn-*` en styles.scss.
 *
 * Cómo se rasga la orilla, paso por paso:
 *
 *   1. feMorphology engorda la silueta de la prenda: ese anillo de más es el
 *      margen de papel que sobra alrededor del recorte.
 *   2. feGaussianBlur + feColorMatrix redondean ese anillo (el truco "goo":
 *      difuminar y volver a endurecer el alfa). Sin este paso el ruido del
 *      siguiente filtro sale como pelusa en vez de como desgarre.
 *   3. feTurbulence + feDisplacementMap empujan la orilla con ruido, así deja
 *      de ser un contorno parejo y queda rasgada. El desplazamiento siempre
 *      es menor que el engorde del paso 1: si no, el papel se mete dentro de
 *      la prenda y por los huecos se asoma la sombra.
 *   4. feFlood + feComposite la pintan color papel.
 *   5. Una segunda turbulencia, en multiply, mete la fibra del periódico.
 *   6. feDropShadow levanta el papel del fondo y feMerge pone la foto encima.
 *
 * Son tres variantes con distinta `seed` y distinto tamaño de desgarre: así
 * dos recortes vecinos nunca se rasgan igual y la rejilla no se ve estampada.
 */
@Component({
  selector: 'app-paper-filters',
  standalone: true,
  template: `
    <svg class="paper-filters" aria-hidden="true" focusable="false" width="0" height="0">
      <defs>
        <!--
          Troquel de calcomanía: engorda la silueta y la pinta de blanco
          detrás del dibujo. Es el mismo primer paso del papel rasgado pero
          sin la turbulencia -- una calcomanía se corta con máquina, no se
          arranca a mano, y esa diferencia es la que distingue un sticker
          de un recorte cuando los dos están pegados en el mismo tapete.
        -->
        <filter
          id="vSticker"
          x="-25%"
          y="-25%"
          width="150%"
          height="150%"
          color-interpolation-filters="sRGB"
        >
          <feMorphology in="SourceAlpha" operator="dilate" radius="3.5" result="fat" />
          <feGaussianBlur in="fat" stdDeviation="1.4" result="soft" />
          <feColorMatrix
            in="soft"
            type="matrix"
            values="0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 18 -8"
            result="cut"
          />
          <feFlood flood-color="#f6f2e9" result="vinyl" />
          <feComposite in="vinyl" in2="cut" operator="in" result="border" />
          <feDropShadow
            in="border"
            dx="1"
            dy="3"
            stdDeviation="2.5"
            flood-color="#000000"
            flood-opacity="0.45"
            result="lifted"
          />
          <feMerge>
            <feMergeNode in="lifted" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>

        <filter
          id="vTorn1"
          x="-30%"
          y="-30%"
          width="160%"
          height="160%"
          color-interpolation-filters="sRGB"
        >
          <feMorphology in="SourceAlpha" operator="dilate" radius="10" result="fat" />
          <feGaussianBlur in="fat" stdDeviation="1.5" result="soft" />
          <feColorMatrix
            in="soft"
            type="matrix"
            values="0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 16 -7"
            result="goo"
          />
          <feTurbulence
            type="fractalNoise"
            baseFrequency="0.035 0.04"
            numOctaves="2"
            seed="7"
            result="noise"
          />
          <feDisplacementMap
            in="goo"
            in2="noise"
            scale="13"
            xChannelSelector="R"
            yChannelSelector="G"
            result="torn"
          />
          <feFlood flood-color="#ece5d6" result="ink" />
          <feComposite in="ink" in2="torn" operator="in" result="paper" />
          <feTurbulence type="fractalNoise" baseFrequency="0.4" numOctaves="2" seed="2" result="fiber" />
          <feColorMatrix
            in="fiber"
            type="matrix"
            values="0 0 0 0 0.72
                    0 0 0 0 0.69
                    0 0 0 0 0.62
                    0 0 0 0.18 0"
            result="fiberInk"
          />
          <feComposite in="fiberInk" in2="torn" operator="in" result="fiberMask" />
          <feBlend in="paper" in2="fiberMask" mode="multiply" result="grained" />
          <feDropShadow
            in="grained"
            dx="1"
            dy="4"
            stdDeviation="4"
            flood-color="#000000"
            flood-opacity="0.42"
            result="shadow"
          />
          <feMerge>
            <feMergeNode in="shadow" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>

        <filter
          id="vTorn2"
          x="-30%"
          y="-30%"
          width="160%"
          height="160%"
          color-interpolation-filters="sRGB"
        >
          <feMorphology in="SourceAlpha" operator="dilate" radius="9" result="fat" />
          <feGaussianBlur in="fat" stdDeviation="1.2" result="soft" />
          <feColorMatrix
            in="soft"
            type="matrix"
            values="0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 16 -7"
            result="goo"
          />
          <feTurbulence
            type="fractalNoise"
            baseFrequency="0.055 0.045"
            numOctaves="2"
            seed="23"
            result="noise"
          />
          <feDisplacementMap
            in="goo"
            in2="noise"
            scale="10"
            xChannelSelector="R"
            yChannelSelector="G"
            result="torn"
          />
          <feFlood flood-color="#e7dfcd" result="ink" />
          <feComposite in="ink" in2="torn" operator="in" result="paper" />
          <feTurbulence type="fractalNoise" baseFrequency="0.5" numOctaves="2" seed="41" result="fiber" />
          <feColorMatrix
            in="fiber"
            type="matrix"
            values="0 0 0 0 0.72
                    0 0 0 0 0.69
                    0 0 0 0 0.62
                    0 0 0 0.18 0"
            result="fiberInk"
          />
          <feComposite in="fiberInk" in2="torn" operator="in" result="fiberMask" />
          <feBlend in="paper" in2="fiberMask" mode="multiply" result="grained" />
          <feDropShadow
            in="grained"
            dx="-1"
            dy="5"
            stdDeviation="5"
            flood-color="#000000"
            flood-opacity="0.42"
            result="shadow"
          />
          <feMerge>
            <feMergeNode in="shadow" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>

        <filter
          id="vTorn3"
          x="-30%"
          y="-30%"
          width="160%"
          height="160%"
          color-interpolation-filters="sRGB"
        >
          <feMorphology in="SourceAlpha" operator="dilate" radius="11" result="fat" />
          <feGaussianBlur in="fat" stdDeviation="2" result="soft" />
          <feColorMatrix
            in="soft"
            type="matrix"
            values="0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 0 0
                    0 0 0 16 -7"
            result="goo"
          />
          <feTurbulence
            type="fractalNoise"
            baseFrequency="0.025 0.03"
            numOctaves="3"
            seed="88"
            result="noise"
          />
          <feDisplacementMap
            in="goo"
            in2="noise"
            scale="16"
            xChannelSelector="R"
            yChannelSelector="G"
            result="torn"
          />
          <feFlood flood-color="#f1ebde" result="ink" />
          <feComposite in="ink" in2="torn" operator="in" result="paper" />
          <feTurbulence type="fractalNoise" baseFrequency="0.35" numOctaves="2" seed="15" result="fiber" />
          <feColorMatrix
            in="fiber"
            type="matrix"
            values="0 0 0 0 0.72
                    0 0 0 0 0.69
                    0 0 0 0 0.62
                    0 0 0 0.2 0"
            result="fiberInk"
          />
          <feComposite in="fiberInk" in2="torn" operator="in" result="fiberMask" />
          <feBlend in="paper" in2="fiberMask" mode="multiply" result="grained" />
          <feDropShadow
            in="grained"
            dx="2"
            dy="3"
            stdDeviation="3"
            flood-color="#000000"
            flood-opacity="0.38"
            result="shadow"
          />
          <feMerge>
            <feMergeNode in="shadow" />
            <feMergeNode in="SourceGraphic" />
          </feMerge>
        </filter>
      </defs>
    </svg>
  `,
  styles: [
    `
      .paper-filters {
        position: absolute;
        width: 0;
        height: 0;
        overflow: hidden;
        pointer-events: none;
      }
    `,
  ],
})
export class PaperFiltersComponent {}
