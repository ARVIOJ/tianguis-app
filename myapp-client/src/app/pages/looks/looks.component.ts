import {
  Component,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PaperCutoutComponent } from '../../shared/paper-cutout/paper-cutout.component';
import {
  STICKER_KINDS,
  STICKER_LABELS,
  StickerComponent,
  StickerKind,
  isStickerKind,
} from '../../shared/sticker/sticker.component';
import { Item, ItemCategory, ItemService } from '@services/item.service';
import { CanvasPiece, CanvasStickerKind, Look, LookService } from '@services/look.service';

/**
 * Una pieza sobre el tapete, ya resuelta contra el clóset y lista para
 * pintarse. `uid` es local: el lienzo guardado no lo trae, pero hace falta
 * para seleccionar y arrastrar cuando hay dos tijeras iguales pegadas.
 */
interface BoardPiece {
  uid: number;
  kind: 'ITEM' | 'STICKER';
  itemId: number | null;
  sticker: StickerKind | null;
  x: number;
  y: number;
  rot: number;
  scale: number;
  z: number;
}

/**
 * La misma pieza con el nombre y la foto ya resueltos contra el clóset.
 * La resolución va aquí y no al abrir el look porque el clóset y los looks
 * se piden en paralelo: si los looks llegan primero, la prenda todavía no
 * existe y el recorte saldría en blanco para siempre.
 */
interface RenderPiece extends BoardPiece {
  name: string;
  photoUrl?: string;
}

interface DragState {
  uid: number;
  pointerId: number;
  startX: number;
  startY: number;
  originX: number;
  originY: number;
  matWidth: number;
  matHeight: number;
  moved: boolean;
}

/** Ancho base en % del tapete. `scale` multiplica esto. */
const ITEM_WIDTH = 20;
const STICKER_WIDTH = 9;
const MIN_SCALE = 0.35;
const MAX_SCALE = 2.6;

@Component({
  selector: 'app-looks',
  standalone: true,
  imports: [FormsModule, PaperCutoutComponent, StickerComponent],
  templateUrl: './looks.component.html',
  styleUrl: './looks.component.scss',
})
export class LooksComponent implements OnInit {
  private readonly lookService = inject(LookService);
  private readonly itemService = inject(ItemService);

  private readonly matRef = viewChild<ElementRef<HTMLElement>>('mat');

  readonly looks = signal<Look[]>([]);
  readonly closet = signal<Item[]>([]);
  readonly activeLookId = signal<number | null>(null);

  /** Lo que hay sobre el tapete ahora mismo, todavía sin guardar. */
  readonly pieces = signal<BoardPiece[]>([]);
  readonly selectedUid = signal<number | null>(null);
  readonly dirty = signal(false);
  readonly saving = signal(false);

  readonly creating = signal(false);
  readonly confirmingDeleteId = signal<number | null>(null);
  readonly wornJustNow = signal(false);
  newLookName = '';

  /** Qué muestra el cajón: las prendas del clóset o los adornos. */
  readonly drawer = signal<'prendas' | 'adornos'>('prendas');
  readonly trayFilter = signal<ItemCategory | ''>('');

  readonly categories: { value: ItemCategory; label: string }[] = [
    { value: 'ROPA', label: 'Ropa' },
    { value: 'MAQUILLAJE', label: 'Maquillaje' },
    { value: 'BROCHA', label: 'Brochas' },
    { value: 'FRAGANCIA', label: 'Fragancias' },
  ];

  readonly stickers = STICKER_KINDS;
  readonly stickerLabels = STICKER_LABELS;

  private drag: DragState | null = null;
  private nextUid = 1;

  readonly activeLook = computed(
    () => this.looks().find((look) => look.id === this.activeLookId()) ?? null,
  );

  private readonly closetById = computed(
    () => new Map(this.closet().map((item) => [item.id, item])),
  );

  /** Las piezas ordenadas por capa: el orden del DOM es el orden de apilado. */
  readonly boardPieces = computed<RenderPiece[]>(() => {
    const byId = this.closetById();
    return [...this.pieces()]
      .sort((a, b) => a.z - b.z)
      .map((piece) => {
        if (piece.kind === 'STICKER') {
          return { ...piece, name: piece.sticker ? STICKER_LABELS[piece.sticker] : 'Adorno' };
        }
        const item = piece.itemId != null ? byId.get(piece.itemId) : undefined;
        return { ...piece, name: item?.name ?? 'Pieza', photoUrl: item?.photoKey };
      });
  });

