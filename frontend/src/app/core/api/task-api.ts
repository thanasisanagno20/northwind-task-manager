// HttpClient sends requests; HttpParams builds the ?a=b query string safely (it encodes special characters).
import { HttpClient, HttpParams } from '@angular/common/http';
// Angular core: Injectable, inject.
import { Injectable, inject } from '@angular/core';
// An Observable is a stream of results; HTTP calls produce one value (or an error) and complete.
import { Observable } from 'rxjs';
// Our own code from ./models: CreateTaskRequest, TaskDetails, TaskFilter, TaskStatus, TaskSummary, UpdateTaskRequest.
import {
  // Item: CreateTaskRequest.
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
// Declares the class TaskApi.
export class TaskApi {
  // Angular's HTTP client (the interceptors add the token and handle errors).
  private readonly http = inject(HttpClient);
  // Relative URL: the same origin serves the page and the API (nginx proxies /api), so there is no CORS.
  private readonly baseUrl = '/api/tasks';

  /** Newest first, as the backend orders them. Unset filters are omitted from the query. */
  list(filter: TaskFilter = {}): Observable<TaskSummary[]> {
    // HttpParams is immutable: every set() returns a new object, hence the reassignment.
    let params = new HttpParams();
    // Condition: filter.status.
    if (filter.status) {
      // Set params to params.set('status', filter.status).
      params = params.set('status', filter.status);
    }
    // Condition: filter.assigneeId.
    if (filter.assigneeId) {
      // Set params to params.set('assigneeId', filter.assigne....
      params = params.set('assigneeId', filter.assigneeId);
    }
    // Gives back this.http.get<TaskSummary[]>(this.baseUrl, { params }).
    return this.http.get<TaskSummary[]>(this.baseUrl, { params });
  }

  // One task with all its details.
  get(id: number): Observable<TaskDetails> {
    // Gives back this.http.get<TaskDetails>(`${this.baseUrl}/${id}`).
    return this.http.get<TaskDetails>(`${this.baseUrl}/${id}`);
  }

  // Create a task (assigners only; the server rejects others with 403).
  create(request: CreateTaskRequest): Observable<TaskDetails> {
    // Gives back this.http.post<TaskDetails>(this.baseUrl, request).
    return this.http.post<TaskDetails>(this.baseUrl, request);
  }

  /** Full update; `request.version` must be the version that was loaded (else 409). */
  update(id: number, request: UpdateTaskRequest): Observable<TaskDetails> {
    // Gives back this.http.put<TaskDetails>(`${this.baseUrl}/${id}`, re....
    return this.http.put<TaskDetails>(`${this.baseUrl}/${id}`, request);
  }

  // Delete a task; the server answers 204 with no body.
  delete(id: number): Observable<void> {
    // Gives back this.http.delete<void>(`${this.baseUrl}/${id}`).
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  /** `version` must be the version the user saw; a stale one is answered with 409 (lost-update guard). */
  changeStatus(id: number, status: TaskStatus, version: number): Observable<TaskDetails> {
    // Gives back this.http.patch<TaskDetails>(`${this.baseUrl}/${id}/st....
    return this.http.patch<TaskDetails>(`${this.baseUrl}/${id}/status`, { status, version });
  }
}
