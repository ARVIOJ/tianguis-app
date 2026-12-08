import { Injectable, signal } from '@angular/core';

export type RemovalStage = 'idle' | 'downloading-model' | 'working' | 'done' | 'failed';

/** El modelo que hace el recorte. Vive aqui para no repetir la cadena. */
const MODEL_ID = 'briaai/RMBG-1.4';

export interface CutoutResult {
  /** PNG con fondo transparente, ya recortado a la silueta. */
  file: File;
  /** URL local para previsualizarlo. Hay que revocarla al terminar. */
  previewUrl: string;
}

/**
 * Le quita el fondo a la foto de una prenda **en el navegador**, antes de
 * subirla a S3. Así lo que se guarda ya es el recorte: el backend no
 * necesita GPU ni un servicio externo, y la foto original nunca sale del
 * dispositivo si no quieres.
 *
 * Usa transformers.js con RMBG-1.4, el mismo modelo del demo de
 * remove-background de Hugging Face. El modelo se descarga la primera vez
 * (~45 MB) y de ahí en adelante lo sirve la Cache API del navegador.
 * Intenta WebGPU y, si no hay, se cae a WASM.
 *
 * Si algo falla -- sin red, navegador viejo, modelo caído -- `remove()`
 * lanza y quien llama sube la foto original. Quitar el fondo es una
 * mejora, no un requisito para agregar una prenda.
 */
@Injectable({ providedIn: 'root' })
export class BackgroundRemovalService {
  /** En qué va el proceso, para pintarlo en la UI. */
  readonly stage = signal<RemovalStage>('idle');
  /** 0..1 mientras se descarga el modelo. */
  readonly progress = signal(0);

  /** Lado máximo del PNG resultante: arriba de esto no se nota y pesa el triple. */
  private static readonly MAX_SIDE = 1400;
  /** Margen que se deja alrededor de la silueta al recortar. */
  private static readonly BBOX_PADDING = 12;
  /** Debajo de esta opacidad se considera fondo y no cuenta para el recuadro. */
  private static readonly ALPHA_FLOOR = 24;

  private engine?: Promise<Engine>;
  /** Se enciende cuando WebGPU dijo que sí y luego reventó al inferir. */
  private forceWasm = false;
  /** Si el motor vivo se armó sobre WebGPU: decide si vale la pena reintentar. */
  private usedWebGpu = false;

  async remove(file: File): Promise<CutoutResult> {
    try {
      return await this.attempt(file);
    } catch (error) {
      // WebGPU miente: `requestAdapter()` puede contestar y aun así reventar
      // al crear la sesión. Si pasa, se tira el motor y se rehace en WASM
      // antes de darle un error al usuario.
      if (!this.usedWebGpu || this.forceWasm) throw error;
      this.forceWasm = true;
      this.engine = undefined;
      return this.attempt(file);
    }
  }

  private async attempt(file: File): Promise<CutoutResult> {
    const sourceUrl = URL.createObjectURL(file);
    try {
      const { model, processor, RawImage } = await this.load();

      this.stage.set('working');
      const image = await RawImage.fromURL(sourceUrl);
      const { pixel_values } = await processor(image);
      const { output } = await model({ input: pixel_values });

      // El modelo devuelve un mapa de opacidad de 1024x1024; se reescala
      // al tamaño real de la foto para recortarla sin perder detalle.
      const mask = await RawImage.fromTensor(output[0].mul(255).to('uint8')).resize(
        image.width,
        image.height,
      );

      const png = await this.compose(file, mask);
      this.stage.set('done');
      return { file: png, previewUrl: URL.createObjectURL(png) };
    } catch (error) {
      this.stage.set('failed');
      throw error;
    } finally {
      URL.revokeObjectURL(sourceUrl);
    }
  }

