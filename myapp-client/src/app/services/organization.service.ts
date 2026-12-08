import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '@env/environment';

export type OrgRole = 'OWNER' | 'EDITOR' | 'VIEWER';

export interface MyOrganization {
  id: number;
  name: string;
  role: OrgRole;
}

export interface OrgMember {
  id: number;
  email: string;
  role: OrgRole;
}

@Injectable({ providedIn: 'root' })
export class OrganizationService {
  constructor(private http: HttpClient) {}

  /** Los closets a los que el usuario tiene acceso, con su rol en cada uno. */
  mine(): Observable<{ data: MyOrganization[] }> {
    return this.http.get<{ data: MyOrganization[] }>(`${environment.baseService}/organizations`);
  }

  members(orgId: number): Observable<{ data: OrgMember[] }> {
    return this.http.get<{ data: OrgMember[] }>(`${environment.baseService}/organizations/${orgId}/members`);
  }

  invite(orgId: number, email: string, role: OrgRole): Observable<{ data: OrgMember }> {
    return this.http.post<{ data: OrgMember }>(`${environment.baseService}/organizations/${orgId}/members`, {
      email,
      role,
    });
  }

  removeMember(orgId: number, memberId: number): Observable<unknown> {
    return this.http.delete(`${environment.baseService}/organizations/${orgId}/members/${memberId}`);
  }
}
