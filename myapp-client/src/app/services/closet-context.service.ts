import { Injectable, signal } from '@angular/core';
import { MyOrganization, OrgRole } from '@services/organization.service';

const STORAGE_KEY = 'closetId';

/**
 * Guarda cual closet esta activo en esta pestana. Vive en memoria, mas
 * sessionStorage para sobrevivir un refresh: va por pestana y no por
 * sesion, asi se pueden tener dos closets abiertos a la vez. El
 * interceptor lee currentClosetId() y lo manda como X-Closet-Id en cada
 * request.
 */
@Injectable({ providedIn: 'root' })
export class ClosetContextService {
  readonly organizations = signal<MyOrganization[]>([]);
  readonly currentClosetId = signal<number | null>(this.readStored());

  private readStored(): number | null {
    const raw = sessionStorage.getItem(STORAGE_KEY);
    return raw ? Number(raw) : null;
  }

  setOrganizations(orgs: MyOrganization[]): void {
    this.organizations.set(orgs);
    const stored = this.currentClosetId();
    const stillValid = orgs.some((o) => o.id === stored);
    if (!stillValid && orgs.length > 0) {
      this.select(orgs[0].id);
    }
  }

  select(id: number): void {
    this.currentClosetId.set(id);
    sessionStorage.setItem(STORAGE_KEY, String(id));
  }

  current(): MyOrganization | null {
    const id = this.currentClosetId();
    return this.organizations().find((o) => o.id === id) ?? null;
  }

  currentRole(): OrgRole | null {
    return this.current()?.role ?? null;
  }

  clear(): void {
    this.organizations.set([]);
    this.currentClosetId.set(null);
    sessionStorage.removeItem(STORAGE_KEY);
  }
}
