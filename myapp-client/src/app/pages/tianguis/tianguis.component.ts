import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PaperCutoutComponent } from '../../shared/paper-cutout/paper-cutout.component';
import { PapelPicadoComponent } from '../../shared/papel-picado/papel-picado.component';
import {
  Listing,
  MarketStall,
  Match,
  Stall,
  Suggestion,
  Trade,
  TianguisService,
} from '@services/tianguis.service';

type Tab = 'pasillo' | 'puesto' | 'trueques';

/** Lo que el usuario lleva elegido para armar un trueque con cierto puesto. */
interface TradePick {
  mine: number | null;
  theirs: number | null;
}

@Component({
  selector: 'app-tianguis',
  standalone: true,
  imports: [FormsModule, PaperCutoutComponent, PapelPicadoComponent],
  templateUrl: './tianguis.component.html',
  styleUrl: './tianguis.component.scss',
})
export class TianguisComponent implements OnInit {
  private readonly tianguis = inject(TianguisService);

  readonly tab = signal<Tab>('pasillo');

  readonly stall = signal<Stall | null>(null);
  readonly market = signal<MarketStall[]>([]);
  readonly listings = signal<Listing[]>([]);
  readonly suggestions = signal<Suggestion[]>([]);
  readonly matches = signal<Match[]>([]);

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly locating = signal(false);

  /** Formulario del puesto. */
  stallName = '';
  stallZone = '';
  stallContact = '';
  autoDays: number | null = null;
  suggestionDays = 90;

  /** El trueque cuyo formulario de cita está abierto. */
  readonly editingMeetup = signal<number | null>(null);
  meetPlace = '';
  meetAt = '';
  meetNote = '';

  /** Selección de prendas para proponer un trueque, por puesto. */
  private readonly picks = signal<Record<number, TradePick>>({});

  readonly matchCount = computed(() => this.matches().length);

  /** Los toldos alternan color para que dos puestos vecinos no se confundan. */
  readonly awningPalettes = ['rosa', 'azul', 'verde', 'amarillo'];

  ngOnInit(): void {
    this.loadStall();
    this.loadMarket();
    this.loadMatches();
  }

  go(tab: Tab): void {
    this.tab.set(tab);
    if (tab === 'puesto') {
      this.loadListings();
      this.loadSuggestions();
    }
    if (tab === 'pasillo') this.loadMarket();
    if (tab === 'trueques') this.loadMatches();
  }

  awning(index: number): string {
    return this.awningPalettes[index % this.awningPalettes.length];
  }

  /* ---------------- mi puesto ---------------- */

  private loadStall(): void {
    this.tianguis.myStall().subscribe({
      next: (res) => {
        this.applyStall(res.data);
        this.loading.set(false);
      },
      error: () => {
        this.error.set('No pudimos abrir tu puesto. Intenta de nuevo.');
        this.loading.set(false);
      },
    });
  }

  private applyStall(stall: Stall): void {
    this.stall.set(stall);
    this.stallName = stall.name;
    this.stallZone = stall.zone ?? '';
    this.stallContact = stall.contact ?? '';
    this.autoDays = stall.autoPublishDays ?? null;
  }

  loadListings(): void {
    this.tianguis.myListings().subscribe((res) => this.listings.set(res.data));
  }

  loadSuggestions(): void {
    this.tianguis.suggestions(this.suggestionDays).subscribe((res) => this.suggestions.set(res.data));
  }

  saveStall(): void {
    this.error.set(null);
    this.tianguis
      .updateStall({
        name: this.stallName.trim(),
        zone: this.stallZone.trim(),
        contact: this.stallContact.trim(),
      })
      .subscribe({
        next: (res) => this.applyStall(res.data),
        error: () => this.error.set('No se pudo guardar el puesto.'),
      });
  }

  toggleOpen(): void {
    const stall = this.stall();
    if (!stall) return;
    this.tianguis.updateStall({ open: !stall.open }).subscribe((res) => this.applyStall(res.data));
  }

  /** La ubicación solo se pide cuando la persona lo pide: nunca al cargar. */
  async useMyLocation(): Promise<void> {
    this.error.set(null);
    this.locating.set(true);
    try {
      const { lat, lng } = await this.tianguis.currentCoarseLocation();
      this.tianguis.updateStall({ lat, lng }).subscribe({
        next: (res) => {
          this.applyStall(res.data);
          this.locating.set(false);
          this.loadMarket();
        },
        error: () => {
          this.error.set('No se pudo guardar la ubicación.');
          this.locating.set(false);
        },
      });
    } catch {
      this.error.set('No nos diste permiso de ubicación, o el navegador no pudo obtenerla.');
      this.locating.set(false);
    }
  }

  forgetLocation(): void {
    this.tianguis.forgetLocation().subscribe((res) => this.applyStall(res.data));
  }

  setAutoPublish(): void {
    const days = this.autoDays;
    if (!days || days < 1) return;
    this.tianguis.updateStall({ autoPublishDays: days }).subscribe((res) => {
      this.applyStall(res.data);
      this.loadListings();
      this.loadSuggestions();
    });
  }

  stopAutoPublish(): void {
    this.tianguis.stopAutoPublish().subscribe((res) => {
      this.applyStall(res.data);
      this.autoDays = null;
    });
  }

  publish(suggestion: Suggestion): void {
    this.tianguis.publish(suggestion.itemId).subscribe(() => {
      this.suggestions.update((list) => list.filter((s) => s.itemId !== suggestion.itemId));
      this.loadListings();
      this.loadStall();
    });
  }

