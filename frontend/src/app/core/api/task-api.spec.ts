import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { CommentApi } from './comment-api';
import { HistoryApi } from './history-api';
import { CreateTaskRequest } from './models';
import { TaskApi } from './task-api';
import { UserApi } from './user-api';

describe('API clients', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  const body: CreateTaskRequest = {
    title: 'Prepare deck',
    description: null,
    priority: 'HIGH',
    dueDate: '2026-12-20',
    assigneeId: 'b0b00000-0000-4000-8000-000000000002',
  };

  describe('TaskApi', () => {
    let api: TaskApi;
    beforeEach(() => (api = TestBed.inject(TaskApi)));

    it('lists tasks without query parameters by default', () => {
      api.list().subscribe();
      const request = controller.expectOne('/api/tasks');
      expect(request.request.method).toBe('GET');
      expect(request.request.params.keys()).toEqual([]);
      request.flush([]);
    });

    it('sends status and assigneeId filters as query parameters', () => {
      api.list({ status: 'BLOCKED', assigneeId: 'u-1' }).subscribe();
      const request = controller.expectOne('/api/tasks?status=BLOCKED&assigneeId=u-1');
      expect(request.request.params.get('status')).toBe('BLOCKED');
      expect(request.request.params.get('assigneeId')).toBe('u-1');
      request.flush([]);
    });

    it('omits empty filters', () => {
      api.list({ status: null, assigneeId: '' }).subscribe();
      controller.expectOne('/api/tasks').flush([]);
    });

    it('gets, creates, updates, deletes and changes status with the contract URLs and bodies', () => {
      api.get(42).subscribe();
      const get = controller.expectOne('/api/tasks/42');
      expect(get.request.method).toBe('GET');
      get.flush({});

      api.create(body).subscribe();
      const create = controller.expectOne('/api/tasks');
      expect(create.request.method).toBe('POST');
      expect(create.request.body).toEqual(body);
      create.flush({});

      api.update(42, { ...body, version: 3 }).subscribe();
      const update = controller.expectOne('/api/tasks/42');
      expect(update.request.method).toBe('PUT');
      expect(update.request.body).toEqual({ ...body, version: 3 });
      update.flush({});

      api.delete(42).subscribe();
      const remove = controller.expectOne('/api/tasks/42');
      expect(remove.request.method).toBe('DELETE');
      remove.flush(null, { status: 204, statusText: 'No Content' });

      api.changeStatus(42, 'IN_PROGRESS', 7).subscribe();
      const patch = controller.expectOne('/api/tasks/42/status');
      expect(patch.request.method).toBe('PATCH');
      expect(patch.request.body).toEqual({ status: 'IN_PROGRESS', version: 7 });
      patch.flush({});
    });
  });

  it('UserApi calls /api/me and /api/users/assignees', () => {
    const api = TestBed.inject(UserApi);
    api.me().subscribe();
    controller.expectOne({ method: 'GET', url: '/api/me' }).flush({});
    api.assignees().subscribe();
    controller.expectOne({ method: 'GET', url: '/api/users/assignees' }).flush([]);
  });

  it('HistoryApi reads the task history', () => {
    TestBed.inject(HistoryApi).list(7).subscribe();
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/history' }).flush([]);
  });

  it('CommentApi lists and adds comments', () => {
    const api = TestBed.inject(CommentApi);
    api.list(7).subscribe();
    controller.expectOne({ method: 'GET', url: '/api/tasks/7/comments' }).flush([]);

    api.add(7, 'Waiting for the logo files.').subscribe();
    const post = controller.expectOne({ method: 'POST', url: '/api/tasks/7/comments' });
    expect(post.request.body).toEqual({ body: 'Waiting for the logo files.' });
    post.flush({});
  });
});
