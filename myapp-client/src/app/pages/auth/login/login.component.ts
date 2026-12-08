import { Component, ElementRef, computed, signal, viewChildren } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '@services/auth.service';

const CODE_LENGTH = 6;

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './login.component.html',
  styleUrl: './login.component.scss',
})
export class LoginComponent {
  readonly step = signal<'email' | 'code'>('email');
  readonly error = signal<string | null>(null);
  readonly busy = signal(false);

  email = '';

  /** Una casilla por dígito, como en la referencia. */
  readonly digits = signal<string[]>(Array<string>(CODE_LENGTH).fill(''));
  readonly slots = Array.from({ length: CODE_LENGTH }, (_, i) => i);
  readonly code = computed(() => this.digits().join(''));
  readonly codeComplete = computed(() => this.code().length === CODE_LENGTH);

  private readonly boxes = viewChildren<ElementRef<HTMLInputElement>>('box');

  constructor(private authService: AuthService, private router: Router) {}

  get emailValid(): boolean {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(this.email.trim());
  }

  requestOtp(): void {
    if (!this.emailValid || this.busy()) return;

    this.error.set(null);
    this.busy.set(true);
    this.authService.requestOtp(this.email.trim()).subscribe({
      next: () => {
        this.busy.set(false);
        this.step.set('code');
        this.resetCode();
        queueMicrotask(() => this.focus(0));
      },
      error: () => {
        this.busy.set(false);
        this.error.set('No pudimos enviar el código. Revisa el correo e inténtalo otra vez.');
      },
    });
  }

  validateOtp(): void {
    if (!this.codeComplete() || this.busy()) return;

    this.error.set(null);
    this.busy.set(true);
    this.authService.validateOtp(this.email.trim(), this.code()).subscribe({
      next: () => this.router.navigateByUrl('/items'),
      error: () => {
        this.busy.set(false);
        this.error.set('Ese código no es válido o ya expiró.');
        this.resetCode();
        this.focus(0);
      },
    });
  }

  backToEmail(): void {
    this.step.set('email');
    this.error.set(null);
    this.resetCode();
  }

  /* ---------- casillas del código ---------- */

  onDigit(event: Event, index: number): void {
    const input = event.target as HTMLInputElement;
    // En móvil el teclado puede mandar varios caracteres de golpe.
    const typed = input.value.replace(/\D/g, '');

    if (!typed) {
      this.setDigit(index, '');
      input.value = '';
      return;
    }

    const next = [...this.digits()];
    for (let i = 0; i < typed.length && index + i < CODE_LENGTH; i++) {
      next[index + i] = typed[i];
    }
    this.digits.set(next);
    this.syncBoxes();

    const landed = Math.min(index + typed.length, CODE_LENGTH - 1);
    this.focus(landed);
    if (this.codeComplete()) this.validateOtp();
  }

  onKey(event: KeyboardEvent, index: number): void {
    if (event.key === 'Backspace' && !this.digits()[index] && index > 0) {
      event.preventDefault();
      this.setDigit(index - 1, '');
      this.syncBoxes();
      this.focus(index - 1);
    } else if (event.key === 'ArrowLeft' && index > 0) {
      event.preventDefault();
      this.focus(index - 1);
    } else if (event.key === 'ArrowRight' && index < CODE_LENGTH - 1) {
      event.preventDefault();
      this.focus(index + 1);
    } else if (event.key === 'Enter') {
      this.validateOtp();
    }
  }

  onPaste(event: ClipboardEvent): void {
    const pasted = event.clipboardData?.getData('text')?.replace(/\D/g, '') ?? '';
    if (!pasted) return;

    event.preventDefault();
    const next = Array<string>(CODE_LENGTH).fill('');
    for (let i = 0; i < Math.min(pasted.length, CODE_LENGTH); i++) next[i] = pasted[i];
    this.digits.set(next);
    this.syncBoxes();
    this.focus(Math.min(pasted.length, CODE_LENGTH - 1));
    if (this.codeComplete()) this.validateOtp();
  }

  private setDigit(index: number, value: string): void {
    const next = [...this.digits()];
    next[index] = value;
    this.digits.set(next);
  }

  private resetCode(): void {
    this.digits.set(Array<string>(CODE_LENGTH).fill(''));
    this.syncBoxes();
  }

  /** Los <input> no están enlazados con ngModel: se escriben a mano para
   *  que el cursor no salte al reordenar dígitos. */
  private syncBoxes(): void {
    const values = this.digits();
    this.boxes().forEach((box, i) => (box.nativeElement.value = values[i] ?? ''));
  }

  private focus(index: number): void {
    this.boxes()[index]?.nativeElement.focus();
    this.boxes()[index]?.nativeElement.select();
  }
}
