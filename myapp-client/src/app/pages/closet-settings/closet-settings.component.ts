import { Component, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ClosetContextService } from '@services/closet-context.service';
import { OrganizationService, OrgMember, OrgRole } from '@services/organization.service';

@Component({
  selector: 'app-closet-settings',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './closet-settings.component.html',
})
export class ClosetSettingsComponent implements OnInit {
  readonly members = signal<OrgMember[]>([]);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  inviteEmail = '';
  inviteRole: OrgRole = 'EDITOR';

  constructor(
    protected closetContext: ClosetContextService,
    private organizationService: OrganizationService,
  ) {}

  ngOnInit(): void {
    this.load();
  }

  get isOwner(): boolean {
    return this.closetContext.currentRole() === 'OWNER';
  }

  load(): void {
    const orgId = this.closetContext.currentClosetId();
    if (!orgId) return;

    this.loading.set(true);
    this.organizationService.members(orgId).subscribe({
      next: (res) => {
        this.members.set(res.data);
        this.loading.set(false);
      },
      error: () => this.loading.set(false),
    });
  }

  invite(): void {
    const orgId = this.closetContext.currentClosetId();
    if (!orgId || !this.inviteEmail.trim()) return;

    this.error.set(null);
    this.organizationService.invite(orgId, this.inviteEmail.trim(), this.inviteRole).subscribe({
      next: () => {
        this.inviteEmail = '';
        this.load();
      },
      error: (err) => this.error.set(err.error?.message ?? 'No se pudo invitar a esa persona.'),
    });
  }

  remove(member: OrgMember): void {
    const orgId = this.closetContext.currentClosetId();
    if (!orgId) return;

    this.organizationService.removeMember(orgId, member.id).subscribe(() => this.load());
  }
}
