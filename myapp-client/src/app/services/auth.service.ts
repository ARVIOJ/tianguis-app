import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { CookieService } from 'ngx-cookie-service';
import { environment } from '@env/environment';

interface TokenResponse {
  data: { accessToken: string; refreshToken: string; email: string };
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  constructor(private http: HttpClient, private cookies: CookieService) {}

  requestOtp(email: string): Observable<unknown> {
    return this.http.post(`${environment.baseService}/auth/otp`, { email });
  }

  validateOtp(email: string, code: string): Observable<TokenResponse> {
    return this.http
      .post<TokenResponse>(`${environment.baseService}/auth/otp/validate`, { email, code })
      .pipe(tap((res) => this.saveTokens(res)));
  }

  refresh(): Observable<TokenResponse> {
    const refreshToken = this.cookies.get('refreshToken');
    return this.http
      .post<TokenResponse>(`${environment.baseService}/auth/sessions/refresh`, { refreshToken })
      .pipe(tap((res) => this.saveTokens(res)));
  }

  logout(): void {
    this.cookies.delete('accessToken', '/');
    this.cookies.delete('refreshToken', '/');
  }

  private saveTokens(res: TokenResponse): void {
    this.cookies.set('accessToken', res.data.accessToken, undefined, '/');
    this.cookies.set('refreshToken', res.data.refreshToken, undefined, '/');
  }
}
