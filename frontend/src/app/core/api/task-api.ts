import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CreateTaskRequest,
  TaskDetails,
  TaskFilter,
  TaskStatus,
  TaskSummary,
  UpdateTaskRequest,
} from './models';

/**
 * Task endpoints (`/api/tasks`). The backend enforces roles, ownership and the status state
 * machine; this client only shapes requests, so errors arrive as `HttpErrorResponse` carrying an
 * RFC 9457 problem body (see `problem-details.ts`).
 */
@Injectable({ providedIn: 'root' })
export class TaskApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/tasks';

  /** Newest first, as the backend orders them. Unset filters are omitted from the query. */
  list(filter: TaskFilter = {}): Observable<TaskSummary[]> {
    let params = new HttpParams();
    if (filter.status) {
      params = params.set('status', filter.status);
    }
    if (filter.assigneeId) {
      params = params.set('assigneeId', filter.assigneeId);
    }
    return this.http.get<TaskSummary[]>(this.baseUrl, { params });
  }

  get(id: number): Observable<TaskDetails> {
    return this.http.get<TaskDetails>(`${this.baseUrl}/${id}`);
  }

  create(request: CreateTaskRequest): Observable<TaskDetails> {
    return this.http.post<TaskDetails>(this.baseUrl, request);
  }

  /** Full update; `request.version` must be the version that was loaded (else 409). */
  update(id: number, request: UpdateTaskRequest): Observable<TaskDetails> {
    return this.http.put<TaskDetails>(`${this.baseUrl}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /** `version` must be the version the user saw; a stale one is answered with 409 (lost-update guard). */
  changeStatus(id: number, status: TaskStatus, version: number): Observable<TaskDetails> {
    return this.http.patch<TaskDetails>(`${this.baseUrl}/${id}/status`, { status, version });
  }
}
