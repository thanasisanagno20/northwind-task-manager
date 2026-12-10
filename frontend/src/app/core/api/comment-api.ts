// Angular HTTP client and interceptors: HttpClient.
import { HttpClient } from '@angular/common/http';
// Angular core: Injectable, inject.
import { Injectable, inject } from '@angular/core';
// RxJS streams (Observables): Observable.
import { Observable } from 'rxjs';
// Our own code from ./models: TaskComment.
import { TaskComment } from './models';

/** Comment thread of a task, oldest first (404 when the task is not visible to the caller). */
@Injectable({ providedIn: 'root' })
// Declares the class CommentApi.
export class CommentApi {
  // Property http: inject(HttpClient).
  private readonly http = inject(HttpClient);

  // GET the comments of a task.
  list(taskId: number): Observable<TaskComment[]> {
    // Gives back this.http.get<TaskComment[]>(`/api/tasks/${taskId}/com....
    return this.http.get<TaskComment[]>(`/api/tasks/${taskId}/comments`);
  }

  /** `body` must be 1–2000 characters after trimming (validated again by the backend). */
  add(taskId: number, body: string): Observable<TaskComment> {
    // Gives back this.http.post<TaskComment>(`/api/tasks/${taskId}/comm....
    return this.http.post<TaskComment>(`/api/tasks/${taskId}/comments`, { body });
  }
}
