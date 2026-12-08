import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';
import { ItemCategory } from '@services/item.service';

/** Un item visto desde un look: solo lo que el tablero necesita para dibujarlo. */
export interface LookItem {
  id: number;
  name: string;
  category: ItemCategory;
  photoUrl?: string;
}

export type CanvasPieceKind = 'ITEM' | 'STICKER';

/** Los adornos del tapete viajan en mayúsculas; el componente los dibuja en minúsculas. */
export type CanvasStickerKind =
  | 'TIJERAS'
  | 'CARRETE'
  | 'ALFILER'
  | 'BOTON'
  | 'CINTA'
  | 'GANCHO'
  | 'ETIQUETA'
  | 'POLAROID'
  | 'CHINCHETA'
  | 'ESTRELLA'
  | 'CORAZON'
  | 'FLOR';

/**
 * Dónde quedó pegado un recorte -- o un sticker -- sobre el tapete.
 * x/y son porcentajes del tapete medidos al centro de la pieza, así que el
 * look se ve igual en cualquier pantalla.
 *
 * `kind` puede faltar en lienzos guardados antes de que existieran los
 * stickers: si no viene, es una prenda.
 */
export interface CanvasPiece {
  kind?: CanvasPieceKind;
  itemId?: number | null;
  sticker?: CanvasStickerKind | null;
  x: number;
  y: number;
  rot: number;
  scale: number;
  z: number;
}

export interface Look {
  id: number;
  name: string;
  notes?: string;
  rating?: number;
  items: LookItem[];
  canvas?: { pieces?: CanvasPiece[] } | null;
}

@Injectable({ providedIn: 'root' })
export class LookService {
  constructor(private http: HttpClient) {}

  getAll(): Observable<{ data: Look[] }> {
    return this.http.get<{ data: Look[] }>(`${environment.baseService}/looks`);
  }

  create(name: string, notes?: string, itemIds: number[] = []): Observable<{ data: Look }> {
    return this.http.post<{ data: Look }>(`${environment.baseService}/looks`, {
      name,
      notes,
      itemIds,
    });
  }

  /**
   * Guarda el tablero completo. El backend re-sincroniza los items del look
   * con las piezas que quedaron pegadas, así que esto también es cómo se
   * agrega o se quita una prenda de un look.
   */
  saveCanvas(id: number, pieces: CanvasPiece[]): Observable<{ data: Look }> {
    return this.http.put<{ data: Look }>(`${environment.baseService}/looks/${id}/canvas`, {
      pieces,
    });
  }

  rate(id: number, rating: number): Observable<{ data: Look }> {
    return this.http.patch<{ data: Look }>(`${environment.baseService}/looks/${id}/rating`, {
      rating,
    });
  }

  logWear(id: number, occasion?: string): Observable<unknown> {
    return this.http.post(`${environment.baseService}/looks/${id}/wear`, { occasion });
  }

  delete(id: number): Observable<unknown> {
    return this.http.delete(`${environment.baseService}/looks/${id}`);
  }
}
