// Angular core: Pipe, PipeTransform.
import { Pipe, PipeTransform } from '@angular/core';
// Our own code from ../../core/auth/auth.models: Role.
import { Role } from '../../core/auth/auth.models';

// Text shown for each role.
const LABELS: Record<Role, string> = { ASSIGNER: 'Assigner', ASSIGNEE: 'Assignee' };

/** Human-readable role name; `null` (no application role) renders as "No role". */
@Pipe({ name: 'roleLabel' })
export class RoleLabelPipe implements PipeTransform {
  transform(role: Role | null | undefined): string {
    return role ? LABELS[role] : 'No role';
  }
}
