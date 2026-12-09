// HttpClient sends the request.
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { StatusHistoryEntry } from './models';

/** Status history of a task, oldest first (404 when the task is not visible to the caller). */
@Injectable({ providedIn: 'root' })
export class HistoryApi {
  private readonly http = inject(HttpClient);

  // GET /api/tasks/{id}/history
  list(taskId: number): Observable<StatusHistoryEntry[]> {
    return this.http.get<StatusHistoryEntry[]>(`/api/tasks/${taskId}/history`);
  }
}
