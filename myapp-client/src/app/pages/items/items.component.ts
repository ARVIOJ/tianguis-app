import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { PaperCutoutComponent } from '../../shared/paper-cutout/paper-cutout.component';
import { BackgroundRemovalService } from '@services/background-removal.service';
import { Item, ItemCategory, ItemService } from '@services/item.service';

interface CategoryOption {
  value: ItemCategory;
  label: string;
}

@Component({
  selector: 'app-items',
  standalone: true,
  imports: [FormsModule, PaperCutoutComponent],
  templateUrl: './items.component.html',
  styleUrl: './items.component.scss',
})
export class ItemsComponent implements OnInit, OnDestroy {
  private readonly itemService = inject(ItemService);
  protected readonly cutter = inject(BackgroundRemovalService);

  readonly items = signal<Item[]>([]);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly panelOpen = signal(false);

  readonly categories: CategoryOption[] = [
    { value: 'ROPA', label: 'Ropa' },
    { value: 'MAQUILLAJE', label: 'Maquillaje' },
    { value: 'BROCHA', label: 'Brochas' },
    { value: 'FRAGANCIA', label: 'Fragancias' },
  ];

  readonly filterCategory = signal<ItemCategory | ''>('');

  /* ---------- formulario ---------- */

  newName = '';
  newBrand = '';
  newCategory: ItemCategory = 'ROPA';
  newPrice: number | null = null;

  /** La foto tal como la eligió el usuario. */
  private original: File | null = null;
  /** El PNG sin fondo, si se logró recortar. */
  private cutout: File | null = null;

  readonly preview = signal<string | null>(null);
  readonly hasCutout = signal(false);
  readonly removeBackground = signal(true);
  readonly cutError = signal<string | null>(null);

  /** Getter y no `computed`: `newName` es un campo de ngModel, no una señal. */
  get canSave(): boolean {
    return this.newName.trim().length > 0 && !this.saving();
  }

  /** Mensaje de lo que está haciendo el recorte, para no dejar la UI muda. */
  readonly cutStatus = computed(() => {
    switch (this.cutter.stage()) {
      case 'downloading-model':
        return `Preparando el recortador… ${Math.round(this.cutter.progress() * 100)}%`;
      case 'working':
        return 'Recortando la prenda…';
      default:
        return null;
    }
  });

  ngOnInit(): void {
    this.load();
  }

  ngOnDestroy(): void {
    this.clearPreview();
  }

  load(): void {
    this.loading.set(true);
    const category = this.filterCategory();
    this.itemService.getAll(category || undefined).subscribe({
      next: (res) => {
        this.items.set(res.data);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  setFilter(category: ItemCategory | ''): void {
    this.filterCategory.set(category);
    this.load();
  }

  categoryLabel(category: ItemCategory): string {
    return this.categories.find((c) => c.value === category)?.label ?? category;
  }

  /* ---------- foto ---------- */

  async onFileSelected(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    if (!file) return;

    this.clearPreview();
    this.original = file;
    this.cutout = null;
    this.hasCutout.set(false);
    this.cutError.set(null);
    this.preview.set(URL.createObjectURL(file));

    if (this.removeBackground()) await this.runRemoval();
  }

  async toggleRemoveBackground(): Promise<void> {
    const next = !this.removeBackground();
    this.removeBackground.set(next);

    if (!this.original) return;

    if (!next) {
      // Volver a la foto con fondo.
      this.cutout = null;
      this.hasCutout.set(false);
      this.cutError.set(null);
      this.swapPreview(URL.createObjectURL(this.original));
      return;
    }

    if (this.cutout) {
      this.hasCutout.set(true);
      this.swapPreview(URL.createObjectURL(this.cutout));
      return;
    }

    await this.runRemoval();
  }

  /** Vuelve a intentar el recorte después de un error. */
  async retryRemoval(): Promise<void> {
    if (this.original) await this.runRemoval();
  }

  private async runRemoval(): Promise<void> {
    const source = this.original;
    if (!source) return;

    this.cutError.set(null);
    try {
      const result = await this.cutter.remove(source);
      // Puede haber cambiado de foto mientras corría el modelo.
      if (this.original !== source) {
        URL.revokeObjectURL(result.previewUrl);
        return;
      }
      this.cutout = result.file;
      this.hasCutout.set(true);
      this.swapPreview(result.previewUrl);
    } catch (error) {
      if (this.original !== source) return;
      // El usuario ve un mensaje amable; el detalle va a la consola porque
      // aquí falla el navegador, no el backend, y no hay otro rastro.
      console.error('[vestidor] falló el recorte de fondo', error);
      this.cutout = null;
      this.hasCutout.set(false);
      this.cutError.set(
        'No se pudo quitar el fondo aquí. Puedes reintentar o guardar la foto tal cual.',
      );
    }
  }

  /* ---------- guardar ---------- */

  create(): void {
    if (!this.canSave) return;

    this.saving.set(true);
    const photo = this.cutout ?? this.original;

    if (!photo) {
      this.persist();
      return;
    }

    this.itemService.getUploadUrl(photo.name).subscribe({
      next: (res) => {
        const { key, uploadUrl } = res.data;
        this.itemService.uploadToPresignedUrl(uploadUrl, photo).subscribe({
          next: () => this.persist(key),
          error: () => this.persist(),
        });
      },
      error: () => this.persist(),
    });
  }

  private persist(photoKey?: string): void {
    this.itemService
      .create({
        name: this.newName.trim(),
        brand: this.newBrand.trim() || undefined,
        category: this.newCategory,
        price: this.newPrice ?? undefined,
        photoKey,
      })
      .subscribe({
        next: () => {
          this.resetForm();
          this.saving.set(false);
          this.panelOpen.set(false);
          this.load();
        },
        error: () => this.saving.set(false),
      });
  }

  remove(item: Item): void {
    this.itemService.delete(item.id).subscribe(() => this.load());
  }

  private resetForm(): void {
    this.newName = '';
    this.newBrand = '';
    this.newPrice = null;
    this.original = null;
    this.cutout = null;
    this.hasCutout.set(false);
    this.cutError.set(null);
    this.clearPreview();
  }

  private swapPreview(url: string): void {
    this.clearPreview();
    this.preview.set(url);
  }

  private clearPreview(): void {
    const current = this.preview();
    if (current) URL.revokeObjectURL(current);
    this.preview.set(null);
  }
}