  unpublish(listing: Listing): void {
    this.tianguis.unpublish(listing.id).subscribe(() => {
      this.loadListings();
      this.loadSuggestions();
      this.loadStall();
    });
  }

  /* ---------------- el pasillo ---------------- */

  loadMarket(): void {
    this.tianguis.market().subscribe({
      next: (res) => this.market.set(res.data),
      // Sin puesto propio todavía no hay pasillo que mirar: se queda vacío.
      error: () => this.market.set([]),
    });
  }

  toggleLike(stall: MarketStall, listing: Listing): void {
    const request = listing.likedByMe
      ? this.tianguis.unlike(listing.id)
      : this.tianguis.like(listing.id);

    request.subscribe(() => {
      // Se pinta al momento y se confirma con el servidor en la siguiente
      // vuelta: esperar el round-trip para colorear un corazón se siente mal.
      this.market.update((stalls) =>
        stalls.map((s) =>
          s.id !== stall.id
            ? s
            : {
                ...s,
                listings: s.listings.map((l) =>
                  l.id === listing.id
                    ? {
                        ...l,
                        likedByMe: !listing.likedByMe,
                        interestCount: l.interestCount + (listing.likedByMe ? -1 : 1),
                      }
                    : l,
                ),
              },
        ),
      );
      this.loadMatches();
    });
  }

  /* ---------------- trueques ---------------- */

  loadMatches(): void {
    this.tianguis.matches().subscribe({
      next: (res) => this.matches.set(res.data),
      error: () => this.matches.set([]),
    });
  }

  pick(stallId: number): TradePick {
    return this.picks()[stallId] ?? { mine: null, theirs: null };
  }

  choose(stallId: number, side: 'mine' | 'theirs', listingId: number): void {
    const current = this.pick(stallId);
    const next: TradePick = { ...current, [side]: current[side] === listingId ? null : listingId };
    this.picks.update((all) => ({ ...all, [stallId]: next }));
  }

  canPropose(stallId: number): boolean {
    const pick = this.pick(stallId);
    return pick.mine !== null && pick.theirs !== null;
  }

  propose(stallId: number): void {
    const pick = this.pick(stallId);
    if (pick.mine === null || pick.theirs === null) return;

    this.error.set(null);
    this.tianguis.proposeTrade(pick.mine, pick.theirs).subscribe({
      next: () => {
        this.picks.update((all) => ({ ...all, [stallId]: { mine: null, theirs: null } }));
        this.loadMatches();
        this.loadListings();
      },
      error: (err) =>
        this.error.set(err?.error?.message ?? 'No se pudo proponer el trueque.'),
    });
  }

  confirmTrade(myListingId: number, theirListingId: number): void {
    this.tianguis.proposeTrade(myListingId, theirListingId).subscribe(() => {
      this.loadMatches();
      this.loadListings();
      this.loadMarket();
    });
  }

  cancelTrade(tradeId: number): void {
    this.tianguis.cancelTrade(tradeId).subscribe(() => this.loadMatches());
  }

  /* ---------------- la cita ---------------- */

  /** Abre el formulario, precargado con lo que ya se haya propuesto. */
  editMeetup(trade: Trade): void {
    this.editingMeetup.set(trade.id);
    this.meetPlace = trade.meetPlace ?? '';
    // `datetime-local` quiere "YYYY-MM-DDTHH:mm" y el backend manda segundos.
    this.meetAt = trade.meetAt ? trade.meetAt.slice(0, 16) : '';
    this.meetNote = trade.meetNote ?? '';
  }

  closeMeetup(): void {
    this.editingMeetup.set(null);
  }

  get canProposeMeetup(): boolean {
    return this.meetPlace.trim().length > 0 && this.meetAt.length > 0;
  }

  proposeMeetup(trade: Trade): void {
    if (!this.canProposeMeetup) return;

    this.error.set(null);
    this.tianguis
      .proposeMeetup(trade.id, {
        place: this.meetPlace.trim(),
        at: this.meetAt.length === 16 ? `${this.meetAt}:00` : this.meetAt,
        note: this.meetNote.trim() || undefined,
      })
      .subscribe({
        next: () => {
          this.editingMeetup.set(null);
          this.loadMatches();
        },
        error: (err) => this.error.set(err?.error?.message ?? 'No se pudo proponer la cita.'),
      });
  }

  confirmMeetup(trade: Trade): void {
    this.error.set(null);
    this.tianguis.confirmMeetup(trade.id).subscribe({
      next: () => this.loadMatches(),
      error: (err) => this.error.set(err?.error?.message ?? 'No se pudo confirmar la cita.'),
    });
  }

  /** "vie 12 de sep, 5:30 p.m." — se lee mejor que un ISO. */
  meetLabel(trade: Trade): string {
    if (!trade.meetAt) return '';
    const date = new Date(trade.meetAt);
    if (Number.isNaN(date.getTime())) return trade.meetAt;
    return date.toLocaleString('es-MX', {
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      hour: 'numeric',
      minute: '2-digit',
    });
  }

  /* ---------------- textos ---------------- */

  distanceLabel(km: number | null | undefined): string {
    if (km === null || km === undefined) return 'Rumbo no dicho';
    if (km < 1) return 'A unas calles';
    return `A ${km} km`;
  }

  idleLabel(suggestion: Suggestion): string {
    if (suggestion.daysIdle == null) return 'Nunca la has registrado';
    return `${suggestion.daysIdle} días sin salir`;
  }
}
