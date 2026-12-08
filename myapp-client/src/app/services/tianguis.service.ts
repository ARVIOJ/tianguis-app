import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ItemCategory } from '@services/item.service';

export type TradeStatus = 'PENDIENTE' | 'HECHO' | 'CANCELADO';

/** Mi puesto. El backend nunca devuelve coordenadas, solo si ya hay una guardada. */
export interface Stall {
  id: number;
  name: string;
  zone?: string;
  /** WhatsApp, Instagram o correo. Solo lo ve quien ya cerró un trueque contigo. */
  contact?: string | null;
  hasLocation: boolean;
  open: boolean;
  autoPublishDays?: number | null;
  publishedCount: number;
}

export interface Listing {
  id: number;
  itemId: number;
  name: string;
  brand?: string;
  category: ItemCategory;
  photoUrl?: string;
  note?: string;
  active: boolean;
  traded: boolean;
  interestCount: number;
  likedByMe: boolean;
}

export interface MarketStall {
  id: number;
  name: string;
  zone?: string;
  distanceKm?: number | null;
  listings: Listing[];
}

export interface Trade {
  id: number;
  myListingId: number;
  theirListingId: number;
  myItemName: string;
  theirItemName: string;
  confirmedByMe: boolean;
  confirmedByThem: boolean;
  status: TradeStatus;

  /* ---------- la cita ---------- */
  meetPlace?: string | null;
  /** ISO local sin zona: las dos personas están en la misma ciudad. */
  meetAt?: string | null;
  meetNote?: string | null;
  /** true si la última propuesta la hice yo: entonces falta que confirmen. */
  meetProposedByMe: boolean;
  meetConfirmed: boolean;
  /** Cómo contactar a la otra persona. Null mientras el trueque no cierre. */
  theirContact?: string | null;
}

export interface Match {
  stallId: number;
  stallName: string;
  zone?: string;
  distanceKm?: number | null;
  /** Prendas suyas que a mí me laten. */
  theirs: Listing[];
  /** Prendas mías que a esa persona le laten. */
  mine: Listing[];
  trades: Trade[];
}

export interface Suggestion {
  itemId: number;
  name: string;
  brand?: string;
  category: ItemCategory;
  photoUrl?: string;
  lastWorn?: string | null;
  daysIdle?: number | null;
}

export interface StallSettings {
  name?: string;
  zone?: string;
  contact?: string;
  lat?: number;
  lng?: number;
  open?: boolean;
  autoPublishDays?: number;
}

@Injectable({ providedIn: 'root' })
export class TianguisService {
  private readonly base = `${environment.baseService}/tianguis`;

  constructor(private http: HttpClient) {}

  /* ---------- mi puesto ---------- */

  myStall(): Observable<{ data: Stall }> {
    return this.http.get<{ data: Stall }>(`${this.base}/stall`);
  }

  updateStall(settings: StallSettings): Observable<{ data: Stall }> {
    return this.http.patch<{ data: Stall }>(`${this.base}/stall`, settings);
  }

  forgetLocation(): Observable<{ data: Stall }> {
    return this.http.delete<{ data: Stall }>(`${this.base}/stall/location`);
  }

  stopAutoPublish(): Observable<{ data: Stall }> {
    return this.http.delete<{ data: Stall }>(`${this.base}/stall/auto-publish`);
  }

  myListings(): Observable<{ data: Listing[] }> {
    return this.http.get<{ data: Listing[] }>(`${this.base}/listings`);
  }

  suggestions(days = 90): Observable<{ data: Suggestion[] }> {
    return this.http.get<{ data: Suggestion[] }>(`${this.base}/suggestions?days=${days}`);
  }

  publish(itemId: number, note?: string): Observable<{ data: Listing }> {
    return this.http.post<{ data: Listing }>(`${this.base}/listings`, { itemId, note });
  }

  unpublish(listingId: number): Observable<unknown> {
    return this.http.delete(`${this.base}/listings/${listingId}`);
  }

  /* ---------- el pasillo ---------- */

  market(): Observable<{ data: MarketStall[] }> {
    return this.http.get<{ data: MarketStall[] }>(`${this.base}/market`);
  }

  like(listingId: number): Observable<unknown> {
    return this.http.post(`${this.base}/listings/${listingId}/like`, {});
  }

  unlike(listingId: number): Observable<unknown> {
    return this.http.delete(`${this.base}/listings/${listingId}/like`);
  }

  /* ---------- trueques ---------- */

  matches(): Observable<{ data: Match[] }> {
    return this.http.get<{ data: Match[] }>(`${this.base}/matches`);
  }

  proposeTrade(myListingId: number, theirListingId: number): Observable<{ data: Trade }> {
    return this.http.post<{ data: Trade }>(`${this.base}/trades`, { myListingId, theirListingId });
  }

  /**
   * Propone dónde y cuándo entregarse las prendas. Cada propuesta reinicia
   * la confirmación: si la otra persona ya había dicho que sí a otro lugar,
   * ese sí deja de valer.
   */
  proposeMeetup(
    tradeId: number,
    meetup: { place: string; at: string; note?: string },
  ): Observable<{ data: Trade }> {
    return this.http.post<{ data: Trade }>(`${this.base}/trades/${tradeId}/meetup`, meetup);
  }

  confirmMeetup(tradeId: number): Observable<{ data: Trade }> {
    return this.http.post<{ data: Trade }>(`${this.base}/trades/${tradeId}/meetup/confirm`, {});
  }

  cancelTrade(tradeId: number): Observable<{ data: Trade }> {
    return this.http.delete<{ data: Trade }>(`${this.base}/trades/${tradeId}`);
  }

  /**
   * Pide la ubicación al navegador y la recorta a dos decimales (~1 km)
   * **antes** de que salga del dispositivo. El backend la vuelve a recortar,
   * pero recortar aquí significa que la coordenada exacta nunca viaja.
   */
  currentCoarseLocation(): Promise<{ lat: number; lng: number }> {
    return new Promise((resolve, reject) => {
      if (!navigator.geolocation) {
        reject(new Error('Este navegador no puede darnos la ubicación'));
        return;
      }
      navigator.geolocation.getCurrentPosition(
        (position) =>
          resolve({
            lat: Math.round(position.coords.latitude * 100) / 100,
            lng: Math.round(position.coords.longitude * 100) / 100,
          }),
        (error) => reject(error),
        { enableHighAccuracy: false, timeout: 10000, maximumAge: 300000 },
      );
    });
  }
}
