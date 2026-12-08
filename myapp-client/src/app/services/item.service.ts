import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';

export type ItemCategory = 'ROPA' | 'MAQUILLAJE' | 'BROCHA' | 'FRAGANCIA';

export interface Item {
  id: number;
  name: string;
  brand?: string;
  category: ItemCategory;
  photoKey?: string; // el backend regresa aqui la URL firmada de lectura
  price?: number;
  purchaseDate?: string;
  attributes?: Record<string, unknown>;
}

export interface UploadUrl {
  key: string;
  uploadUrl: string;
}

@Injectable({ providedIn: 'root' })
export class ItemService {
  constructor(private http: HttpClient) {}

  getAll(category?: ItemCategory): Observable<{ data: Item[] }> {
    const url = category
      ? `${environment.baseService}/items?category=${category}`
      : `${environment.baseService}/items`;
    return this.http.get<{ data: Item[] }>(url);
  }

  getUploadUrl(filename: string): Observable<{ data: UploadUrl }> {
    return this.http.post<{ data: UploadUrl }>(
      `${environment.baseService}/items/upload-url?filename=${encodeURIComponent(filename)}`,
      {}
    );
  }

  /** Sube el archivo directo a S3 (floci) usando la URL firmada -- no pasa por el backend. */
  uploadToPresignedUrl(uploadUrl: string, file: File): Observable<unknown> {
    return this.http.put(uploadUrl, file);
  }

  create(item: Partial<Item>): Observable<{ data: Item }> {
    return this.http.post<{ data: Item }>(`${environment.baseService}/items`, item);
  }

  delete(id: number): Observable<unknown> {
    return this.http.delete(`${environment.baseService}/items/${id}`);
  }
}
