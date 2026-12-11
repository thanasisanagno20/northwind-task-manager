// Angular HTTP client and interceptors: HttpClient.
import { HttpClient } from '@angular/common/http';
// Angular core: Injectable, inject.
import { Injectable, inject } from '@angular/core';
// RxJS streams (Observables): Observable.
import { Observable } from 'rxjs';
// Our own code from ./models: CurrentUser, UserRef.
import { CurrentUser, UserRef } from './models';

/** User endpoints. Kept thin: it maps HTTP to typed observables and nothing else. */
@Injectable({ providedIn: 'root' })
// Declares the class UserApi.
export class UserApi {
  // Angular's HTTP client.
  private readonly http = inject(HttpClient);

  /** The caller as the backend sees it (also upserts the user server-side). */
  me(): Observable<CurrentUser> {
    // Gives back this.http.get<CurrentUser>('/api/me').
    return this.http.get<CurrentUser>('/api/me');
  }

  /** Users with the assignee role, excluding the caller (assigners only; 503 if Keycloak is down). */
  assignees(): Observable<UserRef[]> {
    // Gives back this.http.get<UserRef[]>('/api/users/assignees').
    return this.http.get<UserRef[]>('/api/users/assignees');
  }
}