  /** Descarga (una sola vez) el modelo y el preprocesador. */
  private load(): Promise<Engine> {
    if (this.engine) return this.engine;

    const loading = (async (): Promise<Engine> => {
      this.stage.set('downloading-model');
      this.progress.set(0);

      const lib = (await import('@huggingface/transformers')) as unknown as TransformersModule;
      lib.env.allowLocalModels = false;

      const onProgress = (event: { status?: string; progress?: number }) => {
        if (event.status === 'progress' && typeof event.progress === 'number') {
          this.progress.set(Math.min(1, event.progress / 100));
        }
      };

      const model = await this.loadModel(lib, onProgress);
      // Sin esto no hay forma de saber en qué corrió cuando alguien reporta
      // un error: los dos backends fallan con mensajes muy distintos.
      console.info(`[vestidor] recortador listo en ${this.usedWebGpu ? 'WebGPU' : 'WASM'}`);

      // RMBG-1.4 no publica preprocessor_config.json, así que la
      // normalización va explícita -- son los valores del modelo original.
      const processor = await lib.AutoProcessor.from_pretrained(MODEL_ID, {
        config: {
          do_normalize: true,
          do_pad: false,
          do_rescale: true,
          do_resize: true,
          image_mean: [0.5, 0.5, 0.5],
          image_std: [1, 1, 1],
          resample: 2,
          rescale_factor: 1 / 255,
          size: { width: 1024, height: 1024 },
        },
      });

      this.progress.set(1);
      return { model, processor, RawImage: lib.RawImage };
    })();

    // Si falla, que el siguiente intento vuelva a probar en vez de quedarse
    // pegado con la promesa rota.
    loading.catch(() => {
      if (this.engine === loading) this.engine = undefined;
    });

    this.engine = loading;
    return loading;
  }

  /** Primero WebGPU (rápido); si el equipo no lo trae de verdad, WASM. */
  private async loadModel(
    lib: TransformersModule,
    onProgress: (event: { status?: string; progress?: number }) => void,
  ): Promise<ModelFn> {
    const base = { config: { model_type: 'custom' }, progress_callback: onProgress };
    this.usedWebGpu = false;

    if (!this.forceWasm && (await hasUsableWebGpu())) {
      try {
        const model = await lib.AutoModel.from_pretrained(MODEL_ID, {
          ...base,
          device: 'webgpu',
          dtype: 'fp32',
        });
        this.usedWebGpu = true;
        return model;
      } catch {
        // el equipo no puede con este modelo en GPU: seguimos en WASM
      }
    }

    // `device: 'wasm'` explícito. Omitirlo NO equivale a pedir WASM:
    // transformers.js elige solo, y si existe `navigator.gpu` se vuelve a ir
    // a WebGPU -- con lo cual el "fallback" repetía la misma GPU que acababa
    // de reventar y el usuario veía el error dos veces por el mismo motivo.
    return lib.AutoModel.from_pretrained(MODEL_ID, { ...base, device: 'wasm' });
  }

  /**
   * Pega el mapa de opacidad sobre la foto y recorta al rectángulo donde de
   * verdad hay prenda -- si no, el PNG queda lleno de transparente y la
   * prenda se ve chiquita dentro de su recorte.
   */
  private async compose(original: File, mask: MaskImage): Promise<File> {
    const bitmap = await createImageBitmap(original);

    const full = document.createElement('canvas');
    full.width = bitmap.width;
    full.height = bitmap.height;
    const fullCtx = full.getContext('2d');
    if (!fullCtx) throw new Error('El navegador no dio contexto 2D');

    fullCtx.drawImage(bitmap, 0, 0);
    bitmap.close();

    const pixels = fullCtx.getImageData(0, 0, full.width, full.height);

    let minX = full.width;
    let minY = full.height;
    let maxX = -1;
    let maxY = -1;

    for (let i = 0; i < mask.data.length; i++) {
      const alpha = mask.data[i];
      pixels.data[i * 4 + 3] = alpha;

      if (alpha > BackgroundRemovalService.ALPHA_FLOOR) {
        const x = i % full.width;
        const y = (i / full.width) | 0;
        if (x < minX) minX = x;
        if (x > maxX) maxX = x;
        if (y < minY) minY = y;
        if (y > maxY) maxY = y;
      }
    }

    fullCtx.putImageData(pixels, 0, 0);

    // El modelo no encontró nada opaco: mejor devolver la foto entera que
    // un PNG vacío.
    if (maxX < 0) {
      minX = 0;
      minY = 0;
      maxX = full.width - 1;
      maxY = full.height - 1;
    }

    const pad = BackgroundRemovalService.BBOX_PADDING;
    const cropX = Math.max(0, minX - pad);
    const cropY = Math.max(0, minY - pad);
    const cropW = Math.min(full.width - 1, maxX + pad) - cropX + 1;
    const cropH = Math.min(full.height - 1, maxY + pad) - cropY + 1;

    const scale = Math.min(1, BackgroundRemovalService.MAX_SIDE / Math.max(cropW, cropH));
    const out = document.createElement('canvas');
    out.width = Math.max(1, Math.round(cropW * scale));
    out.height = Math.max(1, Math.round(cropH * scale));
    const outCtx = out.getContext('2d');
    if (!outCtx) throw new Error('El navegador no dio contexto 2D');
    outCtx.imageSmoothingQuality = 'high';
    outCtx.drawImage(full, cropX, cropY, cropW, cropH, 0, 0, out.width, out.height);

    const blob = await new Promise<Blob | null>((resolve) => out.toBlob(resolve, 'image/png'));
    if (!blob) throw new Error('No se pudo generar el PNG del recorte');

    const name = original.name.replace(/\.[^.]+$/, '') || 'prenda';
    return new File([blob], `${name}-recorte.png`, { type: 'image/png' });
  }
}

