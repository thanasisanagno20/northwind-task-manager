// HttpClient sends the request.
import { HttpClient } from '@angular/common/http';
// Angular core: Injectable, inject.
import { Injectable, inject } from '@angular/core';
// RxJS streams (Observables): Observable.
import { Observable } from 'rxjs';
// Our own code from ./models: StatusHistoryEntry.
import { StatusHistoryEntry } from './models';

/** Status history of a task, oldest first (404 when the task is not visible to the caller). */
@Injectable({ providedIn: 'root' })
// Declares the class HistoryApi.
export class HistoryApi {
  // Property http: inject(HttpClient).
  private readonly http = inject(HttpClient);

  // GET /api/tasks/{id}/history
  list(taskId: number): Observable<StatusHistoryEntry[]> {
    // Gives back this.http.get<StatusHistoryEntry[]>(`/api/tasks/${task....
    return this.http.get<StatusHistoryEntry[]>(`/api/tasks/${taskId}/history`);
  }
}