  readonly selected = computed(
    () => this.pieces().find((piece) => piece.uid === this.selectedUid()) ?? null,
  );

  /** El nombre que va en la etiqueta de la selección. */
  readonly selectedName = computed(
    () => this.boardPieces().find((piece) => piece.uid === this.selectedUid())?.name ?? '',
  );

  /** El cajón de prendas, filtrado por categoría. */
  readonly tray = computed(() => {
    const filter = this.trayFilter();
    return this.closet().filter((item) => !filter || item.category === filter);
  });

  /** ¿Esta prenda ya está pegada? El cajón la muestra apagada. */
  onBoard(itemId: number): boolean {
    return this.pieces().some((piece) => piece.kind === 'ITEM' && piece.itemId === itemId);
  }

  ngOnInit(): void {
    this.itemService.getAll().subscribe((res) => this.closet.set(res.data));
    this.reloadLooks(true);
  }

  /* ---------------- looks ---------------- */

  private reloadLooks(selectFirst = false): void {
    this.lookService.getAll().subscribe((res) => {
      this.looks.set(res.data);
      if (selectFirst && res.data.length && this.activeLookId() === null) {
        this.openLook(res.data[0]);
      }
    });
  }

  openLook(look: Look): void {
    this.activeLookId.set(look.id);
    this.selectedUid.set(null);
    this.confirmingDeleteId.set(null);
    this.dirty.set(false);

    const saved = look.canvas?.pieces;
    if (saved?.length) {
      this.pieces.set(saved.map((piece) => this.hydrate(piece)));
      this.dirty.set(false);
    } else {
      // Acomodo automático: es una propuesta, no algo guardado. Se marca
      // sucio para que el botón invite a conservarla.
      const scattered = this.scatter(look);
      this.pieces.set(scattered);
      this.dirty.set(scattered.length > 0);
    }
  }

  /** Convierte una pieza guardada en una pieza del tablero. */
  private hydrate(piece: CanvasPiece): BoardPiece {
    // Sin `kind` es una prenda: así eran los lienzos antes de los stickers.
    const sticker = typeof piece.sticker === 'string' ? piece.sticker.toLowerCase() : null;

    return {
      uid: this.nextUid++,
      kind: piece.kind === 'STICKER' ? 'STICKER' : 'ITEM',
      itemId: piece.itemId ?? null,
      sticker: isStickerKind(sticker) ? sticker : null,
      x: piece.x,
      y: piece.y,
      rot: piece.rot,
      scale: piece.scale,
      z: piece.z,
    };
  }

  /**
   * Un look guardado antes del tablero solo tiene la lista de items. En vez
   * de amontonarlos en una esquina, se reparten en diagonal con ángulos
   * distintos -- se ve armado a mano y ya es un punto de partida usable.
   */
  private scatter(look: Look): BoardPiece[] {
    return look.items.map((item, index) => ({
      uid: this.nextUid++,
      kind: 'ITEM' as const,
      itemId: item.id,
      sticker: null,
      x: 24 + ((index * 23) % 54),
      y: 26 + ((index * 31) % 46),
      rot: index % 2 === 0 ? -5 + (index % 3) * 3 : 4 - (index % 3) * 2,
      scale: 1,
      z: index + 1,
    }));
  }

  createLook(): void {
    const name = this.newLookName.trim();
    if (!name) return;

    this.lookService.create(name).subscribe((res) => {
      this.newLookName = '';
      this.creating.set(false);
      this.looks.update((looks) => [...looks, res.data]);
      this.openLook(res.data);
    });
  }

  /** Borrar un look tira todo el collage: se pide un segundo clic. */
  askDelete(look: Look): void {
    this.confirmingDeleteId.set(look.id);
  }

  deleteLook(look: Look): void {
    this.confirmingDeleteId.set(null);
    this.lookService.delete(look.id).subscribe(() => {
      const remaining = this.looks().filter((l) => l.id !== look.id);
      this.looks.set(remaining);
      if (this.activeLookId() === look.id) {
        this.activeLookId.set(null);
        this.pieces.set([]);
        if (remaining.length) this.openLook(remaining[0]);
      }
    });
  }