/* ------------------------------------------------------------------
   Tipos mínimos de transformers.js -- solo lo que este servicio usa.
   Se declaran aquí para que el import dinámico no arrastre los tipos
   completos de la librería al build de la app.
   ------------------------------------------------------------------ */

type ModelFn = (inputs: { input: unknown }) => Promise<{ output: TensorLike[] }>;

interface TensorLike {
  mul(value: number): TensorLike;
  to(dtype: string): TensorLike;
}

interface MaskImage {
  data: Uint8Array | Uint8ClampedArray;
  width: number;
  height: number;
}

interface RawImageStatic {
  fromURL(url: string): Promise<{ width: number; height: number }>;
  fromTensor(tensor: TensorLike): { resize(width: number, height: number): Promise<MaskImage> };
}

interface TransformersModule {
  env: { allowLocalModels: boolean };
  RawImage: RawImageStatic;
  AutoModel: { from_pretrained(id: string, options: unknown): Promise<ModelFn> };
  AutoProcessor: {
    from_pretrained(
      id: string,
      options: unknown,
    ): Promise<(image: unknown) => Promise<{ pixel_values: unknown }>>;
  };
}

interface Engine {
  model: ModelFn;
  processor: (image: unknown) => Promise<{ pixel_values: unknown }>;
  RawImage: RawImageStatic;
}

/**
 * A 1024x1024 en fp32, el tensor de entrada de RMBG-1.4 son 12 MB
 * (1024 x 1024 x 3 x 4 bytes) y las activaciones intermedias son varias
 * veces eso. Se pide holgura antes de mandar el modelo a la GPU: sin este
 * filtro, en tarjetas modestas la inferencia truena a media corrida con
 * "createBuffer failed, size is too large for the implementation".
 */
const MIN_GPU_BUFFER_BYTES = 64 * 1024 * 1024;

interface GpuAdapterLike {
  limits?: { maxBufferSize?: number; maxStorageBufferBindingSize?: number };
}

/**
 * `navigator.gpu` existe en muchos navegadores donde WebGPU no sirve para
 * este modelo. Hay que pedir el adaptador -- si no hay, onnxruntime falla
 * más tarde con "no available backend found" -- y además revisar que la
 * tarjeta aguante los buffers que necesita.
 */
async function hasUsableWebGpu(): Promise<boolean> {
  const gpu = (navigator as Navigator & { gpu?: { requestAdapter(): Promise<GpuAdapterLike | null> } })
    .gpu;
  if (!gpu) return false;

  try {
    const adapter = await gpu.requestAdapter();
    if (!adapter) return false;

    const maxBuffer = adapter.limits?.maxBufferSize ?? 0;
    const maxBinding = adapter.limits?.maxStorageBufferBindingSize ?? 0;
    return maxBuffer >= MIN_GPU_BUFFER_BYTES && maxBinding >= MIN_GPU_BUFFER_BYTES;
  } catch {
    return false;
  }
}
