import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUser, UserRef } from './models';

/** User endpoints. Kept thin: it maps HTTP to typed observables and nothing else. */
@Injectable({ providedIn: 'root' })
export class UserApi {
  // Angular's HTTP client.
  private readonly http = inject(HttpClient);

  /** The caller as the backend sees it (also upserts the user server-side). */
  me(): Observable<CurrentUser> {
    return this.http.get<CurrentUser>('/api/me');
  }

  /** Users with the assignee role, excluding the caller (assigners only; 503 if Keycloak is down). */
  assignees(): Observable<UserRef[]> {
    return this.http.get<UserRef[]>('/api/users/assignees');
  }
}
