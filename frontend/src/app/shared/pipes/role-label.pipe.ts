// Angular core: Pipe, PipeTransform.
import { Pipe, PipeTransform } from '@angular/core';
// Our own code from ../../core/auth/auth.models: Role.
import { Role } from '../../core/auth/auth.models';

// Text shown for each role.
const LABELS: Record<Role, string> = { ASSIGNER: 'Assigner', ASSIGNEE: 'Assignee' };

/** Human-readable role name; `null` (no application role) renders as "No role". */
@Pipe({ name: 'roleLabel' })
// Declares the class RoleLabelPipe.
export class RoleLabelPipe implements PipeTransform {
  // Call transform.
  transform(role: Role | null | undefined): string {
    // Gives back role ? LABELS[role] : 'No role'.
    return role ? LABELS[role] : 'No role';
  }
}
