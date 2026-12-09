import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { CurrentUser } from './models';

/** User endpoints. Kept thin: it maps HTTP to typed observables and nothing else. */
@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);

  /** The caller as the backend sees it (also upserts the user server-side). */
  me(): Observable<CurrentUser> {
    return this.http.get<CurrentUser>('/api/me');
  }
}
