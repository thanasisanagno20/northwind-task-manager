import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { TaskComment } from './models';

/** Comment thread of a task, oldest first (404 when the task is not visible to the caller). */
@Injectable({ providedIn: 'root' })
export class CommentApi {
  private readonly http = inject(HttpClient);

  // GET the comments of a task.
  list(taskId: number): Observable<TaskComment[]> {
    return this.http.get<TaskComment[]>(`/api/tasks/${taskId}/comments`);
  }

  /** `body` must be 1–2000 characters after trimming (validated again by the backend). */
  add(taskId: number, body: string): Observable<TaskComment> {
    return this.http.post<TaskComment>(`/api/tasks/${taskId}/comments`, { body });
  }
}