  save(): void {
    const lookId = this.activeLookId();
    if (lookId === null || this.saving()) return;

    this.saving.set(true);
    this.lookService.saveCanvas(lookId, this.pieces().map(toCanvasPiece)).subscribe({
      next: (res) => {
        this.saving.set(false);
        this.dirty.set(false);
        this.looks.update((looks) => looks.map((l) => (l.id === res.data.id ? res.data : l)));
      },
      error: () => this.saving.set(false),
    });
  }

  /** Registra el uso de hoy. El botón se queda en "Anotado" un momento:
   *  sin eso no hay forma de saber si el clic sirvió de algo. */
  logWear(): void {
    const lookId = this.activeLookId();
    if (lookId === null || this.wornJustNow()) return;

    this.lookService.logWear(lookId).subscribe(() => {
      this.wornJustNow.set(true);
      setTimeout(() => this.wornJustNow.set(false), 2200);
    });
  }

  rate(rating: number): void {
    const lookId = this.activeLookId();
    if (lookId === null) return;
    this.lookService.rate(lookId, rating).subscribe((res) => {
      this.looks.update((looks) => looks.map((l) => (l.id === res.data.id ? res.data : l)));
    });
  }

  /* ---------------- pegar en el tapete ---------------- */

  addItem(item: Item): void {
    if (this.activeLookId() === null || this.onBoard(item.id)) return;
    this.stick({ kind: 'ITEM', itemId: item.id, sticker: null });
  }

  addSticker(kind: StickerKind): void {
    if (this.activeLookId() === null) return;
    this.stick({ kind: 'STICKER', itemId: null, sticker: kind });
  }

  private stick(base: Pick<BoardPiece, 'kind' | 'itemId' | 'sticker'>): void {
    const count = this.pieces().length;
    const piece: BoardPiece = {
      ...base,
      uid: this.nextUid++,
      // Cae cerca del centro, corrido un poco en cada vuelta para que dos
      // piezas seguidas no queden exactamente encima.
      x: 46 + ((count * 7) % 18) - 6,
      y: 44 + ((count * 11) % 20) - 8,
      rot: count % 2 === 0 ? -4 : 3,
      scale: 1,
      z: this.topZ() + 1,
    };

    this.pieces.update((pieces) => [...pieces, piece]);
    this.selectedUid.set(piece.uid);
    this.dirty.set(true);
  }

  removeSelected(): void {
    const uid = this.selectedUid();
    if (uid === null) return;
    this.pieces.update((pieces) => pieces.filter((piece) => piece.uid !== uid));
    this.selectedUid.set(null);
    this.dirty.set(true);
  }

  /** Duplica el adorno seleccionado: tres tachuelas se pegan más rápido así. */
  duplicateSelected(): void {
    const piece = this.selected();
    if (!piece || piece.kind !== 'STICKER') return;

    const copy: BoardPiece = {
      ...piece,
      uid: this.nextUid++,
      x: clamp(piece.x + 5, -8, 108),
      y: clamp(piece.y + 5, -8, 108),
      rot: piece.rot + 7,
      z: this.topZ() + 1,
    };
    this.pieces.update((pieces) => [...pieces, copy]);
    this.selectedUid.set(copy.uid);
    this.dirty.set(true);
  }

  clearSelection(): void {
    this.selectedUid.set(null);
  }

  rotate(delta: number): void {
    this.mutateSelected((piece) => ({
      ...piece,
      rot: Math.max(-180, Math.min(180, piece.rot + delta)),
    }));
  }

  resize(factor: number): void {
    this.mutateSelected((piece) => ({
      ...piece,
      scale: Math.max(MIN_SCALE, Math.min(MAX_SCALE, +(piece.scale * factor).toFixed(3))),
    }));
  }

  bringToFront(): void {
    const top = this.topZ();
    this.mutateSelected((piece) => ({ ...piece, z: top + 1 }));
  }

  sendToBack(): void {
    const bottom = Math.min(...this.pieces().map((piece) => piece.z), 1);
    this.mutateSelected((piece) => ({ ...piece, z: bottom - 1 }));
  }

