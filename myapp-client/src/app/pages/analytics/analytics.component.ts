import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AnalyticsService, CostPerWear, UnusedItem } from '@services/analytics.service';

@Component({
  selector: 'app-analytics',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './analytics.component.html',
  styleUrl: './analytics.component.scss',
})
export class AnalyticsComponent implements OnInit {
  costPerWear = signal<CostPerWear[]>([]);
  unusedItems = signal<UnusedItem[]>([]);
  unusedDays = 60;

  constructor(private analyticsService: AnalyticsService) {}

  ngOnInit(): void {
    this.loadCostPerWear();
    this.loadUnusedItems();
  }

  loadCostPerWear(): void {
    this.analyticsService.costPerWear().subscribe((res) => {
      // ordena de mas caro por uso a mas barato, para ver primero lo que
      // menos te ha salido a cuenta
      const sorted = [...res.data].sort((a, b) => b.costPerWear - a.costPerWear);
      this.costPerWear.set(sorted);
    });
  }

  loadUnusedItems(): void {
    this.analyticsService.unusedItems(this.unusedDays).subscribe((res) => this.unusedItems.set(res.data));
  }
}
