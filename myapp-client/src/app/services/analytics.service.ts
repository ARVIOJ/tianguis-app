import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';

export interface CostPerWear {
  itemId: number;
  name: string;
  price: number;
  wears: number;
  costPerWear: number;
}

export interface UnusedItem {
  itemId: number;
  name: string;
  lastWorn?: string;
}

@Injectable({ providedIn: 'root' })
export class AnalyticsService {
  constructor(private http: HttpClient) {}

  costPerWear(): Observable<{ data: CostPerWear[] }> {
    return this.http.get<{ data: CostPerWear[] }>(`${environment.baseService}/analytics/cost-per-wear`);
  }

  unusedItems(days = 60): Observable<{ data: UnusedItem[] }> {
    return this.http.get<{ data: UnusedItem[] }>(`${environment.baseService}/analytics/unused-items?days=${days}`);
  }
}