  widthPercent(piece: BoardPiece): number {
    return (piece.kind === 'STICKER' ? STICKER_WIDTH : ITEM_WIDTH) * piece.scale;
  }

  /* ---------------- arrastre ---------------- */

  onPointerDown(event: PointerEvent, piece: BoardPiece): void {
    // Solo botón principal: el derecho abre el menú del navegador.
    if (event.button !== 0) return;

    const mat = this.matRef()?.nativeElement.getBoundingClientRect();
    if (!mat) return;

    // No debe llegar al tapete: ese pointerdown deselecciona.
    event.stopPropagation();
    event.preventDefault();
    this.selectedUid.set(piece.uid);
    this.matRef()?.nativeElement.focus();
    this.drag = {
      uid: piece.uid,
      pointerId: event.pointerId,
      startX: event.clientX,
      startY: event.clientY,
      originX: piece.x,
      originY: piece.y,
      matWidth: mat.width,
      matHeight: mat.height,
      moved: false,
    };
    (event.target as Element).setPointerCapture(event.pointerId);
  }

  onPointerMove(event: PointerEvent): void {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;

    const dx = ((event.clientX - drag.startX) / drag.matWidth) * 100;
    const dy = ((event.clientY - drag.startY) / drag.matHeight) * 100;
    drag.moved = true;

    this.pieces.update((pieces) =>
      pieces.map((piece) =>
        piece.uid === drag.uid
          ? {
              ...piece,
              // Se deja salir un poco del borde: en un collage de verdad las
              // piezas se pasan de la hoja.
              x: clamp(drag.originX + dx, -8, 108),
              y: clamp(drag.originY + dy, -8, 108),
            }
          : piece,
      ),
    );
  }

  onPointerUp(event: PointerEvent): void {
    const drag = this.drag;
    if (!drag || drag.pointerId !== event.pointerId) return;
    this.drag = null;
    // Un clic sin movimiento solo selecciona: no ensucia el look.
    if (drag.moved) this.dirty.set(true);
  }

  /* ---------------- teclado ---------------- */

  onBoardKeydown(event: KeyboardEvent): void {
    if (this.selectedUid() === null) return;

    const step = event.shiftKey ? 5 : 1;
    switch (event.key) {
      case 'ArrowLeft':
        this.nudge(-step, 0);
        break;
      case 'ArrowRight':
        this.nudge(step, 0);
        break;
      case 'ArrowUp':
        this.nudge(0, -step);
        break;
      case 'ArrowDown':
        this.nudge(0, step);
        break;
      case 'Delete':
      case 'Backspace':
        this.removeSelected();
        break;
      case '[':
        this.rotate(-5);
        break;
      case ']':
        this.rotate(5);
        break;
      case 'Escape':
        this.clearSelection();
        return;
      default:
        return;
    }
    event.preventDefault();
  }

  private nudge(dx: number, dy: number): void {
    this.mutateSelected((piece) => ({
      ...piece,
      x: clamp(piece.x + dx, -8, 108),
      y: clamp(piece.y + dy, -8, 108),
    }));
  }

  private topZ(): number {
    return Math.max(0, ...this.pieces().map((piece) => piece.z));
  }

  private mutateSelected(change: (piece: BoardPiece) => BoardPiece): void {
    const uid = this.selectedUid();
    if (uid === null) return;
    this.pieces.update((pieces) =>
      pieces.map((piece) => (piece.uid === uid ? change(piece) : piece)),
    );
    this.dirty.set(true);
  }
}

/** Quita el `uid` local y devuelve el sticker al formato del backend. */
function toCanvasPiece(piece: BoardPiece): CanvasPiece {
  return {
    kind: piece.kind,
    itemId: piece.kind === 'ITEM' ? piece.itemId : null,
    sticker: piece.sticker ? (piece.sticker.toUpperCase() as CanvasStickerKind) : null,
    x: round(piece.x),
    y: round(piece.y),
    rot: round(piece.rot),
    scale: round(piece.scale),
    z: piece.z,
  };
}

function round(value: number): number {
  return Math.round(value * 100) / 100;
}

function clamp(value: number, min: number, max: number): number {
  return Math.max(min, Math.min(max, value));
}
